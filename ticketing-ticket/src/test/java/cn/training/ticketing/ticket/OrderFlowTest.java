package cn.training.ticketing.ticket;

import cn.training.ticketing.common.cache.GrabCache;
import cn.training.ticketing.common.dto.GrabDTO;
import cn.training.ticketing.common.entity.*;
import cn.training.ticketing.common.exception.BusinessException;
import cn.training.ticketing.common.message.GrabMessage;
import cn.training.ticketing.common.utils.GrabRules;
import cn.training.ticketing.common.vo.OrderVO.Summary;
import cn.training.ticketing.ticket.mapper.*;
import cn.training.ticketing.ticket.service.OrderTransactions;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 并发与消息投递还需要真实 Redis、RocketMQ 和隔离的 MySQL 库验证。 */
class OrderFlowTest {
    private final OrderMapper db = mock(OrderMapper.class);
    private final EventsMapper events = mock(EventsMapper.class);
    private final TiersMapper tiers = mock(TiersMapper.class);
    private final OrderTransactions tx = new OrderTransactions(db,events,tiers,mock(GrabCache.class));
    private final GrabDTO.Item a = new GrabDTO.Item("A",2);
    private final GrabDTO.Item b = new GrabDTO.Item("B",1);
    private final GrabDTO dto = new GrabDTO("e","r",List.of(a,b),39700L);
    private final GrabMessage msg = new GrabMessage("order","user",dto,"hash",1);
    private final Events event = new Events();

    OrderFlowTest() {
        ReflectionTestUtils.setField(tx,"timeout",5);
        event.setStockVersion(1);
        event.setSaleStart(LocalDateTime.now().minusHours(1));
        event.setSaleEnd(LocalDateTime.now().plusHours(1));
        event.setMaxPerUser(10);
        event.setMaxPerOrder(6);
        event.setId("e");
        event.setStatus("PUBLISHED");
        when(events.shared("e")).thenReturn(event);
        for (String id : List.of("A","B")) {
            Tiers tier = new Tiers();
            tier.setId(id);
            tier.setAvailable(6);
            tier.setUnitPriceCents(id.equals("A")?9900L:19900L);
            when(tiers.queryById("e",id)).thenReturn(tier);
        }
    }

    /** 同一购买组合即使排列不同也应命中相同的幂等判断。 */
    @Test
    void idempotencyUsesSortedItems() {
        var reverse = new GrabDTO("e","r",List.of(b,a),39700L);
        assertEquals(GrabRules.digest(dto),GrabRules.digest(GrabRules.normalize(reverse)));
        assertThrows(BusinessException.class,()->GrabRules.normalize(new GrabDTO("e","r",List.of(a,a),null)));
    }

    /** 验证过期库存版本和错误报价不会写入成功流水。 */
    @Test
    void checksQuoteAndVersionBeforeClaim() {
        assertEquals(39700,tx.quote(event,dto).totalAmountCents());
        assertThrows(BusinessException.class,()->tx.quote(event,new GrabDTO("e","r",List.of(a),1L)));
        event.setStockVersion(2);
        assertThrows(BusinessException.class,()->tx.create(msg));
        verifyNoInteractions(db);
    }

    /** 第二档库存不足时必须抛出异常，让事务代理有机会回滚第一档。 */
    @Test
    void secondStockFailureMustEscapeTransaction() {
        when(db.quota("e","user",3,10)).thenReturn(1);
        when(db.stock("e","A",2)).thenReturn(1);
        assertThrows(BusinessException.class,()->tx.create(msg));
        verify(db).stock("e","B",1);
        verify(db,never()).enqueue(anyString(),anyString());
    }

    /** 模拟另一个线程已经关单，验证本次调用不再增加余票。 */
    @Test
    void duplicateCloseCannotReleaseAgain() {
        when(db.byId("order")).thenReturn(new GrabRequest("order","user","e","r","hash",1,"SUCCESS",null));
        when(db.order("order")).thenReturn(new Summary("order","no","e","show",3,39700,
                "CANCELLED",LocalDateTime.now(),LocalDateTime.now(),"USER_CANCEL"));
        assertThrows(BusinessException.class,()->tx.close("order","other"));
        tx.close("order","user");
        verify(db,never()).items(anyString());
        verify(db,never()).enqueue(anyString(),anyString());
    }

    /** 支付消息重复到达时，库存只能从预占转入已售一次。 */
    @Test
    void paymentConvertsHeldOnce() {
        var now = LocalDateTime.now();
        var result = new cn.training.ticketing.common.message.PaymentEvent("order","PW","user","P",9900,now,now);
        when(db.byId("order")).thenReturn(new GrabRequest("order","user","e","r","hash",1,"SUCCESS",null));
        when(db.lockOrder("order")).thenReturn("CLOSING","PAID");
        when(db.payment("order")).thenReturn(result);
        when(db.received("P:PAY_SUCCESS")).thenReturn(0,1);
        when(db.settle("order",now)).thenReturn(1);
        when(db.items("order")).thenReturn(List.of(new cn.training.ticketing.common.vo.OrderVO.Item("A","普通",9900,1,9900)));
        when(db.sell("e","A",1)).thenReturn(1);
        tx.acceptPayment("PAY_SUCCESS",result);
        tx.acceptPayment("PAY_SUCCESS",result);
        verify(db).sell("e","A",1);
        verify(db).enqueue("order","PAID");
    }
}
