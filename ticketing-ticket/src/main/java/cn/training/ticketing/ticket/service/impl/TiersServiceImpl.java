package cn.training.ticketing.ticket.service.impl;

import cn.training.ticketing.common.utils.TierConverter;
import cn.training.ticketing.common.dto.TiersDto;
import cn.training.ticketing.common.entity.Tiers;
import cn.training.ticketing.common.exception.BusinessException;
import cn.training.ticketing.ticket.mapper.TiersMapper;
import cn.training.ticketing.ticket.service.EventsService;
import cn.training.ticketing.ticket.service.TiersService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static cn.training.ticketing.common.exception.BusinessException.Kind.NOT_FOUND;
import static cn.training.ticketing.common.utils.EventRules.*;

/** 票档写入先锁所属活动，防止提交审核与编辑票档并发执行。 */
@Service
@RequiredArgsConstructor
public class TiersServiceImpl implements TiersService {
    private final EventsService events;
    private final TiersMapper tiers;

    @Override
    public List<Tiers> list(String eventId) {
        // 拥有票档读取权限后，还要确认目标活动归当前用户所有。
        events.owned(eventId, false);
        return tiers.list(eventId);
    }

    /** 同时限定活动 ID 和票档 ID，防止跨活动访问。 */
    private Tiers find(String eventId, String id) {
        Tiers tier = tiers.queryById(eventId, id);
        if (tier == null) throw new BusinessException(NOT_FOUND, "活动下无此票档");
        return tier;
    }

    @Override
    public Tiers get(String eventId, String id) {
        events.owned(eventId, false);
        return find(eventId, id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Tiers create(String eventId, TiersDto dto) {
        // 先锁活动行再检查草稿状态，防止检查通过后活动被另一个请求提交审核。
        draft(events.owned(eventId, true));
        Tiers tier = TierConverter.create(eventId, dto);
        allowed(tiers.insert(tier) == 1, "票档保存失败");
        return find(eventId, tier.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Tiers update(String eventId, String id, TiersDto dto) {
        draft(events.owned(eventId, true));
        Tiers tier = find(eventId, id);
        // 修改总量会同步重置可售量，已有锁定或售出票数时禁止修改。
        unused(tier);
        TierConverter.copy(dto, tier);
        tiers.update(tier);
        return find(eventId, id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(String eventId, String id) {
        draft(events.owned(eventId, true));
        unused(find(eventId, id));
        // 以数据库实际删除行数为准，库存状态变化导致删除失败时回滚。
        allowed(tiers.deleteById(eventId, id) == 1, "库存状态已变化");
    }
}
