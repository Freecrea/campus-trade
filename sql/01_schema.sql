-- =============================================================
-- 校园二手交易平台 · 建表脚本（MySQL 8.0）
-- 执行方式：mysql -u root -p < sql/01_schema.sql
-- =============================================================

CREATE DATABASE IF NOT EXISTS `campus_trade`
    DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

USE `campus_trade`;

-- 用户表
CREATE TABLE IF NOT EXISTS `sys_user` (
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '用户ID',
    `user_name`   VARCHAR(32)     NOT NULL COMMENT '登录名',
    `nick_name`   VARCHAR(32)     NOT NULL COMMENT '昵称',
    `password`    CHAR(60)        NOT NULL COMMENT 'BCrypt 密码摘要',
    `phone`       VARCHAR(20)              DEFAULT NULL COMMENT '手机号',
    `campus`      VARCHAR(64)              DEFAULT NULL COMMENT '校区',
    `role`        VARCHAR(16)     NOT NULL DEFAULT 'USER' COMMENT '角色',
    `status`      TINYINT         NOT NULL DEFAULT 1 COMMENT '1正常 0禁用',
    `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_name` (`user_name`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '用户';

-- 商品分类
CREATE TABLE IF NOT EXISTS `category` (
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `name`        VARCHAR(32)     NOT NULL,
    `parent_id`   BIGINT UNSIGNED NOT NULL DEFAULT 0,
    `sort`        INT             NOT NULL DEFAULT 0,
    `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '商品分类';

-- 商品
CREATE TABLE IF NOT EXISTS `product` (
    `id`              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `seller_id`       BIGINT UNSIGNED NOT NULL COMMENT '卖家ID',
    `category_id`     BIGINT UNSIGNED NOT NULL COMMENT '分类ID',
    `title`           VARCHAR(80)     NOT NULL,
    `description`     TEXT            NOT NULL,
    `price`           DECIMAL(10, 2)  NOT NULL,
    `condition_level` TINYINT         NOT NULL DEFAULT 2 COMMENT '1全新 2几乎全新 3有使用痕迹',
    `status`          TINYINT         NOT NULL DEFAULT 1 COMMENT '1在售 2已锁定 3已售出 4已下架',
    `cover_url`       VARCHAR(255)             DEFAULT NULL,
    `view_count`      INT             NOT NULL DEFAULT 0,
    `favorite_count`  INT             NOT NULL DEFAULT 0,
    `version`         INT             NOT NULL DEFAULT 0 COMMENT '版本号，便于扩展乐观锁',
    `create_time`     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time`     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    -- 默认列表：status 固定 + create_time 排序
    KEY `idx_status_create` (`status`, `create_time`),
    -- 分类筛选：status + category_id + create_time
    KEY `idx_status_category_create` (`status`, `category_id`, `create_time`),
    KEY `idx_seller` (`seller_id`),
    -- 仅演示前缀索引，真实搜索建议上 ES
    KEY `idx_title` (`title`(20))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '商品';

-- 收藏
CREATE TABLE IF NOT EXISTS `favorite` (
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `user_id`     BIGINT UNSIGNED NOT NULL,
    `product_id`  BIGINT UNSIGNED NOT NULL,
    `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_product` (`user_id`, `product_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '收藏';

-- 订单（order 是关键字，表名用 trade_order）
CREATE TABLE IF NOT EXISTS `trade_order` (
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `order_no`    VARCHAR(32)     NOT NULL COMMENT '订单号',
    `buyer_id`    BIGINT UNSIGNED NOT NULL,
    `seller_id`   BIGINT UNSIGNED NOT NULL,
    `product_id`  BIGINT UNSIGNED NOT NULL,
    `amount`      DECIMAL(10, 2)  NOT NULL,
    `status`      TINYINT         NOT NULL DEFAULT 0 COMMENT '0待支付 1已支付 2已发货 3已完成 4已取消',
    `pay_time`    DATETIME                 DEFAULT NULL,
    `close_time`  DATETIME                 DEFAULT NULL,
    `version`     INT             NOT NULL DEFAULT 0,
    `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_order_no` (`order_no`),
    KEY `idx_buyer_status_create` (`buyer_id`, `status`, `create_time`),
    KEY `idx_seller_create` (`seller_id`, `create_time`),
    KEY `idx_product` (`product_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '订单';

-- 支付流水（trade_no 唯一索引 = 回调幂等的数据库兜底）
CREATE TABLE IF NOT EXISTS `payment_record` (
    `id`            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `trade_no`      VARCHAR(64)     NOT NULL COMMENT '渠道流水号',
    `order_no`      VARCHAR(32)     NOT NULL,
    `channel`       VARCHAR(16)     NOT NULL DEFAULT 'MOCK',
    `amount`        DECIMAL(10, 2)  NOT NULL,
    `status`        TINYINT         NOT NULL DEFAULT 1,
    `callback_time` DATETIME                 DEFAULT NULL,
    `create_time`   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time`   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_trade_no` (`trade_no`),
    KEY `idx_order_no` (`order_no`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '支付流水';

-- 站内通知（预留）
CREATE TABLE IF NOT EXISTS `notification` (
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `user_id`     BIGINT UNSIGNED NOT NULL,
    `type`        VARCHAR(16)     NOT NULL COMMENT 'ORDER_PAID / ORDER_CLOSED',
    `title`       VARCHAR(64)     NOT NULL,
    `content`     VARCHAR(255)    NOT NULL,
    `biz_id`      VARCHAR(64)              DEFAULT NULL,
    `is_read`     TINYINT         NOT NULL DEFAULT 0,
    `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_user_read_create` (`user_id`, `is_read`, `create_time`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '站内通知';
