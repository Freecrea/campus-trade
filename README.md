# Campus Trade · 校园二手交易平台

面向本校学生的二手物品交易平台。覆盖发布、搜索、下单、模拟支付、订单流转，并针对「商品详情高并发读」和「单件商品并发下单」做了缓存与并发控制。

- 技术栈：Spring Boot 3.2 · Spring Security · MyBatis-Plus · MySQL 8 · Redis 7 · SpringDoc
- 工程约定：沿用若依（RuoYi）的 `AjaxResult` / `TableDataInfo` / `BaseEntity` / 令牌与模块分层
- JDK：17

## 工程约定

统一响应结构（`AjaxResult` / `TableDataInfo`）、实体基类（`BaseEntity`）、令牌交互方式参考了主流后台脚手架的通用约定，便于协作与快速上手；业务模块划分、缓存方案、并发控制均为针对二手交易场景自行设计实现，未引入任何脚手架依赖。

## 快速启动

### 1. 准备依赖

方式 A：Docker（推荐，一条命令起 MySQL + Redis）

```bash
docker compose up -d
```

方式 B：使用本机已安装的 MySQL 8 和 Redis，手动执行 `sql/01_schema.sql`、`sql/02_init_data.sql`。

### 2. 配置数据库账号

仓库中不包含任何真实密码。请在 `src/main/resources/` 下新建 `application-local.yml`（该文件已在 `.gitignore` 中排除）：

```yaml
spring:
  datasource:
    username: root
    password: 你的数据库密码
```

也可以不建文件，直接设置环境变量 `DB_USERNAME` / `DB_PASSWORD`。

### 3. 启动应用

```bash
mvn spring-boot:run
```

- 接口文档：http://localhost:8080/swagger-ui.html
- 商品列表（免登录）：http://localhost:8080/api/products

> IDEA 里如果没有 JDK 17，可在 `File → Project Structure → SDKs` 里下载一个，不要用 JDK 27 跑 Spring Boot 3.2。

### 4. 走一遍主流程

```bash
# 注册
curl.exe -X POST http://localhost:8080/api/auth/register -H "Content-Type: application/json" -d "{\"username\":\"buyer01\",\"password\":\"123456\",\"nickName\":\"买家\"}"

# 登录，拿到 token
curl.exe -X POST http://localhost:8080/api/auth/login -H "Content-Type: application/json" -d "{\"username\":\"buyer01\",\"password\":\"123456\"}"

# 发布商品（把 TOKEN 换成上一步返回值）
curl.exe -X POST http://localhost:8080/api/products -H "Authorization: Bearer TOKEN" -H "Content-Type: application/json" -d "{\"title\":\"高数教材\",\"description\":\"九成新，无笔记\",\"price\":25.00,\"categoryId\":1,\"conditionLevel\":2}"

# 下单（Idempotency-Key 随便传一个 UUID）
curl.exe -X POST http://localhost:8080/api/orders -H "Authorization: Bearer TOKEN" -H "Idempotency-Key: 6f1c2a9e" -H "Content-Type: application/json" -d "{\"productId\":1}"

# 模拟支付
curl.exe -X POST http://localhost:8080/api/orders/{orderNo}/pay -H "Authorization: Bearer TOKEN"
```

## 目录结构

```
src/main/java/com/campus/trade
├── common            统一响应、异常、工具类
│   ├── constant      Redis key 常量
│   ├── core          AjaxResult / TableDataInfo / BaseEntity
│   ├── exception     ServiceException / 全局异常处理
│   └── utils         SecurityUtils / 订单号生成
├── config            Security、MyBatis-Plus 配置
├── framework
│   ├── aspect        WebLogAspect（AOP 请求日志与耗时统计）
│   └── security      LoginUser / TokenService / AuthTokenFilter
└── modules
    ├── auth          注册、登录、当前用户
    ├── system        SysUser 及其 Mapper
    ├── category      商品分类
    ├── product       商品（含缓存实现）
    └── order         订单、支付回调、超时关单
```

## 已实现

- 注册 / 登录 / 退出，令牌存 Redis，剩余 20 分钟自动续期
- 商品发布、修改、下架、分页列表（分类 / 关键词 / 排序）、详情
- 商品详情缓存：空值缓存防穿透、互斥锁防击穿、随机 TTL 防雪崩
- 下单幂等（Redis 幂等键）+ 商品 CAS 锁单（一物一卖）
- 支付回调幂等（`trade_no` 唯一索引 + 订单状态 CAS）
- 订单状态机：待支付 → 已支付 → 已发货 → 已完成 / 已取消
- 超时未支付订单自动关闭（30 分钟）
- 统一异常处理、参数校验、Swagger 文档、CORS
- 基于 Spring AOP 的请求日志切面，记录接口 URI、操作用户与执行耗时
- 分类列表接口，支持商品按分类筛选

## 待完成（按优先级）

1. 收藏功能（表已建，`favorite`，`uk_user_product` 唯一索引）
2. 站内通知（表已建，下单/支付/关单时写入）
3. 商品图片上传（MinIO）
4. 后台审核接口（`/api/admin/**`）
5. 把超时关单从定时任务换成 RabbitMQ 延迟消息
6. 慢 SQL 优化前后对比（EXPLAIN 验证执行计划）

