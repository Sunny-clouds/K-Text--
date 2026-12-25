package cn.training.ticketing.ticket.service;

import cn.training.ticketing.common.dto.TiersDto;
import cn.training.ticketing.common.entity.Tiers;

import java.util.List;

/** 主办方票档管理，库存变化由服务端根据总量计算。 */
public interface TiersService {
    List<Tiers> list(String eventId);
    Tiers get(String eventId, String id);
    Tiers create(String eventId, TiersDto dto);
    Tiers update(String eventId, String id, TiersDto dto);
    void delete(String eventId, String id);
}
