package cn.training.ticketing.payment;

import cn.training.ticketing.common.config.PaymentProperties;
import cn.training.ticketing.common.entity.PaymentRecord;
import cn.training.ticketing.common.vo.PaymentVO.Evidence;
import cn.training.ticketing.payment.channel.AlipayChannel;
import cn.training.ticketing.payment.mapper.PaymentMapper;
import cn.training.ticketing.payment.service.PaymentService;
import cn.training.ticketing.payment.service.PaymentTransactions;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

/** 不访问支付宝，模拟查到待付交易后关单请求超时、成功和并发支付。 */
@ExtendWith(MockitoExtension.class)
class PaymentCloseTest {
    @Mock PaymentMapper db;
    @Mock AlipayChannel alipay;
    @Mock PaymentTransactions tx;
    @Mock PaymentProperties config;
    @InjectMocks PaymentService service;
    private final PaymentRecord record = new PaymentRecord("P","order","PW","buyer",100,"CLOSING",
            null,null,null,null,null);
    private final Evidence waiting = new Evidence("P","T","WAIT_BUYER_PAY",100,null,null,"QUERY");

    private void query(boolean stillWaiting) throws Exception {
        when(db.claim(eq("P"),any())).thenReturn(1);
        when(alipay.query(record)).thenReturn(waiting);
        when(tx.confirm(waiting)).thenReturn(stillWaiting);
    }

    @Test
    void recordsTradeBeforeCloseTimeout() throws Exception {
        query(true);
        when(alipay.close("P")).thenThrow(new java.net.SocketTimeoutException());
        service.reconcile(record);
        var order = inOrder(tx,alipay);
        order.verify(tx).confirm(waiting);
        order.verify(alipay).close("P");
        order.verifyNoMoreInteractions();
    }

    @Test
    void staleWaitCannotCloseSettledPayment() throws Exception {
        query(false);
        service.reconcile(record);
        verify(alipay,never()).close(anyString());
    }

    @Test
    void requiresConfirmedChannelClosure() throws Exception {
        query(true);
        when(alipay.close("P")).thenReturn(true);
        service.reconcile(record);
        verify(tx).confirm(new Evidence("P","T","TRADE_CLOSED",100,null,null,"QUERY"));
    }
}