## 设计要点（面试可讲）

### 1. 为什么不用秒杀方案

二手商品是「一物一卖」，没有多库存扣减。用一条条件更新就够了：

```sql
UPDATE product SET status = 2, version = version + 1 WHERE id = ? AND status = 1;
```

返回 0 表示已被别人买走。被追问「如果是秒杀多库存」时再答 Redis + Lua 预扣减、MQ 异步落库、库存回补 —— 能讲清两条路径的取舍，比只会背秒杀方案强。

### 2. 缓存三件套

- 穿透：查不到的商品写入 `__NULL__` 空值，TTL 60 秒；进阶可加布隆过滤器
- 击穿：热点 key 重建时用 `SETNX` 抢锁，只有拿到锁的线程回源，其余线程短暂等待后重读缓存
- 雪崩：基础 TTL 30 分钟 + 0~300 秒随机偏移

一致性策略：更新商品后删除缓存（Cache-Aside），接受最终一致，不做分布式事务。

### 3. 幂等

| 场景 | 手段 |
|---|---|
| 下单 | `Idempotency-Key` + Redis `SETNX`，业务失败时释放键允许重试 |
| 支付回调 | `payment_record.trade_no` 唯一索引 + 订单状态 CAS |
| 状态流转 | 所有更新都带 `WHERE status = 期望值`，并发下不会状态乱跳 |

### 4. 令牌方案取舍

用 UUID 令牌 + Redis 存登录态，而不是纯 JWT：好处是可以主动踢人、自动续期；代价是每次请求多一次 Redis 读。纯 JWT 无法主动失效，需要额外维护黑名单。

### 5. 索引设计

- `idx_status_create (status, create_time)`：默认列表固定 status + 按时间倒序，一次索引同时满足过滤和排序
- `idx_status_category_create (status, category_id, create_time)`：分类筛选场景
- `idx_buyer_status_create (buyer_id, status, create_time)`：我的订单按状态 Tab 查询
- `uk_trade_no`：支付回调幂等的数据库兜底

### 6. 定时任务 vs 延迟消息

当前用 `@Scheduled` 每分钟扫一次超时订单，实现简单但有最长 1 分钟延迟、且是轮询。生产建议 RabbitMQ 延迟消息（TTL + 死信），到期精确触发。

## 压测报告

> 工具：JMeter 5.6.3（非 GUI 模式）｜复现脚本：`stress/plan_detail.jmx`、`stress/plan_order.jmx`（通过 `-JP_ID` / `-JBUYER_TOKEN` 传参）｜原始结果文件保留在本地（已 .gitignore）
> 机器：i5-13500H（12C/16T）/ 16GB / Windows 11；被测应用、MySQL 8、Redis 7 均在本机同机部署。

### 场景一：商品详情读（缓存冷热对比）

脚本 50 线程并发，循环 40 次，共 2000 次请求 `GET /api/products/{id}`。

| 阶段 | 平均响应 | P95 | QPS | 失败数 |
|---|---|---|---|---|
| 冷启动（先 DEL 缓存 key） | 24.3 ms | 55 ms | 1167 | 0 |
| 热命中（缓存已建立） | 15.3 ms | 35 ms | 1344 | 0 |

缓存命中后平均响应下降 37%（24.3 → 15.3 ms），QPS 提升 15%；压测后确认 `product:detail:{id}` 存在于 Redis，说明读请求走缓存。冷启动首请求耗时较高（max 832 ms）是回源建缓存导致，稳态后全部命中。

### 场景二：并发下单防超卖（CAS 锁单）

脚本 100 线程同时抢同一件在售商品，循环 1 次，每个请求携带独立的 `Idempotency-Key`。

| 结果 | 数量 |
|---|---|
| 下单成功（业务 code 200） | 1 |
| 被拒（业务 code 409） | 99 |
| └ 其中命中 `lockForSale` 影响行数 = 0 | 1 |
| └ 其中命中商品状态校验（已锁定） | 98 |
| 数据库实际生成订单数 | 1 |
| 商品状态 | 1（在售）→ 2（已锁定） |

100 个并发请求最终只产生 1 笔订单，无超卖；其余 99 个被条件更新 / 状态校验拦截并返回 409。注意：项目把业务异常统一封装为 HTTP 200 + body 内 `code` 字段，所以脚本里用响应断言按 body 的 `code` 判定成功，而不是看 HTTP 状态码。

## 简历可用表述

- 独立完成校园二手交易平台后端，覆盖认证、商品、订单、支付回调 4 个模块共 18 个 RESTful 接口
- 针对「一物一卖」场景使用商品状态条件更新（CAS）+ 影响行数判断实现并发控制，未引入分布式锁
- 设计幂等键 + 唯一索引 + 状态 CAS 的多层幂等方案，解决重复下单与第三方重复回调问题
- 商品详情场景落地空值缓存、互斥重建、随机 TTL，分别对应穿透、击穿、雪崩
- 基于 Spring AOP 实现统一请求日志与耗时统计切面

> 所有性能数字必须自己压测后填写，面试官会追问压测脚本、机器配置与瓶颈位置。
