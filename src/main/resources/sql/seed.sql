-- =====================================================================
-- 校园大型活动报名与电子票务平台 —— 演示数据（seed）
-- 对应需求文档附录 D 第 2 项：4 个角色账号、3 个场地、5 个活动。
--
-- 执行方式：application.yaml 里 spring.sql.init.data-locations 指向本文件，
-- 每次启动在 schema.sql 之后执行。全部 INSERT IGNORE + 固定主键，
-- 反复启动不会产生重复数据，也不会覆盖演示过程中新产生的报名与订单。
--
-- 账号密码统一是 123456，BCrypt（cost 10）摘要见每一行。
-- 登录后按角色分别演示：
--   admin      / 123456  平台运营：用户管理、广播、平台概览、审计日志
--   organizer  / 123456  组织者：活动、场次、票种、工作台、核验、导出
--   checker    / 123456  核验员：扫码核验、核验记录
--   student    / 123456  参与者：报名、票夹、电子票、订单、智能体
--
-- 时间用 CURDATE() 相对计算，任何时候导入都落在「未来」，不会因为放太久过期。
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. 账号（4 个角色 + 2 个备用参与者，方便演示并发报名与统计分布）
-- ---------------------------------------------------------------------
INSERT IGNORE INTO sys_user (id, username, password, real_name, student_no, phone, email, role, status)
VALUES
    (1, 'admin', '$2a$10$GSrg2Gc6C3QRPlSaNIdfVeR.cNZ80Le4BaNbVxNf/ST0eX6d2npGy',
     '平台管理员', 'A0001', '13800000001', 'admin@campus.edu.cn', 'ADMIN', 1),
    (2, 'organizer', '$2a$10$GSrg2Gc6C3QRPlSaNIdfVeR.cNZ80Le4BaNbVxNf/ST0eX6d2npGy',
     '李组织', 'T0001', '13800000002', 'organizer@campus.edu.cn', 'ORGANIZER', 1),
    (3, 'checker', '$2a$10$GSrg2Gc6C3QRPlSaNIdfVeR.cNZ80Le4BaNbVxNf/ST0eX6d2npGy',
     '王核验', 'T0002', '13800000003', 'checker@campus.edu.cn', 'CHECKER', 1),
    (4, 'student', '$2a$10$GSrg2Gc6C3QRPlSaNIdfVeR.cNZ80Le4BaNbVxNf/ST0eX6d2npGy',
     '张同学', '20260001', '13800000004', 'student@campus.edu.cn', 'PARTICIPANT', 1),
    (5, 'student2', '$2a$10$GSrg2Gc6C3QRPlSaNIdfVeR.cNZ80Le4BaNbVxNf/ST0eX6d2npGy',
     '陈同学', '20260002', '13800000005', 'student2@campus.edu.cn', 'PARTICIPANT', 1),
    (6, 'student3', '$2a$10$GSrg2Gc6C3QRPlSaNIdfVeR.cNZ80Le4BaNbVxNf/ST0eX6d2npGy',
     '刘同学', '20260003', '13800000006', 'student3@campus.edu.cn', 'PARTICIPANT', 1);

-- ---------------------------------------------------------------------
-- 2. 场地（3 个，容量不同，供 M4 冲突检测与容量校验）
-- ---------------------------------------------------------------------
INSERT IGNORE INTO venue (id, name, building, capacity, deleted)
VALUES
    (1, '大学生活动中心 报告厅', '大学生活动中心', 800, 0),
    (2, '体育馆 主馆', '体育馆', 2000, 0),
    (3, '教学楼 A101 阶梯教室', '第一教学楼', 300, 0);

-- ---------------------------------------------------------------------
-- 3. 活动（5 个：4 个已发布 + 1 个草稿，全部归属 organizer）
-- ---------------------------------------------------------------------
INSERT IGNORE INTO event_info (id, title, category, tags, organizer_id, summary, description, notice,
                               venue_name, start_time, end_time, status, deleted)
VALUES
    (1, '2026 级新生开学典礼', 'LECTURE', '开学,典礼,校级',
     2, '校领导致辞与新生入学教育，全体新生参加。',
     '开学典礼包含校领导致辞、教师代表发言、新生宣誓与校园安全第一课四个环节。',
     '请提前 30 分钟入场，凭电子票扫码入场，场内禁止饮食。',
     '体育馆 主馆',
     DATE_ADD(CURDATE(), INTERVAL 7 DAY) + INTERVAL 9 HOUR,
     DATE_ADD(CURDATE(), INTERVAL 7 DAY) + INTERVAL 11 HOUR,
     'PUBLISHED', 0),
    (2, '校园十佳歌手决赛', 'SHOW', '演出,音乐,决赛',
     2, '十组选手同台竞演，现场投票决出年度十佳。',
     '决赛分两轮：第一轮十进五，第二轮冠亚季军争夺，中间穿插社团暖场表演。',
     '凭票入场，一人一票；VIP 票可提前 15 分钟入场。',
     '大学生活动中心 报告厅',
     DATE_ADD(CURDATE(), INTERVAL 10 DAY) + INTERVAL 19 HOUR,
     DATE_ADD(CURDATE(), INTERVAL 10 DAY) + INTERVAL 21 HOUR,
     'PUBLISHED', 0),
    (3, '程序设计竞赛校赛', 'CONTEST', '竞赛,编程,ACM',
     2, '个人赛，三个小时五道题，前六名进入省赛集训队。',
     '赛题覆盖数据结构、图论与动态规划；允许携带纸质资料，禁止联网。',
     '请携带学生证与自备键盘，比赛开始 30 分钟后不得入场。',
     '教学楼 A101 阶梯教室',
     DATE_ADD(CURDATE(), INTERVAL 14 DAY) + INTERVAL 13 HOUR,
     DATE_ADD(CURDATE(), INTERVAL 14 DAY) + INTERVAL 18 HOUR,
     'PUBLISHED', 0),
    (4, '社团招新嘉年华', 'CLUB', '社团,招新,嘉年华',
     2, '四十个社团集中摆摊，现场报名即可加入。',
     '各社团在活动中心一层设摊，舞台区整点轮播社团展示，凭票可领取纪念徽章。',
     '免费入场，凭票领取徽章一枚，数量有限先到先得。',
     '大学生活动中心 报告厅',
     DATE_ADD(CURDATE(), INTERVAL 5 DAY) + INTERVAL 10 HOUR,
     DATE_ADD(CURDATE(), INTERVAL 5 DAY) + INTERVAL 16 HOUR,
     'PUBLISHED', 0),
    (5, 'AI 应用开发讲座（草稿）', 'LECTURE', '讲座,AI,草稿',
     2, '面向非计算机专业的大模型应用入门。',
     '讲座介绍大模型的基本能力边界、常见应用形态与校园项目中的落地方式。',
     '草稿活动，演示「草稿对非归属者不可见」用。',
     '教学楼 A101 阶梯教室',
     DATE_ADD(CURDATE(), INTERVAL 20 DAY) + INTERVAL 19 HOUR,
     DATE_ADD(CURDATE(), INTERVAL 20 DAY) + INTERVAL 21 HOUR,
     'DRAFT', 0);

