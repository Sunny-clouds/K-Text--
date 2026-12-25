package cn.training.ticketing.ticket.mapper;

import cn.training.ticketing.common.entity.Tiers;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
/** 读写活动下的票档，更新和删除时同时检查归属与库存。 */
public interface TiersMapper {
    List<Tiers> list(String eventId);
    Tiers queryById(String eventId, String id);
    int insert(Tiers tier);
    int update(Tiers tier);
    int deleteById(String eventId, String id);
    /** 仅用于删除草稿，调用前须检查全部票档均未使用。 */
    int deleteByEvent(String eventId);
}
