-- 初始化数据
USE `campus_trade`;

INSERT INTO `category` (`id`, `name`, `parent_id`, `sort`)
VALUES (1, '教材书籍', 0, 1),
       (2, '电子数码', 0, 2),
       (3, '生活用品', 0, 3),
       (4, '运动户外', 0, 4),
       (5, '美妆护肤', 0, 5)
ON DUPLICATE KEY UPDATE `name` = VALUES(`name`);
