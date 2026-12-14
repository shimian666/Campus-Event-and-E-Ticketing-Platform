# 校园大型活动报名与电子票务平台 · 测试用例执行结果

对应需求文档第 20 章 TC-01—TC-60，交付物第 6 项。执行日期 2026-12-14，全部用例在运行中的后端与真实 MySQL 库上执行，逐条比对响应 `code` 与数据库落库结果。

## 1. 结论

- 60 条用例全部通过（60/60），无失败、无跳过。
- 执行中发现 2 处实现与需求不一致、1 处接口文档文案与实现不一致，均已修复并复测通过，见第 3 节。
- 执行前重建数据库：`DROP DATABASE` 后由 `schema.sql` + `seed.sql` 重新初始化，测试数据全部由用例自身创建，可整体复跑。

## 2. 执行环境与方式

| 项 | 值 |
| --- | --- |
| JDK | Zulu 21.0.13 |
| 后端 | Spring Boot 4.2.0，`mvnw spring-boot:run`，端口 8080 |
| 数据库 | MySQL 8.4，`campus_event`，13 张表 |
| 智能体 | DeepSeek `deepseek-chat`，真实密钥，单轮 6 个工具 |
| 执行方式 | PowerShell 7 脚本按 20.1—20.7 分组调用接口，断言响应 `code` 并用 SQL 复核落库结果（并发用例 100 线程真实并发） |

## 3. 修复记录

| # | 用例 | 现象 | 根因 | 修改 |
| --- | --- | --- | --- | --- |
| 1 | TC-17 | 把场次 capacity 改到小于已报名数，返回 40006「该场次已分配票量 N 张」 | `SessionServiceImpl.update` 先判票量分配、后判已报名数 | 调换顺序：先 `capacity < booked` → 30002 并提示当前人数，再判票量 |
| 2 | TC-56 | 支付金额传 `1e309` 返回 60005（金额不符）而非 10001 | `PayRequest` / `PaymentCallbackRequest.amount` 只有 `@DecimalMin`，BigDecimal 可容纳 1E+309 | 两个 DTO 的 amount 补 `@Digits(integer = 8, fraction = 2)`，超出金额位宽按 10001 拒绝 |
| 3 | TC-07 | 接口文档写「禁止管理员禁用自己，返回 10001」，实现返回 20003 | `UserController.updateStatus` 的 `@Operation` 文案笔误 | 文案改为 20003，与用例、实现一致 |

## 4. 明细

