-- ARGV 依次为流水 ID、终态、原因和终态缓存秒数，均由 Java 端从 Nacos 读取后传入。
-- 只接受与预占流水一致的数据库终态。关闭先于成功通知到达时不能恢复旧状态。
-- ARGV 依次是流水 ID、数据库处理结果和失败原因。KEYS[3] 保存待核对请求。
local key,event=KEYS[1],KEYS[2]
if redis.call('HGET',key,'id')~=ARGV[1] then return 0 end
local status=redis.call('HGET',key,'status')
if status=='FAILED' or status=='CLOSED' or status=='PAID' then return 0 end
local state=ARGV[2]
-- SUCCESS 保留预占供待支付订单使用。FAILED 或 CLOSED 才释放库存与额度。
if state=='PAID' then
    -- 支付成功只清理预占记录，购票额度仍被占用，可售数不变。
    redis.call('EXPIRE',key,ARGV[4])
elseif state~='SUCCESS' then
    local msg=cjson.decode(redis.call('HGET',key,'body'))
    -- 新版本已经按数据库重建，老版本的释放消息不得重复加库存。
    if tonumber(redis.call('HGET',event,'version'))==msg.version then
        -- 先确认所有票档和用户额度都存在且足够，再开始写入，避免只归还部分票档。
        local total=0
        for _,item in ipairs(msg.request.items) do
            total=total+item.quantity
            if not redis.call('HGET',event,'s:'..item.tierId) then return -1 end
        end
        local quota='q:'..msg.userId
        if tonumber(redis.call('HGET',event,quota) or '0')<total then return -1 end
        for _,item in ipairs(msg.request.items) do
            redis.call('HINCRBY',event,'s:'..item.tierId,item.quantity)
        end
        redis.call('HINCRBY',event,quota,-total)
    end
    -- 失败和关单记录按配置保留用于查询与去重，成功预占需保留到关单。
    redis.call('EXPIRE',key,ARGV[4])
end
redis.call('HSET',key,'status',state,'reason',ARGV[3])
-- 已取得确定结果，停止后台重投。即使消息重复到达也不会再次回补。
redis.call('ZREM',KEYS[3],key)
return 1