-- ---------------------------------------------------------------------
-- 4. 场次（与活动时间一致；每个活动一场，体育馆场次容量 2000）
-- ---------------------------------------------------------------------
INSERT IGNORE INTO event_session (id, event_id, title, venue_id, venue_name, start_time, end_time,
                                  capacity, booked, status, version, deleted)
VALUES
    (1, 1, '开学典礼 09:00', 2, '体育馆 主馆',
     DATE_ADD(CURDATE(), INTERVAL 7 DAY) + INTERVAL 9 HOUR,
     DATE_ADD(CURDATE(), INTERVAL 7 DAY) + INTERVAL 11 HOUR,
     2000, 0, 'OPEN', 0, 0),
    (2, 2, '决赛 19:00', 1, '大学生活动中心 报告厅',
     DATE_ADD(CURDATE(), INTERVAL 10 DAY) + INTERVAL 19 HOUR,
     DATE_ADD(CURDATE(), INTERVAL 10 DAY) + INTERVAL 21 HOUR,
     800, 0, 'OPEN', 0, 0),
    (3, 3, '校赛 13:30', 3, '教学楼 A101 阶梯教室',
     DATE_ADD(CURDATE(), INTERVAL 14 DAY) + INTERVAL 13 HOUR,
     DATE_ADD(CURDATE(), INTERVAL 14 DAY) + INTERVAL 18 HOUR,
     300, 0, 'OPEN', 0, 0),
    (4, 4, '招新嘉年华 10:00', 1, '大学生活动中心 报告厅',
     DATE_ADD(CURDATE(), INTERVAL 5 DAY) + INTERVAL 10 HOUR,
     DATE_ADD(CURDATE(), INTERVAL 5 DAY) + INTERVAL 16 HOUR,
     800, 0, 'OPEN', 0, 0),
    (5, 5, '讲座 19:00', 3, '教学楼 A101 阶梯教室',
     DATE_ADD(CURDATE(), INTERVAL 20 DAY) + INTERVAL 19 HOUR,
     DATE_ADD(CURDATE(), INTERVAL 20 DAY) + INTERVAL 21 HOUR,
     300, 0, 'OPEN', 0, 0);

-- ---------------------------------------------------------------------
-- 5. 票种（免费票为主；十佳歌手设一档付费 VIP 票，用于演示 M7 下单支付退款）
--    event_id 必须与场次所属活动一致，否则违反 fk_ticket_event / fk_ticket_session 的语义
-- ---------------------------------------------------------------------
INSERT IGNORE INTO ticket_type (id, event_id, session_id, name, type, price, total_stock, available_stock,
                                sale_start, sale_end, refundable, status, deleted)
VALUES
    (1, 1, 1, '新生免费票', 'FREE', 0.00, 2000, 2000, NULL, NULL, 1, 'ON_SALE', 0),
    (2, 2, 2, '普通票', 'FREE', 0.00, 600, 600, NULL, NULL, 1, 'ON_SALE', 0),
    (3, 2, 2, 'VIP 票', 'PAID', 80.00, 200, 200, NULL, NULL, 1, 'ON_SALE', 0),
    (4, 3, 3, '参赛选手票', 'REALNAME', 0.00, 200, 200, NULL, NULL, 1, 'ON_SALE', 0),
    (5, 3, 3, '观摩票', 'FREE', 0.00, 100, 100, NULL, NULL, 1, 'ON_SALE', 0),
    (6, 4, 4, '招新门票', 'FREE', 0.00, 800, 800, NULL, NULL, 1, 'ON_SALE', 0),
    (7, 5, 5, '讲座票', 'FREE', 0.00, 300, 300, NULL, NULL, 1, 'ON_SALE', 0);

-- ---------------------------------------------------------------------
-- 6. 一条广播通知：登录任意账号后 /api/notices 能看到，用于演示未读数与已读
--    id 用 9001 而不是 1：通知表是演示过程中增长最快的表，低位 id 容易与历史数据撞车
-- ---------------------------------------------------------------------
INSERT IGNORE INTO notice (id, user_id, event_id, type, title, content, read_flag)
VALUES
    (9001, NULL, NULL, 'EVENT_CHANGED', '平台上线公告',
     '校园大型活动报名与电子票务平台已上线，活动报名、电子票与现场扫码核验均可使用。', 0);
