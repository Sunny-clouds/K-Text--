# 新会话交接文档

## 1. 项目/任务目标

在现有票务微服务上完成活动发布、抢票、收款、出票与核销。当前优先验证支付宝沙箱真实付款和公网异步通知，再推进电子票、检票与退款。

## 2. 当前技术栈与环境

- Windows 后端 `E:\活动票务微服务基础工程`，前端 `E:\piaowu\nginx-1.30.8\html`。Vue 3 + Element Plus 静态站从 [localhost:18084](http://localhost:18084/) 访问。
- JDK 21、Maven 3.9.12、Spring Boot 3.5.4、Spring Cloud Alibaba、MyBatis、Sa-Token、MySQL 8、Redis + Lua、RocketMQ 5.5。服务端口、启动命令和 9 份 Nacos 配置见 [README](README.md)。

## 3. 关键约束与偏好

- 中文注释覆盖关键决策、类、方法和配置。新表、字段写 COMMENT。公共类和工具类放 common，业务、MQ、任务、渠道分层。DTO 转实体优先属性拷贝，事务只放在需要的方法上。
- 先看 git status，保留用户改动和未跟踪源码。联调隔离数据库、Redis、发现组及 Topic。结束只关闭自己启动的实例。
- 查看 Nacos 实际发布值，保留用户指定的集中配置方式。密钥不写入源码、日志或对话。

## 4. 已完成事项与产物

- [网关](ticketing-gateway/src/main) 和 [公共组件](ticketing-common/src/main) 实现身份透传、RBAC、Sa-Token 注解和配置绑定。
- [票务](ticketing-ticket/src/main) 已实现活动审核、提前结束、多票档、预占、限购和订单。查 GrabService、OrderTransactions、OrderTasks 及 resources/lua。
- [支付](ticketing-payment/src/main) 已实现沙箱签名、查单、验签、关单、消息补偿。查 AlipayChannel、PaymentService、PaymentTransactions。
- 本轮修复活动限购落库、渠道交易号留存、异常状态校验和前端响应乱序。Maven 80 测试通过，另用 MySQL 临时表和前端模拟请求验证。

## 5. 关键决策及原因

Lua 预占并写 Stream，RocketMQ 异步落单。两库各用本地事务、消息表和幂等消费。关单先保留库存，确认交易结果再结算，避免付款与释放库存冲突。

## 6. 未完成事项与下一步

1. 先确认 Nacos 访问范围，仅穿透支付通知路径。按 README 配置 notify-url，重启 Payment。
2. 用沙箱买家付款，核对回调验签、流水 SUCCESS、订单 PAID、库存和重复通知。再验证关闭浏览器及付款与取消并发。
3. 补齐可复现的空库初始化材料。逐项验证动态刷新，再安排出票、核销、退款和压测。

## 7. 已知问题、失败尝试与坑

- 工作区没有旧文档提到的 sql 目录和专题文档，本机三库已有表和 50 个权限点。不要重跑迁移或覆盖 Nacos 真实配置。
- Nacos 曾允许匿名读。当前源码已启用 refreshEnabled，SDK 与定时任务的热更新尚未验证。以实际加载结果为准。
- 沙箱签名、查单和模拟通知已验证，真实付款与公网通知未验收。localhost 和 127.0.0.1 的浏览器会话不共享。

## 8. 重要上下文与术语

金额用分。库存满足 `total = available + held + sold`。抢票 SUCCESS 仅表示建单。payment_no 是商户支付流水，trade_no 是支付宝交易号。CLOSING 表示保留库存等待渠道确认。EXCEPTION 或 CONFLICT 需核账。

## 9. 新会话第一句建议提示词

> 先读 HANDOFF.md 和 README.md，检查当前工作区、服务及 Nacos 实际配置，不输出密钥。优先验证支付宝沙箱支付与回调，列出已验证项和阻塞点。保留我的运行实例，测试结束关闭你启动的服务。
