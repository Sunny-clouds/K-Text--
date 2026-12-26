package cn.training.ticketing.ticket.mapper;

import cn.training.ticketing.common.entity.GrabRequest;
import cn.training.ticketing.common.vo.OrderVO.*;
import org.apache.ibatis.annotations.Mapper;
import cn.training.ticketing.common.message.PaymentEvent;
import java.util.List;

/** 库存、额度、请求终态和消息表均在票务库，受同一个本地事务控制。 */
@Mapper
public interface OrderMapper {
    /** 按活动、订单的固定顺序加锁，使支付登记与关单串行。 */
    String lockOrder(String id);
    /** 支付流水只登记一次，重复付款复用同一商户订单号。 */
    int registerPayment(String id);
    PaymentEvent payment(String id);
    /** 标记为关单中，等待支付服务返回最终结果。 */
    int closing(String id, String reason);
    int settle(String id, java.time.LocalDateTime paid);
    /** 将已锁定票数转成已售票数，不再扣减可售量。 */
    int sell(String event, String tier, int quantity);
    int finishClose(String id, String status);
    /** 按稳定的消息 ID 检查是否已经完成库存结算。 */
    int received(String key);
    void recordPayment(String key, String id, String result);

    /** 通过用户和客户端请求号查找已提交的结果。 */
    GrabRequest request(String user, String request);
    /** 按服务端流水 ID 查询处理结果，订单 ID 与成功流水 ID 相同。 */
    GrabRequest byId(String id);
    /** 插入最终结果，联合唯一键冲突时由调用方核对已提交的流水。 */
    int claim(GrabRequest record);
    /** 保存订单主记录，购票人从抢票流水取得。 */
    void insert(Summary order);
    /** 批量保存票档快照，避免后续改价影响历史金额。 */
    void insertItems(String id, List<Item> items);
    /** 读取下单明细，关单时按原购买数量归还库存。 */
    List<Item> items(String id);
    /** 查询该订单的操作时间线。 */
    List<Log> logs(String id);
    /** 记录状态变化，系统自动关单时操作人为空。 */
    void log(String id, String previous, String status, String action, String actor);
    /** 首次购票时创建额度行，已有额度不能被重置。 */
    void initQuota(String event, String user);
    /** 正数占用个人额度，负数释放。受影响行数为零表示额度校验未通过。 */
    int quota(String event, String user, int change, int limit);
    /** 预热时只加载已占用额度的用户。 */
    List<Quota> quotas(String event);
    /** 在可售和预占之间移动票数，调用方必须校验更新行数。 */
    int stock(String event, String tier, int change);
    /** 读取订单摘要，数据归属由业务层核对。 */
    Summary order(String id);
    /** 仅更新仍待支付且符合关单条件的订单，返回零时不可重复释放资源。 */
    int close(String id, String status, String reason);
    /** 分批查找支付超时或活动已结束的待支付订单。 */
    List<String> expired(int batch);
    /** 买家和主办方查询使用不同的归属条件，身份参数由业务层提供。 */
    List<Summary> list(String buyer, String owner, String event, String status, String number, int offset, int size);
    /** 按主办方和可选活动范围汇总订单。 */
    Stats stats(String owner, String event);
    /** 在业务事务内登记一项后续任务，以流水 ID 和类型去重。 */
    void enqueue(String id, String type);
    /** 分批读取已到重试时间的未完成任务。 */
    List<Notice> notices(int batch);
    /** 记录处理完成时间，参数为任务主键。 */
    void sent(long id);
    /** 延后未完成任务的下次执行时间，避免故障时连续请求。 */
    void retry(long id, int maxSeconds);
}
