package cn.training.ticketing.payment.mapper;

import cn.training.ticketing.common.config.PaymentProperties;
import cn.training.ticketing.common.entity.PaymentRecord;
import cn.training.ticketing.common.message.PaymentEvent;
import cn.training.ticketing.common.vo.PaymentVO.*;
import org.apache.ibatis.annotations.Mapper;
import java.util.List;

/** 支付库的流水、核对日志和待发送消息共同参与本地事务。 */
@Mapper
public interface PaymentMapper {
    void init(PaymentEvent order);
    PaymentRecord lock(String no);
    PaymentRecord byOrder(String id);
    List<PaymentRecord> records(String buyer, int offset);
    List<PaymentRecord> exceptions();
    void beginClose(String no);
    /** 保存已经确认存在的渠道交易号，关单重试时不能再走查无交易分支。 */
    int observe(Evidence evidence);
    void paid(Evidence evidence);
    /** 过期后连续查无交易才可关单，一次查无结果只能记为观察值。 */
    int missingConfirmed(String no,int intervalSeconds);
    void closed(String no);
    void conflict(String no);
    void audit(Evidence evidence,String result);
    List<String> due(int batch);
    int claim(String no, PaymentProperties.Query policy);
    void enqueue(Notice message);
    List<Notice> pending(int batch);
    void sent(String id);
    void retry(String id, int maxSeconds);
}
