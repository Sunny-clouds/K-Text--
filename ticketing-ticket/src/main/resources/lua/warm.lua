-- 持有活动排他锁时装载完整快照。重建时旧版未落库消息会被数据库版本校验拒绝。
-- 使用数据库快照整体替换 Hash，防止移除的票档或已经释放的个人额度残留。
redis.call('DEL',KEYS[1])
for k,v in pairs(cjson.decode(ARGV[1])) do redis.call('HSET',KEYS[1],k,v) end
return 1
