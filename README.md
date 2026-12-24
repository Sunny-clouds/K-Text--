# 活动票务微服务基础工程

六天课堂第一天从这里开始搭建或对照，只有模块、坐标、配置与启动类。业务接口、SQL 业务表、权限、Seata、支付宝沙箱逻辑由学生分日实现。课前单体业务体验站使用另一套工程，勿把体验站的实现复制进本工程。

## 七个 Maven 模块

| 模块 | 作用 | 端口 | MySQL |
| --- | --- | ---: | --- |
| ticketing-cloud | 根 POM、依赖版本管理 | — | — |
| ticketing-common | 普通 JAR、DTO/VO/工具包 | — | — |
| ticketing-gateway | Gateway、Sa-Token、Nacos、Reactive Redis、LoadBalancer | 18100 | 无 |
| ticketing-auth | 认证服务，登录注册、用 Sa-Token 和 Redis 管理会话，BCrypt 加密密码 | 18104 | ticketing_user |
| ticketing-user | 用户服务，MyBatis/Nacos/Redis | 18101 | ticketing_user |
| ticketing-ticket | 票务服务，MyBatis/Nacos/Redis/Feign | 18102 | ticketing_ticket |
| ticketing-payment | 支付服务，MyBatis/Nacos/Redis/Feign | 18103 | ticketing_payment |

父 POM：Java 21、Spring Boot 3.5.4、Spring Cloud 2025.0.0、Spring Cloud Alibaba 2025.0.0.0、MyBatis 3.0.3。BOM 管理 Seata 2.5.0，Nacos Client 显式指定为 3.1.0（覆盖 BOM 默认管理的 3.0.3）；父 POM 预管 Redisson 3.27.2 与支付宝 Java SDK 4.34.0.ALL。Gateway 不依赖 Web MVC、MyBatis 或 MySQL；认证和鉴权由 Sa-Token 实现，仅密码的加密与校验使用 BCrypt。

## 1. 准备本机中间件

| 环境 | 本地默认 |
| --- | --- |
| JDK / Maven | 21 / 3.9 |
| Nacos | Server 3.3.0 单机，8848 与客户端 gRPC 9848 |
| MySQL 8 | 127.0.0.1:3306，一个实例建三个库 |
| Redis | 单机 127.0.0.1:6379，默认 DB 0 |
| Seata | 2.1.0 单机（Day32 启用），8091 |
| Nginx | 18184（H5 联调与交付） |

Windows Nacos 安装目录启动：`bin\startup.cmd -m standalone`。启动 MySQL 与 Redis；用 MySQL 管理账号运行 [建库 SQL](sql/00-create-databases.sql)，只初始化三个空库。按本地环境准备开发账号，例如：

```sql
CREATE USER 'ticketing'@'127.0.0.1' IDENTIFIED BY '换成自己的密码';
GRANT SELECT, INSERT, UPDATE, DELETE ON ticketing_user.* TO 'ticketing'@'127.0.0.1';
GRANT SELECT, INSERT, UPDATE, DELETE ON ticketing_ticket.* TO 'ticketing'@'127.0.0.1';
GRANT SELECT, INSERT, UPDATE, DELETE ON ticketing_payment.* TO 'ticketing'@'127.0.0.1';
```

分日建表参考由讲义提供，使用本地管理账号执行 DDL，应用账号只负责业务 DML。不同组隔离数据库与 Nacos、Redis；不使用生产环境的账号或密钥。

## 2. 发布 Nacos 配置

打开 Nacos 控制台（127.0.0.1:8848/nacos），命名空间 public（或本组专用），Group=TICKETING_DEV，格式 YAML。保留模板中的环境变量占位。

| Data ID | 配置模板 | 内容 |
| --- | --- | --- |
| ticketing-common.yml | [公共配置](nacos/ticketing-common.yml) | 三个业务服务共用连接池、Redis、缓存、MyBatis |
| ticketing-user.yml | [用户配置](nacos/ticketing-user.yml) | 用户库 JDBC |
| ticketing-ticket.yml | [票务配置](nacos/ticketing-ticket.yml) | 票务库 JDBC |
| ticketing-payment.yml | [支付配置](nacos/ticketing-payment.yml) | 支付库 JDBC |
| ticketing-auth.yml | [认证配置](nacos/ticketing-auth.yml) | 认证服务复用的用户库 JDBC |
| ticketing-sa-token.yml | [会话配置](nacos/ticketing-sa-token.yml) | Auth 和 Gateway 使用同一份配置 |
| ticketing-gateway.yml | [网关配置](nacos/ticketing-gateway.yml) | Redis 与 lb:// 路由，无数据库配置 |

