# 票岛 · 活动票务微服务

支持活动审核、多票档售票、异步抢票、订单查询与取消、支付宝沙箱支付和库存结算。尚未完成电子票、扫码核销、退款和正式支付。继续开发请先读 [新会话交接文档](HANDOFF.md)。

## 本机快速启动

以下步骤适用于已有数据库和 Nacos 配置的 Windows 开发机。前端位于 `E:\piaowu\nginx-1.30.8\html`，与后端仓库分开，需单独备份和交付。

1. 使用 JDK 21 和 Maven 3.9。启动 MySQL 8（3306）、Redis（6379）、Nacos（8848 和 9848）、RocketMQ NameServer（9876）及 Broker。Redis 需支持 XAUTOCLAIM 和 GETDEL。当前流程无需 Seata。
2. 在 [Nacos 控制台](http://localhost:8080/) 检查下方 9 份配置。命名空间 ID 为 `e60ebc59-e838-426f-915e-bfbc7ff173d0`，分组为 `TICKETING_DEV`。
3. 在工程根目录构建。Maven 未加入 PATH 时使用本机绝对路径。

```powershell
Set-Location 'E:\活动票务微服务基础工程'
java -version
& 'E:\apache-maven-3.9.12\bin\mvn.cmd' package
```

4. 在 IDEA 重新加载 Maven，按下表顺序启动各 Application。先确认端口没有旧实例。也可在各自终端运行对应 JAR，例如 `java -jar .\ticketing-ticket\target\ticketing-ticket-1.0.0-SNAPSHOT.jar`。
5. 在 `E:\piaowu\nginx-1.30.8` 运行 `.\nginx.exe -t` 检查配置。若尚未启动 Nginx，再运行 `.\nginx.exe`。前端通过 `/api/` 访问网关。浏览器在同一标签页访问 [购票首页](http://localhost:18084/)，沙箱回跳也使用 localhost。
6. 在 PowerShell 验证健康状态和公开路由。

```powershell
foreach ($port in 18101,18104,18102,18103,18100) {
    $status = Invoke-RestMethod "http://127.0.0.1:$port/actuator/health"
    Write-Host $port $status.status
}
Invoke-RestMethod 'http://localhost:18084/api/events/published'
```

## 服务与代码

根 [pom.xml](pom.xml) 管理 Spring Boot 3.5.4、Spring Cloud 2025.0.0、Spring Cloud Alibaba 2025.0.0.0、MyBatis 3.0.3、Sa-Token 1.46.0 和支付宝 SDK。Vue 3 与 Element Plus 由前端静态页面加载。

| 启动类 | 模块及端口 | 主要职责 |
| --- | --- | --- |
| UserApplication | [ticketing-user](ticketing-user/src/main) · 18101 | 账号、角色、权限与用户信息 |
| AuthApplication | [ticketing-auth](ticketing-auth/src/main) · 18104 | 注册、登录、Redis 会话 |
| TicketApplication | [ticketing-ticket](ticketing-ticket/src/main) · 18102 | 活动、票档、库存、抢票、订单及支付结算 |
| PaymentApplication | [ticketing-payment](ticketing-payment/src/main) · 18103 | 沙箱收银台、通知验签、主动查单、关单和补偿 |
| GatewayApplication | [ticketing-gateway](ticketing-gateway/src/main) · 18100 | 鉴权、续期、身份头清理和路由 |

[ticketing-common](ticketing-common/src/main/java/cn/training/ticketing/common) 是共享库，包含配置绑定、DTO、实体、VO、缓存和工具类。业务模块按 controller、service、mapper、mq、task 分层。SQL 与 Lua 位于各模块的 `src/main/resources`。

## 数据库与配置

**本机数据库已迁移。当前工作区缺少完整建库脚本和历史迁移目录。** 新环境需先取得可信的结构备份及角色、权限、授权关系等初始化数据，或恢复经核对的原始迁移脚本。不要在已有业务库上直接重跑历史迁移。仅创建空库无法完成业务初始化。

| MySQL 库 | 关键表及视图 |
| --- | --- |
| ticketing_user | users、roles、permissions、user_roles、role_permissions、effective_roles、effective_permissions |
| ticketing_ticket | events、tiers、grab_requests、orders、order_items、order_logs、user_event_quota、outbox_events、order_inbox_events |
| ticketing_payment | payment_records、payment_notify_logs、payment_outbox_events |

仓库 [nacos](nacos/) 目录只保留模板。真实密码、服务间密钥和支付宝参数由配置中心提供，勿用模板占位符覆盖已发布值。

| Data ID | 用途 |
| --- | --- |
| [ticketing-common.yml](nacos/ticketing-common.yml) | 数据源、Redis、MyBatis、订单支付时限和日志 |
| [ticketing-internal.yml](nacos/ticketing-internal.yml) | 网关、用户、票务和支付共享的服务间凭据 |
| [ticketing-sa-token.yml](nacos/ticketing-sa-token.yml) | 登录策略和续期阈值 |
| [ticketing-gateway.yml](nacos/ticketing-gateway.yml) | WebFlux 路由、超时、与认证服务相同的 Redis 会话库 |
| [ticketing-user.yml](nacos/ticketing-user.yml) | 用户及认证服务共用的 JDBC 地址 |
| [ticketing-ticket.yml](nacos/ticketing-ticket.yml) | 票务库、限流、预热、消息和关单扫描 |
| [ticketing-rocketmq.yml](nacos/ticketing-rocketmq.yml) | 生产和消费参数、抢票与支付主题 |
| [ticketing-payment.yml](nacos/ticketing-payment.yml) | 支付库、通知和返回地址、查单和关单策略 |
| [ticketing-alipay.yml](nacos/ticketing-alipay.yml) | 沙箱应用、商家标识、网关和密钥 |

各服务的 `application.yml` 当前导入项均使用 `refreshEnabled=true`。配置监听开启不保证 SDK、线程池、消息客户端或定时任务自动重建。修改这些参数或凭据后协调重启相关服务并实测。当前学习环境的 Nacos 曾允许匿名读取，限制在可信网络内，勿对公网开放。

## 业务验收与排查

1. 在 [管理页](http://localhost:18084/manage.html) 建活动，设置单笔 2 张、每人 7 张并添加两个票档。重新打开确认限购数和价格，由另一名审核员审核通过，再由主办方发布。
2. 购票人在售票期提交订单。网络重试沿用原 requestId。QUEUED 表示排队，SUCCESS 表示创建订单，付款状态在 [订单中心](http://localhost:18084/orders.html) 查看。取消未发起支付的订单，检查库存和额度只回补一次。
3. 沙箱付款后核对支付流水 SUCCESS、订单 PAID、预占转已售。金额按分存储。浏览器回跳仅展示状态，后台通过主动查单或验签后的通知确认收款。
4. 真实回调仅转发公网 HTTPS 的 `POST /api/payment/alipay/notify` 至 `http://127.0.0.1:18100/api/payment/alipay/notify`。在 Nacos 的 `ticketing-payment.yml` 设置 `ticketing.payment.notify-url` 为完整公网地址，重启 Payment 后重新发起支付。留空时依靠主动查单。
5. 排队过久依次查 Redis Stream、TicketGrabV1 消费进度、grab_requests 和 outbox_events。收款后未结算则查 payment_notify_logs、payment_outbox_events、TicketPaymentV1 和 order_inbox_events。已发起支付的订单进入 CLOSING 后保留库存，勿手工加票或直接改为已付。

回归执行 `mvn test`，完整打包执行 `mvn package`。单元测试不覆盖真实支付、公网回调或高并发性能。联调使用独立数据库、Redis 库、服务发现组和 MQ 主题。
