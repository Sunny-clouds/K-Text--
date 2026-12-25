package cn.training.ticketing.ticket.service.impl;

import cn.training.ticketing.common.vo.PublishedEventDetailVO;
import cn.training.ticketing.common.vo.PublishedEventVO;
import cn.training.ticketing.common.vo.PublishedTierVO;
import cn.training.ticketing.common.cache.CatalogCache;
import cn.training.ticketing.common.exception.BusinessException;
import cn.training.ticketing.ticket.mapper.EventsMapper;
import cn.training.ticketing.ticket.mapper.TiersMapper;
import cn.training.ticketing.ticket.service.PublicEventsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static cn.training.ticketing.common.exception.BusinessException.Kind.NOT_FOUND;

/** 读取已发布和已结束的活动，按公开字段组装详情，避免将管理端数据写入共享缓存。 */
@Service
@RequiredArgsConstructor
public class PublicEventsServiceImpl implements PublicEventsService {
    private final EventsMapper events;
    private final TiersMapper tiers;
    private final CatalogCache cache;

    @Override
    public List<PublishedEventVO> list() {
        return cache.list(events::listPublished);
    }

    @Override
    @Transactional(readOnly = true)
    public PublishedEventDetailVO detail(String id) {
        return cache.detail(id, () -> {
            // 未发布与不存在使用相同响应，异常不会写入缓存。
            var e = events.queryById(id);
            if (e == null || !List.of("PUBLISHED", "ENDED").contains(e.getStatus()))
                throw new BusinessException(NOT_FOUND, "活动不存在或未发布");
            var items = tiers.list(id).stream()
                    .map(t -> new PublishedTierVO(t.getId(), t.getName(), t.getUnitPriceCents(),
                            "ENDED".equals(e.getStatus()) ? 0 : t.getAvailable())).toList();
            return new PublishedEventDetailVO(e.getId(), e.getName(), e.getStatus(), e.getEndedAt(),
                    e.getSaleStart(), e.getSaleEnd(),
                    e.getCheckinStart(), e.getCheckinEnd(), items);
        });
    }
}