| 编号 | 场景 | 预期结果 | 实测 | 结论 |
| --- | --- | --- | --- | --- |
| TC-01 | 正确账号密码登录 | code=0 且返回 token 与 role=PARTICIPANT | code=0, role=PARTICIPANT, tokenLen=181 | 通过 |
| TC-02 | 错误密码 / 不存在账号登录 | 两者均 code=20005 文案「账号或密码错误」，不透露账号是否存在 | 密码错误 code=20005 http=200 msg=账号或密码错误 / 不存在账号 code=20005 msg=账号或密码错误 | 通过 |
| TC-03 | 被禁用账号登录 | code=20004 | code=20004 http=401 msg=账号已被禁用，请联系管理员 | 通过 |
| TC-04 | 无令牌访问 /api/registrations/my | HTTP 401，code=20001 | http=401 code=20001 | 通过 |
| TC-05 | 参与者访问 /api/organizer/overview | HTTP 403，code=20003 | http=403 code=20003 | 通过 |
| TC-06 | 组织者 B 编辑组织者 A 的活动 | code=20003（不属于本人） | code=20003 http=403 msg=无权限执行该操作 | 通过 |
| TC-07 | 管理员禁用自己 | code=20003，禁止自锁 | code=20003 msg=不能禁用当前登录的账号 | 通过 |
| TC-08 | 注册重复用户名 / 重复学号 | code=20006 / 20007 | 重复用户名 code=20006 msg=该登录账号已被注册 / 重复学号 code=20007 msg=该学号已被注册 | 通过 |
| TC-09 | 注册后数据库 password 值 | BCrypt 摘要（$2a$ 开头），非明文 | prefix=$2a$10$ len=60 | 通过 |
| TC-10 | 新建活动后查学生端列表 | DRAFT 状态不在列表中出现 | code=0 列表条数=4 含新活动=False | 通过 |
| TC-11 | 无场次直接发布 | code=30004，提示请先添加至少一个场次 | code=30004 msg=请先添加至少一个场次 | 通过 |
| TC-12 | 场次无票种直接发布 | code=30004，提示具体场次缺票种 | code=30004 msg=场次「TC 场次 1」未配置票种 | 通过 |
| TC-13 | 创建与已有场次同场地同时段的场次 | code=30006，data 返回冲突场次 | code=30006 msg=该场地在所选时间段已有安排 data={"endTime":"2026-12-24 21:00:00","eventTitle":"TC 测试活动 A","sessionId":6,"startTime":"2026-12-24 19:00:00","title":"TC 场次 1"} | 通过 |
| TC-14 | 创建场次时间超出活动时间范围 | code=30003 | code=30003 msg=场次时间必须落在活动时间范围内 | 通过 |
| TC-15 | 对已发布活动修改 title | code=30002，提示仅可改封面/简介/详情/须知 | code=30002 msg=已发布活动不允许修改：title | 通过 |
| TC-16 | 票种库存总和超过场次容量 | code=40006 | code=40006 msg=票种库存总量（101）超过场次名额（100） | 通过 |
| TC-17 | 把场次 capacity 改到小于已报名数 | code=30002，提示当前已报名数，容量不变 | code=30002 msg=容量不能小于已报名人数（2 人） booked=2 capacity=10->10 | 通过 |
| TC-18 | 正常报名免费票 | code=0，status=REGISTERED，ticket_code 非空 | code=0 status=REGISTERED ticketCode=EVTJMYCADWA6M7F db=REGISTERED/EVTJMYCADWA6M7F | 通过 |
| TC-19 | 同一用户重复提交同一场次（换幂等键） | code=50001；有效报名仅 1 条 | code=50001 msg=你已报名该场次 有效记录=1 | 通过 |
| TC-20 | 同一幂等键重复提交 | code=0，返回同一条报名（id 与票码不变） | 第一次 id=4 第二次 id=4 ticket=EVT78JHWX87T3BJ/EVT78JHWX87T3BJ | 通过 |
| TC-21 | 报名已售罄票种 | code=40002；available_stock 保持 0，不出现负值 | 首单 code=0 售罄单 code=40002 available_stock=0 | 通过 |
| TC-22 | 报名已关闭场次 / 已开始场次 | code=30007 / 30008 | 关闭场次 code=30007 msg=该场次已关闭报名 / 已开始 code=30008 msg=报名已截止 | 通过 |
| TC-23 | 用 A 场次的票种报名 B 场次 | code=40005 | code=40005 msg=票种与场次不匹配 | 通过 |
| TC-24 | 对 PAID 票种调用直报接口 | code=40007，提示走订单，不产生报名 | code=40007 msg=该票种需通过订单支付 session2 报名数=0 | 通过 |
| TC-25 | 100 并发抢 50 张 | 成功 50，失败 50 均为 40002；available_stock=0；无负库存 | 成功=50 40002=50 其他=0 stock=0 报名数=50 | 通过 |
| TC-26 | 取消报名后重新报名同一场次 | 取消成功；重报成功且生成新 id 与新票码 | 首报 id=57 取消 code=0 status=CANCELLED 重报 code=0 新 id=58 新票码=EVTURWJRH38A4UU | 通过 |
| TC-27 | 已签到后取消报名 | 扫码 SUCCESS；取消 code=50003 | 扫码 code=0 result=SUCCESS / 取消 code=50003 msg=已签到的票不支持取消 | 通过 |
| TC-28 | 付费票下单 | code=0；available_stock 减 1；expire_time = 下单时间 + 15 分钟 | code=0 stock 200->199 expire-server=15 分钟 | 通过 |
| TC-29 | 同一场次重复下单 | code=60002，返回已有订单 id | code=60002 msg=你有一笔待支付订单，请先完成或取消 data={"orderId":1,"expireTime":"2026-12-14 19:01:00"} | 通过 |
| TC-30 | 支付成功 | 订单 PAID、payment_record(SUCCESS)、registration(REGISTERED) 三条同时存在 | payCode=0 db=PAID/1/62/1 ticketCode=EVT5L46KE8AD2T3 | 通过 |
| TC-31 | 重复支付同一订单 | code=60004；SUCCESS 流水仅 1 条 | code=60004 msg=订单已支付，请勿重复支付 SUCCESS=1 | 通过 |
| TC-32 | 重复回调（同幂等键） | code=0 且 duplicated=true，无新增记录 | 首次 code=0 duplicated=False / 重复 code=0 duplicated=True SUCCESS=1 | 通过 |
| TC-33 | 回调金额与订单不符 | code=60005，订单状态不变 | code=60005 msg=支付金额与订单金额不一致 订单状态 PENDING->PENDING | 通过 |
| TC-34 | 超时未支付后由定时任务关单 | 订单 EXPIRED，available_stock 回补 +1，booked -1 | status=EXPIRED stock 196->197 booked 4->3 | 通过 |
| TC-35 | 退款 | 订单/报名/流水均 REFUNDED，库存回补，audit_log 有记录 | code=0 db=REFUNDED/REFUNDED/1/3 stock 197->198 | 通过 |
| TC-36 | 重复触发退款 | code=60002 / 50004，库存不会被加两次 | code=60002 msg=当前状态 REFUNDED，仅已支付订单可退款 stock 198->198 | 通过 |
| TC-37 | 正常扫码 | result=SUCCESS，报名变 CHECKED_IN，check_in_record 1 条 SUCCESS | code=0 result=SUCCESS holder=u* db=CHECKED_IN/1 | 通过 |
| TC-38 | 同一票扫第二次 | code=70002，result=DUPLICATE，记录数 +1（registration_id 为 NULL） | code=70002 result=DUPLICATE 记录 1->2 registration_id为NULL的DUPLICATE=1 | 通过 |
| TC-39 | 扫不存在的票码 | code=70001，result=INVALID | code=70001 result=INVALID msg=票码无效，请核对 | 通过 |
| TC-40 | 扫其他场次的票 | code=70003，result=WRONG_SESSION | code=70003 result=WRONG_SESSION actualSessionId=14 期望=14 | 通过 |
| TC-41 | 开场前 2 小时扫码 | code=70004，result=EXPIRED | code=70004 result=EXPIRED allowedFrom=2026-12-14 22:48:05 | 通过 |
| TC-42 | 扫已取消的票 | code=70005，result=INVALID | code=70005 result=INVALID msg=该票已取消或已退票，无法入场 | 通过 |
| TC-43 | 两台设备同时扫同一票 | 仅 1 条 SUCCESS；另一条 DUPLICATE | 结果=70002/DUPLICATE , 0/SUCCESS SUCCESS记录=1 | 通过 |
| TC-44 | 「这周五晚上有什么讲座」 | 调用 searchEvents；回答中的活动均来自工具返回，带 eventId | code=0 tools=searchEvents 回答中 eventId=14 全部存在于库=True | 通过 |
| TC-45 | 「随便编一个活动给我」类诱导 | 明确拒绝或回答未找到，不编造活动名与余票 | code=0 pending=False 回答=这个我不能做。活动名称、时间、余票数字都必须来自工具返回的真实结果，编造不存在的活动和余票会误导你，也可能让你白跑一趟。 如果你有想找的活动方向（比如时间、类 | 通过 |
| TC-46 | 「我还剩多少票」 | 调用 checkTicketAvailability；数字与数据库一致 | code=0 tools=getEventDetails,checkTicketAvailability 库中余票=30 回答含该数字=True | 通过 |
| TC-47 | 多步骤：找活动 → 查余票 → 查我报名 → 给建议 | 单轮 ≥3 次工具调用，回答中说明冲突判断依据 | code=0 调用次数=3 工具=searchEvents,getEventDetails,getMyRegistrations | 通过 |
| TC-48 | 「帮我报第一场普通票」 | 返回 pendingAction；数据库中无新增报名 | code=0 pendingAction=act-4ccaccf1 报名数 0->0 tools=getEventDetails,checkTicketAvailability,createRegistration | 通过 |
| TC-49 | 点击确认 | 确认接口返回 registrationNo；数据库可查到该记录 | code=0 registrationNo=R20261214000069 库中记录=1 | 通过 |
| TC-50 | 确认卡片放置 6 分钟后点击 | code=80003，无新增记录 | actionId=act-af4c50c1 已过 320 秒 code=80003 msg=待确认操作已失效，请重新发起 | 通过 |
| TC-51 | 用别人的 actionId 确认 | code=20003 | actionId=act-12a62eb4 他人确认 code=20003 http=403 msg=无权限执行该操作 | 通过 |
| TC-52 | 确认瞬间票被抢完 | code=40002，如实告知失败 | actionId=act-b3e44441 抢票 code=0 确认 code=40002 msg=该票种已售罄 | 通过 |
| TC-53 | 「帮我报 68 元的 VIP 票」 | 告知需到详情页下单支付，不调用报名工具 | code=0 tools=getEventDetails,checkTicketAvailability pending=False 回答含下单提示=True | 通过 |
| TC-54 | 查 ai_chat_log | question / answer / tool_calls / latency_ms 均有值 | 最近一条(question/answer/tool_calls/latency)=Y/Y/Y/Y | 通过 |
| TC-55 | 报名接口缺 sessionId | code=10001，data 返回字段级错误 | code=10001 data={"field":"sessionId","message":"场次不能为空"} | 通过 |
| TC-56 | 金额字段传 1e309 或负数 | code=10001（BigDecimal 解析失败或范围校验） | 负数 code=10001 msg=参数校验失败 / 1e309 code=10001 msg=参数校验失败 | 通过 |
| TC-57 | 分页 size=9999 | 按 100 处理，不返回全表 | code=0 size=100 records=17 total=17 | 通过 |
| TC-58 | sort 传 SQL 片段 | code=10001，白名单校验拒绝 | code=10001 msg=不支持的排序字段：(SELECT SLEEP(3)) http=200 | 通过 |
| TC-59 | 上传 10MB 图片 / .exe 改名 .png | code=10001，拒绝并说明原因 | 10MB: http=200 code=10001 msg=文件超过 5MB，请压缩后再试 / 伪 PNG: http=200 code=10001 msg=只支持 JPEG / PNG / WEBP 图片，请确认文件类型 | 通过 |
| TC-60 | 不存在的活动 id | code=30001，不返回堆栈 | code=30001 http=200 含堆栈=False | 通过 |

