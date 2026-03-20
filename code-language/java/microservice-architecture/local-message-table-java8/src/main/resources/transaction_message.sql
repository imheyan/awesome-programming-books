CREATE TABLE `transaction_message` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '??',
  `biz` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '??????',
  `message` text COLLATE utf8mb4_unicode_ci COMMENT '????????',
  `dbctime` datetime(3) DEFAULT CURRENT_TIMESTAMP(3) COMMENT '????',
  `dbutime` datetime(3) DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '????',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='?????';
