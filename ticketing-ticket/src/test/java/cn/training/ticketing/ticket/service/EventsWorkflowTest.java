package cn.training.ticketing.ticket.service;

import cn.training.ticketing.common.dto.EventsDto;
import cn.training.ticketing.common.dto.TiersDto;
import cn.training.ticketing.common.entity.Events;
import cn.training.ticketing.common.entity.Tiers;
import cn.training.ticketing.common.cache.CatalogCache;
import cn.training.ticketing.common.exception.BusinessException;
import cn.training.ticketing.ticket.mapper.EventsMapper;
import cn.training.ticketing.ticket.mapper.TiersMapper;
import cn.training.ticketing.common.security.CurrentUser;
import cn.training.ticketing.ticket.service.impl.EventsServiceImpl;
import cn.training.ticketing.ticket.service.impl.TiersServiceImpl;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static cn.training.ticketing.common.enums.EventAction.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 隔离数据库与 Redis，覆盖审核流转、跨主办方访问和库存保护。 */
/** 直接调用业务方法验证状态流转和异常传播。模拟 Mapper 不执行真实数据库事务。 */
class EventsWorkflowTest {
    private final EventsMapper events = mock(EventsMapper.class);
    private final TiersMapper tiers = mock(TiersMapper.class);
    private final CurrentUser currentUser = mock(CurrentUser.class);
    private final CatalogCache cache = mock(CatalogCache.class);
    private final EventsService service = new EventsServiceImpl(events, tiers, currentUser, cache, event -> {});
    private final Events event = new Events();

    EventsWorkflowTest() {
        event.setId("e");
        event.setOrganizerId("owner");
        event.setStatus("DRAFT");
        event.setSaleEnd(LocalDateTime.now().plusDays(1));
        when(currentUser.id()).thenReturn("owner");
        when(events.lock("e")).thenReturn(event);
        when(events.queryById("e")).thenReturn(event);
        when(tiers.list("e")).thenReturn(List.of(new Tiers()));
    }

    @Test
    void approvalIsRequiredAfterRejectionOrUnpublishing() {
        service.transition("e", SUBMIT);
        when(currentUser.id()).thenReturn("reviewer");
        service.transition("e", REJECT);
        when(currentUser.id()).thenReturn("owner");
        assertEquals("DRAFT", event.getStatus());
        service.transition("e", SUBMIT);
        assertNull(event.getReviewerId());
        assertThrows(BusinessException.class, () -> service.transition("e", PUBLISH));
        when(currentUser.id()).thenReturn("reviewer");
        service.transition("e", APPROVE);
        when(currentUser.id()).thenReturn("owner");
        assertThrows(BusinessException.class, () -> service.transition("e", REJECT));
        verifyNoInteractions(cache);
        service.transition("e", PUBLISH);
        assertEquals("PUBLISHED", event.getStatus());
        service.transition("e", UNPUBLISH);
        assertThrows(BusinessException.class, () -> service.transition("e", PUBLISH));
        verify(cache, times(2)).invalidateAfterCommit();
    }

    @Test
    void organizerWithReviewPermissionCannotApproveOwnEvent() {
        service.transition("e", SUBMIT);
        assertThrows(BusinessException.class, () -> service.transition("e", APPROVE));
        assertNull(event.getReviewerId());
    }

    @Test
    void otherOwnerCannotDeleteOrEditTiers() {
        when(currentUser.id()).thenReturn("other");
        var management = new TiersServiceImpl(service, tiers);
        assertThrows(BusinessException.class, () -> management.delete("e", "t"));
        assertThrows(BusinessException.class, () -> service.delete("e"));
        verifyNoInteractions(tiers);
    }

    @Test
    void heldInventoryPreventsDeletion() {
        Tiers tier = new Tiers();
        tier.setHeld(1);
        when(tiers.list("e")).thenReturn(List.of(tier));
        assertThrows(BusinessException.class, () -> service.delete("e"));
        verify(events, never()).deleteById(anyString());
    }

    @Test
    void cannotSubmitWithoutTiersOrAfterSaleEnds() {
        when(tiers.list("e")).thenReturn(List.of(), List.of(new Tiers()));
        assertThrows(BusinessException.class, () -> service.transition("e", SUBMIT));
        event.setSaleEnd(LocalDateTime.now().minusDays(1));
        assertThrows(BusinessException.class, () -> service.transition("e", SUBMIT));
        verify(events, never()).update(any());
    }