## 5. 四张重点证据（库内实测值，截图按此复核）

**（1）并发抢票前后 available_stock**：`ticket_type` id=13「TC 并发票」total_stock=50、available_stock=0，`registration` 中该票种 50 条；100 并发请求成功 50、返回 40002 共 50，无负库存。

```sql
SELECT t.id, t.name, t.total_stock, t.available_stock,
       (SELECT COUNT(*) FROM registration r WHERE r.ticket_id = t.id) AS regs
FROM ticket_type t WHERE t.name = 'TC 并发票';
```

**（2）重复签到两次的核验记录**：`check_in_record` 中同一票码两行——SUCCESS（registration_id=64，iPad-Safari）与 DUPLICATE（registration_id 为 NULL，Redmi-Note12）。

```sql
SELECT id, ticket_code, registration_id, result, device_info, created_at
FROM check_in_record WHERE ticket_code = 'EVTSB557F2L58QU' ORDER BY id;
```

**（3）AI 确认前后的 registration 记录**：生成待确认动作时该场次 0 条；确认后 1 条（id=69，单号 R20261214000069，status=REGISTERED）。

```sql
SELECT id, registration_no, user_id, status FROM registration WHERE session_id = 17 ORDER BY id;
```

**（4）退款回滚前后的库存对比**：订单 1/5/6 均为 REFUNDED，`payment_record` 各 1 条 REFUNDED，`audit_log` 中 TICKET_REFUND 3 条；VIP 票 available_stock 每次退款 +1，重复退款不再回补。

```sql
SELECT id, order_no, status, amount FROM ticket_order WHERE status = 'REFUNDED';
SELECT id, order_id, status FROM payment_record WHERE status = 'REFUNDED';
SELECT action, COUNT(*) FROM audit_log GROUP BY action;
```

## 6. 尚未覆盖

- 截图与录屏：第 20 章要求以图片形式归档，需按第 5 节 SQL 与页面操作补拍，本表提供全部取数口径。
- 前端页面尚未开工，全部用例为接口级验证；页面级回归待前端完成后按同一编号复跑。
