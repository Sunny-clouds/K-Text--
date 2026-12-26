package cn.training.ticketing.common.message;

import cn.training.ticketing.common.dto.GrabDTO;

/** 提交前生成预占流水，预占成功后保存到 Redis。id 在落单时复用为订单主键，version 用于拦截过期消息。 */
public record GrabMessage(String id, String userId, GrabDTO request, String digest, long version) {}
