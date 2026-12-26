-- ARGV 依次为消费者 ID、接管等待毫秒数、批次大小、再次投递间隔毫秒数，均由 Java 端从 Nacos 读取后传入。
-- 先认领宕机消费者留下的消息，再取新消息。超时预占只触发重投，不直接回补。
local stream,pending=KEYS[1],KEYS[2]
local group='bridge'
redis.pcall('XGROUP','CREATE',stream,group,'0','MKSTREAM')
-- 优先接管已读且超过配置等待时间仍未确认的消息，处理发送进程意外退出的情况。
local records=redis.call('XAUTOCLAIM',stream,group,ARGV[1],ARGV[2],'0-0','COUNT',ARGV[3])[2]
local now=tonumber(redis.call('TIME')[1])*1000
-- 即使之前已经发给 Broker，长时间未写回结果也要重投，由消费端判重。
local stale=redis.call('ZRANGEBYSCORE',pending,0,now,'LIMIT',0,ARGV[3])
for _,key in ipairs(stale) do
    redis.call('XADD',stream,'*','key',key)
    redis.call('ZADD',pending,now+tonumber(ARGV[4]),key)
end
-- 没有待接管的消息时再读取新记录，避免一次处理过多消息。
if #records==0 then
    local reply=redis.call('XREADGROUP','GROUP',group,ARGV[1],'COUNT',ARGV[3],'STREAMS',stream,'>')
    if reply then records=reply[1][2] end
end
-- 返回二元组，第一项用于确认 Stream 消息，第二项作为 CREATE 消息体。
local result={}
for _,r in ipairs(records) do table.insert(result,{r[1],r[2][2]}) end
return cjson.encode(result)