业务服务先读取 common 再读取各自配置，认证服务复用用户库的 JDBC 配置。网关和认证服务另加载 ticketing-sa-token.yml；`/internal/**` 没有对外路由。配置变更后重启对应服务。

认证服务调用 StpUtil.login() 创建随机令牌，角色写入 Redis 账号会话。Auth 和 Gateway 必须使用同一 Redis 数据库及 Sa-Token 配置。网关支持 Authorization: Bearer、satoken 和 token 请求头。剩余 30 分钟以内且通过权限校验时续期到两小时，令牌不变。POST /api/auth/logout 注销当前令牌，使用相同令牌的客户端同时失效。网关转发前清理身份头，业务服务只接受可信网关的请求。

## 3. 构建与启动

根目录执行 `mvn.cmd -DskipTests package`；首次需 Maven 仓库可达。各服务按需设置连接配置，例如：

```powershell
$env:MYSQL_USER = 'ticketing'
$secret = Read-Host 'MySQL 开发账号密码' -AsSecureString
$env:MYSQL_PASSWORD = [System.Net.NetworkCredential]::new('', $secret).Password
```

| 环境变量 | 何时设置 |
| --- | --- |
| NACOS_SERVER_ADDR / NACOS_NAMESPACE / NACOS_GROUP | Nacos 地址、命名空间 ID、服务组 |
| NACOS_USERNAME / NACOS_PASSWORD | Nacos 开认证时 |
| MYSQL_HOST / MYSQL_PORT | 默认 127.0.0.1 / 3306 |
| MYSQL_USER / MYSQL_PASSWORD | 用户名与本机密码 |
| MYSQL_SSL_MODE / MYSQL_ALLOW_PUBLIC_KEY_RETRIEVAL | JDBC 默认优先 TLS、禁止自动获取公钥；仅本地受信环境按实际配置调整 |
| REDIS_HOST / REDIS_PORT / REDIS_DATABASE | 默认 127.0.0.1 / 6379 / 0 |
| REDIS_USER / REDIS_PASSWORD | Redis ACL/密码 |
| GATEWAY_SERVICE_PORT / USER_SERVICE_PORT / TICKET_SERVICE_PORT / PAYMENT_SERVICE_PORT / AUTH_SERVICE_PORT | 默认 18100–18104 |

各服务使用独立终端启动（也可在 IDE 中启动对应 Application）：

```powershell
java -jar .\ticketing-auth\target\ticketing-auth-1.0.0-SNAPSHOT.jar
java -jar .\ticketing-user\target\ticketing-user-1.0.0-SNAPSHOT.jar
java -jar .\ticketing-ticket\target\ticketing-ticket-1.0.0-SNAPSHOT.jar
java -jar .\ticketing-payment\target\ticketing-payment-1.0.0-SNAPSHOT.jar
java -jar .\ticketing-gateway\target\ticketing-gateway-1.0.0-SNAPSHOT.jar
```

## 4. 第一天下课以前

1. Nacos 服务列表中看到同组四个服务。
2. 浏览器分别访问 18100、18101、18102、18103 的 /actuator/health；依赖正常应为 UP。
3. 验证网关按 /api/user/**、/api/events/**、/api/payment/** 等路径匹配；业务 Controller 还未写，返回 404 属正常。内部路径不经过网关。
4. 尚未添加 Mapper 时出现扫描提示属正常。日后使用 @Mapper、XML mapper 目录；票务第一次业务查询时练习 Redis 缓存。

从第二天起按正式讲义 Day31–Day35 自己添加功能：10 张业务表，2 张 undo_log 技术表，最终打包四个服务 JAR + H5 静态包。支付宝密钥文件和本地运行配置不进入共享源码。
