package cn.training.ticketing.payment;

import cn.training.ticketing.common.config.PaymentProperties;
import cn.training.ticketing.common.entity.PaymentRecord;
import cn.training.ticketing.common.vo.PaymentVO.Evidence;
import cn.training.ticketing.payment.mapper.PaymentMapper;
import cn.training.ticketing.payment.service.PaymentTransactions;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import java.time.LocalDateTime;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 只使用模拟支付凭据，单元测试不读取开发者密钥，也不请求支付宝。 */
class PaymentTransactionsTest {
    private final PaymentMapper db = mock(PaymentMapper.class);
    private final PaymentTransactions tx = new PaymentTransactions(db,new ObjectMapper().findAndRegisterModules(),
            new PaymentProperties("", "http://localhost",60,3000,5000,null,new PaymentProperties.Close(90,5),null));
    private final LocalDateTime now = LocalDateTime.now();
    private final Evidence paid = new Evidence("P","TRADE","TRADE_SUCCESS",9900,now,"N","NOTIFY");

    private void state(String status) {
        when(db.lock("P")).thenReturn(new PaymentRecord("P","order","PW","buyer",9900,status,
                "SUCCESS".equals(status)?"TRADE":null,now,null,now,null));
    }

    @Test
    void mismatchedAmountNeverSettles() throws Exception {
        state("WAIT_PAY");
        assertFalse(tx.confirm(new Evidence("P","TRADE","TRADE_SUCCESS",1,now,null,"NOTIFY")));
        verify(db,never()).paid(any());
        verify(db,never()).enqueue(any());
    }

    @Test
    void paymentWinsDuringCloseAndRepeatedNotifyIsIdempotent() throws Exception {
        state("CLOSING");
        assertTrue(tx.confirm(paid));
        state("SUCCESS");
        assertTrue(tx.confirm(paid));
        verify(db).paid(paid);
        verify(db).enqueue(argThat(n->n.eventId().equals("P:PAY_SUCCESS")));
    }

    @Test
    void latePaymentRequiresReconciliation() throws Exception {
        state("CLOSED");
        assertTrue(tx.confirm(paid));
        verify(db).conflict("P");
        verify(db,never()).enqueue(any());
    }

    @Test
    void oneMissingTradeCannotReleaseStock() throws Exception {
        state("CLOSING");
        var missing = new Evidence("P",null,"NOT_FOUND",9900,null,null,"QUERY");
        tx.confirm(missing);
        verify(db,never()).closed(anyString());
        when(db.missingConfirmed("P",5)).thenReturn(1);
        tx.confirm(missing);
        verify(db).closed("P");
        verify(db).enqueue(argThat(n->n.eventType().equals("PAY_CLOSED")));
    }

    /** 异步通知即使通过签名校验，缺少状态也不能确认处理成功。 */
    @Test
    void missingStateIsRejectedWithoutThrowing() throws Exception {
        state("WAIT_PAY");
        assertFalse(tx.confirm(new Evidence("P","TRADE",null,9900,null,"N","NOTIFY")));
        verify(db,never()).enqueue(any());
    }

    /** 已经看到过真实交易号时，不能再按从未创建交易的规则释放库存。 */
    @Test
    void observedTradeBlocksMissingTradeShortcut() throws Exception {
        state("CLOSING");
        var waiting = new Evidence("P","TRADE","WAIT_BUYER_PAY",9900,null,null,"QUERY");
        when(db.observe(waiting)).thenReturn(1);
        assertTrue(tx.confirm(waiting));
        verify(db).audit(waiting,"TRADE_OBSERVED");
        when(db.lock("P")).thenReturn(new PaymentRecord("P","order","PW","buyer",9900,
                "CLOSING","TRADE",now,null,now,null));
        when(db.missingConfirmed("P",5)).thenReturn(1);
        assertFalse(tx.confirm(new Evidence("P",null,"NOT_FOUND",9900,null,null,"QUERY")));
        verify(db,never()).enqueue(any());
        verify(db,never()).closed(anyString());
    }
}
