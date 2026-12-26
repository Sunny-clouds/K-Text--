package cn.training.ticketing.ticket.service.impl;

import cn.training.ticketing.common.utils.TierConverter;
import cn.training.ticketing.common.message.StockChanged;
import org.springframework.context.ApplicationEventPublisher;
import cn.training.ticketing.common.dto.EventsDto;
import cn.training.ticketing.common.entity.Events;
import cn.training.ticketing.common.vo.EventDetailVO;
import cn.training.ticketing.common.cache.CatalogCache;
import cn.training.ticketing.common.enums.EventAction;
import cn.training.ticketing.common.exception.BusinessException;
import cn.training.ticketing.ticket.mapper.EventsMapper;
import cn.training.ticketing.ticket.mapper.TiersMapper;
import cn.training.ticketing.common.security.CurrentUser;
import cn.training.ticketing.ticket.service.EventsService;
import cn.training.ticketing.common.utils.EventRules;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static cn.training.ticketing.common.exception.BusinessException.Kind.*;
import static cn.training.ticketing.common.utils.EventRules.*;

/** 负责活动归属、草稿维护和审核发布流程，所有写入均在事务内完成。 */
@Service
@RequiredArgsConstructor
public class EventsServiceImpl implements EventsService {
    private final EventsMapper events;
    private final TiersMapper tiers;
    private final CurrentUser currentUser;
    private final CatalogCache cache;
    private final ApplicationEventPublisher publisher;

    @Override
    public List<Events> mine(int page, int size) {
        return page(currentUser.id(), page, size);
    }

    @Override
    public List<Events> reviewQueue(int page, int size) {
        return page(null, page, size);
    }

    // Mapper 用空 owner 选择待审队列，只有审核员入口可以传入空值。
    private List<Events> page(String owner, int page, int size) {
        valid(page >= 1 && page <= 1000000 && size >= 1 && size <= 100, "分页参数超出范围");
        return events.page(owner, (page - 1) * size, size);
    }

    private Events find(String id, boolean lock) {
        Events event = lock ? events.lock(id) : events.queryById(id);
        if (event == null) throw new BusinessException(NOT_FOUND, "活动不存在");
        return event;
    }

    @Override
    public Events owned(String id, boolean lock) {
        // 操作权限由控制器注解判断。此处单独判断活动归属，防止跨主办方访问。
        String owner = currentUser.id();
        Events event = find(id, lock);
        if (!owner.equals(event.getOrganizerId()))
            throw new BusinessException(FORBIDDEN, "无权管理其他主办方的活动");
        return event;
    }

    @Override
    @Transactional(readOnly = true)
    public EventDetailVO detail(String id) {
        return new EventDetailVO(owned(id, false), tiers.list(id));
    }

    @Override
    @Transactional(readOnly = true)
    public EventDetailVO reviewDetail(String id) {
        Events event = find(id, false);
        pending(event);
        return new EventDetailVO(event, tiers.list(id));
    }

