-- Broker 已确认接收。先从消费组待确认列表移除，再删除 Stream 消息。
redis.call('XACK',KEYS[1],'bridge',ARGV[1])
-- 这里只删除转发记录。请求正文和待核对记录仍保留到业务处理完成。
redis.call('XDEL',KEYS[1],ARGV[1])
return 1
