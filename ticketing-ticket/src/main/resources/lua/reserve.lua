-- ARGV 依次为请求正文、每秒频率上限、下次重投间隔（毫秒），均由 Java 端从 Nacos 读取后传入。
-- 同一脚本完成校验、预占和 Stream 记录，不在 Java 中分开扣减各档。
-- KEYS: 活动、请求、Stream、待核对集合、用户频率计数器
local event, key = KEYS[1], KEYS[2]
local msg = cjson.decode(ARGV[1])
local req = msg.request
-- 先识别重试，再计入频率限制。相同编号但内容不同的请求不能沿用旧结果。
local previous = redis.call('HGET',key,'digest')
if previous then
    if previous ~= msg.digest then return '请求编号已用于其他购买内容' end
    return 'EXISTING'
end
if redis.call('INCR',KEYS[5]) == 1 then redis.call('EXPIRE',KEYS[5],1) end
if tonumber(redis.call('GET',KEYS[5])) > tonumber(ARGV[2]) then return '请求过于频繁，请稍后重试' end
local meta=redis.call('HMGET',event,'version','status','start','end','single','maximum')
if not meta[1] or tonumber(meta[1]) ~= msg.version then return '库存准备中，请稍后重试' end
if meta[2] ~= 'PUBLISHED' then return '活动不可购买' end
-- 售票窗口按 Redis 服务器时间计算，包含开售时刻，不包含停售时刻。
local time=redis.call('TIME')
local now=tonumber(time[1])*1000+math.floor(tonumber(time[2])/1000)
if now < tonumber(meta[3]) then return '活动尚未开售' end
if now >= tonumber(meta[4]) then return '活动已停售' end
-- 第一轮只校验和计价。全部票档及限购都通过之后，第二轮才统一扣减。
local total,amount,seen=0,0,{}
for _,item in ipairs(req.items) do
    local id,n=item.tierId,item.quantity
    if seen[id] or n<1 or n~=math.floor(n) then return '票档重复或数量错误' end
    seen[id]=true
    local stock=tonumber(redis.call('HGET',event,'s:'..id))
    local price=tonumber(redis.call('HGET',event,'p:'..id))
    if not stock or not price or stock<n then return '所选票档余票不足' end
    total=total+n
    amount=amount+n*price
end
if req.expectedAmountCents and req.expectedAmountCents~=cjson.null and req.expectedAmountCents~=amount then
    return '票价已变动，请重新确认'
end
if total<1 or total>tonumber(meta[5]) then return '超过单笔限购数量' end
-- 同一活动下按用户累计，既包括排队预占，也包括已经创建的待支付订单。
local quota='q:'..msg.userId
if tonumber(redis.call('HGET',event,quota) or 0)+total>tonumber(meta[6]) then return '超过个人累计限购数量' end
-- Lua 不会自动回滚运行错误，写入前先确认辅助键的数据类型。
local stream=redis.call('TYPE',KEYS[3]).ok
local pending=redis.call('TYPE',KEYS[4]).ok
if (stream~='none' and stream~='stream') or (pending~='none' and pending~='zset') then return '队列异常' end
for _,item in ipairs(req.items) do
    redis.call('HINCRBY',event,'s:'..item.tierId,-item.quantity)
end
redis.call('HINCRBY',event,quota,total)
redis.call('HSET',key,'id',msg.id,'digest',msg.digest,'event',req.eventId,'body',ARGV[1],'status','QUEUED')
-- 分数是下次核对时间（毫秒）。到期后仍无结果则重投，不能直接归还库存。
redis.call('ZADD',KEYS[4],now+tonumber(ARGV[3]),key)
-- Stream 仅传请求键，完整请求保存在上面的 Hash 中，供消费者核对状态。
redis.call('XADD',KEYS[3],'*','key',key)
return 'QUEUED'