    /** 只复制允许主办方编辑的字段，审核状态由 transition 维护。 */
    private void apply(Events event, EventsDto dto) {
        checkName(dto.name(), 120);
        // 票档单独保存。限购字段有值时才覆盖，避免旧客户端未传字段导致默认值被清空。
        BeanUtils.copyProperties(dto, event, "tiers", "maxPerOrder", "maxPerUser");
        if (dto.maxPerOrder() != null) event.setMaxPerOrder(dto.maxPerOrder());
        if (dto.maxPerUser() != null) event.setMaxPerUser(dto.maxPerUser());
        if (event.getMaxPerOrder() == null) event.setMaxPerOrder(6);
        if (event.getMaxPerUser() == null) event.setMaxPerUser(10);
        valid(event.getMaxPerOrder() > 0 && event.getMaxPerOrder() <= event.getMaxPerUser()
                && event.getMaxPerUser() <= 10000, "限购数量应满足 1 ≤ 单笔 ≤ 每人 ≤ 10000");
        checkSchedule(event);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Events create(EventsDto dto) {
        // 新建活动和首批票档共用事务，主办方 ID 从当前身份取得。
        Events event = new Events();
        event.setOrganizerId(currentUser.id());
        event.setId(UUID.randomUUID().toString());
        apply(event, dto);
        valid(dto.tiers() != null && !dto.tiers().isEmpty(), "请至少添加一个票档");
        allowed(events.insert(event) == 1, "活动保存失败");

        // 两个 Mapper 共用当前数据库事务。任何一档校验或插入失败都必须向外抛出，
        // 由事务代理回滚活动和此前写入的票档，重名由数据库唯一约束兜底。
        for (var item : dto.tiers()) {
            var tier = TierConverter.create(event.getId(), item);
            allowed(tiers.insert(tier) == 1, "票档保存失败");
        }
        return events.queryById(event.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Events update(String id, EventsDto dto) {
        Events event = owned(id, true);
        draft(event);
        // 编辑活动只更新基本资料，避免用活动编辑权限绕过独立的票档权限。
        valid(dto.tiers() == null, "请通过票档管理接口修改票档");
        apply(event, dto);
        events.update(event);
        return events.queryById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(String id) {
        draft(owned(id, true));
        // 先确认所有票档都没有锁定或售出的票，再依次删除票档和活动。
        tiers.list(id).forEach(EventRules::unused);
        tiers.deleteByEvent(id);
        events.deleteById(id);
    }

    // 审核期间可能已经停售，发布时必须再次检查。
    private void ready(Events event) {
        allowed(!tiers.list(event.getId()).isEmpty(), "请先添加票档");
        allowed(event.getSaleEnd().isAfter(LocalDateTime.now()), "售票已结束，请更新活动时间");
    }

    // 活动与票档写入统一先锁活动行，审核期间冻结内容。
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Events transition(String id, EventAction action) {
        // 区分审核员和主办方的操作。拥有两种权限的账号仍受下方禁止自审的约束。
        boolean review = action == EventAction.APPROVE || action == EventAction.REJECT;
        String reviewer = review ? currentUser.id() : null;
        Events event = review ? find(id, true) : owned(id, true);
        switch (action) {
            // 重新提交时清除上一次审核记录，避免把旧审核结果带入新一轮审核。
            case SUBMIT -> {
                draft(event);
                ready(event);
                event.setReviewerId(null);
                event.setStatus("REVIEW");
            }
            case APPROVE, REJECT -> {
                pending(event);
                allowed(!reviewer.equals(event.getOrganizerId()), "不得审核自己的活动");
                // REVIEW 且有审核员表示已通过、待发布。驳回回到草稿并保留审核员。
                event.setReviewerId(reviewer);
                if (action == EventAction.REJECT) event.setStatus("DRAFT");
            }
            case WITHDRAW -> {
                allowed("REVIEW".equals(event.getStatus()), "只能撤回审核中的活动");
                event.setStatus("DRAFT");
                event.setReviewerId(null);
            }
            case PUBLISH -> {
                allowed("REVIEW".equals(event.getStatus()) && event.getReviewerId() != null, "活动尚未审核通过");
                ready(event);
                event.setStatus("PUBLISHED");
            }
            case END -> {
                allowed("PUBLISHED".equals(event.getStatus()), "只能结束已发布的活动");
                // 在同一活动行锁内关闭检票，保留原始时间和库存记录。
                event.setGateOpen(0);
                event.setEndedAt(LocalDateTime.now().truncatedTo(java.time.temporal.ChronoUnit.MILLIS));
                event.setStatus("ENDED");
            }
            // 下架后允许修改并重新送审。结束活动则保留历史状态，不能再回到草稿。
            case UNPUBLISH -> {
                allowed(events.activeOrders(id) == 0, "存在有效订单，无法下架");
                allowed("PUBLISHED".equals(event.getStatus()), "只能下架已发布的活动");
                event.setStatus("DRAFT");
                event.setReviewerId(null);
                event.setGateOpen(0);
            }
        }
        // 变更可售状态时淘汰之前发出的排队资格，提交后立即同步，后台任务负责补偿。
        if (action == EventAction.PUBLISH || action == EventAction.END || action == EventAction.UNPUBLISH)
            event.setStockVersion(event.getStockVersion() + 1);
        events.update(event);
        // 结束后活动仍然公开，提交后刷新列表和详情中的状态及可售量。
        if (action == EventAction.PUBLISH || action == EventAction.UNPUBLISH || action == EventAction.END) {
            cache.invalidateAfterCommit();
            // 监听器在业务事务提交后再读取活动，避免把已回滚的状态写入 Redis。
            publisher.publishEvent(new StockChanged(id));
        }
        return events.queryById(id);
    }
}