    @Test
    void copiesEventFieldsAndPreservesOwnership() {
        var start = LocalDateTime.of(2030, 1, 1, 10, 0, 0, 123456789);
        var dto = new EventsDto("  音乐节  ", start, start.plusHours(1), start.plusHours(2), start.plusHours(3), null, 6, 10);
        service.update("e", dto);
        assertEquals("音乐节", event.getName());
        assertEquals(start.withNano(123000000), event.getSaleStart());
        assertEquals(dto.saleEnd(), event.getSaleEnd());
        assertEquals(dto.checkinStart(), event.getCheckinStart());
        assertEquals(dto.checkinEnd(), event.getCheckinEnd());
        assertEquals("e", event.getId());
        assertEquals("owner", event.getOrganizerId());
        assertEquals("DRAFT", event.getStatus());
    }

    @Test
    void copiesTierFieldsAndPreservesIdentity() {
        Tiers tier = new Tiers("t", "e", "旧票档", 100L, 5, 5, 0, 0);
        when(tiers.queryById("e", "t")).thenReturn(tier);
        var management = new TiersServiceImpl(service, tiers);
        management.update("e", "t", new TiersDto(" 普通票 ", 1930L, 24));
        assertEquals("普通票", tier.getName());
        assertEquals(1930L, tier.getUnitPriceCents());
        assertEquals(24, tier.getTotal());
        assertEquals("t", tier.getId());
        assertEquals("e", tier.getEventId());
    }

    private EventsDto request(List<TiersDto> items) {
        var start = LocalDateTime.of(2030, 1, 1, 10, 0);
        return new EventsDto("音乐节", start, start.plusHours(1), start.plusHours(2), start.plusHours(3), items, 6, 10);
    }

    @Test
    void createsAllTiersForTheSameEvent() {
        when(events.insert(any())).thenReturn(1);
        when(tiers.insert(any())).thenReturn(1);
        when(events.queryById(anyString())).thenReturn(event);
        service.create(request(List.of(new TiersDto("普通票", 1930L, 24), new TiersDto("VIP票", 9900L, 5))));
        var created = org.mockito.ArgumentCaptor.forClass(Events.class);
        var inserted = org.mockito.ArgumentCaptor.forClass(Tiers.class);
        verify(events).insert(created.capture());
        verify(tiers, times(2)).insert(inserted.capture());
        var items = inserted.getAllValues();
        assertTrue(items.stream().allMatch(t -> created.getValue().getId().equals(t.getEventId())));
        assertNotEquals(items.getFirst().getId(), items.getLast().getId());
        assertEquals(1930L, items.getFirst().getUnitPriceCents());
        assertEquals(5, items.getLast().getTotal());
    }

    @Test
    void requiresAtLeastOneTier() {
        assertThrows(BusinessException.class, () -> service.create(request(null)));
        assertThrows(BusinessException.class, () -> service.create(request(List.of())));
        verify(events, never()).insert(any());
    }

    @Test
    void failedSecondInsertPropagatesToTransactionBoundary() {
        when(events.insert(any())).thenReturn(1);
        when(tiers.insert(any())).thenReturn(1, 0);
        var dto = request(List.of(new TiersDto("普通票", 1930L, 24), new TiersDto("VIP票", 9900L, 5)));
        assertThrows(BusinessException.class, () -> service.create(dto));
        verify(tiers, times(2)).insert(any());
        verify(events, never()).queryById(anyString());
    }

    @Test
    void endingClosesGateAndIsFinal() {
        event.setStatus("PUBLISHED");
        event.setGateOpen(1);
        var previousSaleEnd = event.getSaleEnd();
        service.transition("e", END);
        assertEquals("ENDED", event.getStatus());
        assertEquals(0, event.getGateOpen());
        assertNotNull(event.getEndedAt());
        assertEquals(previousSaleEnd, event.getSaleEnd());
        verify(cache).invalidateAfterCommit();
        assertThrows(BusinessException.class, () -> service.transition("e", END));
        assertThrows(BusinessException.class, () -> service.transition("e", UNPUBLISH));
        assertThrows(BusinessException.class, () -> service.transition("e", PUBLISH));
        verify(events).update(event);
    }

    @Test
    void cannotEndDraftOrAnotherOwnersEvent() {
        assertThrows(BusinessException.class, () -> service.transition("e", END));
        event.setStatus("PUBLISHED");
        when(currentUser.id()).thenReturn("other");
        assertThrows(BusinessException.class, () -> service.transition("e", END));
        verify(events, never()).update(any());
        verifyNoInteractions(cache);
    }
}
