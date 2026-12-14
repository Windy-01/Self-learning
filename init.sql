SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS `question` (
  `question_id`     BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '题目ID，全局唯一',
  `userid`          BIGINT          NOT NULL                 COMMENT '归属学生',
  `source_batch_id` BIGINT UNSIGNED          DEFAULT NULL     COMMENT '上传批次，可空',
  `content`         JSON            NOT NULL                 COMMENT '题干 JSON',
  `image_keys`      JSON                     DEFAULT NULL     COMMENT '题干图片的 MinIO key 数组',
  `status`          ENUM('unresolved','resolved') NOT NULL DEFAULT 'unresolved' COMMENT '未解决/已解决',
  `source`          VARCHAR(128)             DEFAULT NULL     COMMENT '来源',
  `created_at`      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`question_id`),
  KEY `idx_question_user` (`userid`,`created_at`),
  KEY `idx_question_batch` (`source_batch_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='题目';

CREATE TABLE IF NOT EXISTS `questionanswer` (
  `question_id` BIGINT UNSIGNED NOT NULL COMMENT '题目ID，一题最多一份当前答案',
  `content`     MEDIUMTEXT               DEFAULT NULL COMMENT '答案/解析内容',
  `image_keys`  JSON                     DEFAULT NULL COMMENT '答案/解析图片的 MinIO key 数组',
  `version`     INT UNSIGNED    NOT NULL DEFAULT '1',
  `created_at`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`question_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='题目答案';

CREATE TABLE IF NOT EXISTS `questionbatch` (
  `source_batch_id`     BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `userid`              BIGINT          NOT NULL COMMENT '上传学生',
  `source_name`         VARCHAR(128)             DEFAULT NULL COMMENT '试卷/教材名称',
  `source_type`         ENUM('photo','scan','manual','import') NOT NULL DEFAULT 'photo',
  `original_image_keys` JSON                     DEFAULT NULL COMMENT '原始试卷图片 MinIO key 数组',
  `created_at`          DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`source_batch_id`),
  KEY `idx_questionbatch_user_created` (`userid`,`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='题目上传批次';

CREATE TABLE IF NOT EXISTS `tag` (
  `tag_id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '标签编号',
  `userid` BIGINT          NOT NULL                 COMMENT '所属学生；0 表示系统标签',
  `name`   VARCHAR(64)     NOT NULL                 COMMENT '标签名',
  PRIMARY KEY (`tag_id`),
  UNIQUE KEY `uk_tag_user_name` (`userid`,`name`),
  KEY `idx_tag_user` (`userid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='标签';

CREATE TABLE IF NOT EXISTS `questiontag` (
  `question_id` BIGINT UNSIGNED NOT NULL COMMENT '题目编号',
  `tag_id`      BIGINT UNSIGNED NOT NULL COMMENT '标签编号',
  PRIMARY KEY (`question_id`,`tag_id`),
  KEY `idx_questiontag_tag` (`tag_id`,`question_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='题目-标签关联';

CREATE TABLE IF NOT EXISTS `knowledgepoint` (
  `knowledge_point_id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '知识点编号',
  `userid`             BIGINT          NOT NULL                 COMMENT '所属学生；0 表示系统知识点',
  `name`               VARCHAR(64)     NOT NULL                 COMMENT '知识点名',
  PRIMARY KEY (`knowledge_point_id`),
  UNIQUE KEY `uk_kp_user_name` (`userid`,`name`),
  KEY `idx_kp_user` (`userid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='知识点';

CREATE TABLE IF NOT EXISTS `questionknowledgepoint` (
  `question_id`        BIGINT UNSIGNED NOT NULL COMMENT '题目编号',
  `knowledge_point_id` BIGINT UNSIGNED NOT NULL COMMENT '知识点编号',
  PRIMARY KEY (`question_id`,`knowledge_point_id`),
  KEY `idx_qkp_kp` (`knowledge_point_id`,`question_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='题目-知识点关联';

CREATE TABLE IF NOT EXISTS `reviewsheet` (
  `review_sheet_id` BIGINT UNSIGNED  NOT NULL AUTO_INCREMENT COMMENT '复习卷ID',
  `userid`          BIGINT           NOT NULL                 COMMENT '生成/作答学生',
  `title`           VARCHAR(128)              DEFAULT NULL     COMMENT '复习卷标题',
  `status`          TINYINT UNSIGNED NOT NULL DEFAULT '0'      COMMENT '0=待作答,1=作答中,2=已提交,3=已作废',
  `question_count`  INT UNSIGNED     NOT NULL DEFAULT '0'      COMMENT '生成时题目数',
  `total_score`     DECIMAL(10,2)    NOT NULL DEFAULT '0.00'   COMMENT '已评分题目的总得分',
  `total_max_score` DECIMAL(10,2)    NOT NULL DEFAULT '0.00'   COMMENT '已评分题目的总满分',
  `score_rate`      DECIMAL(6,5)              DEFAULT NULL     COMMENT '得分率=total_score/total_max_score',
  `created_at`      DATETIME         NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `submitted_at`    DATETIME                  DEFAULT NULL,
  `updated_at`      DATETIME         NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`review_sheet_id`),
  KEY `idx_reviewsheet_user_created` (`userid`,`created_at`),
  KEY `idx_reviewsheet_status` (`status`),
  CONSTRAINT `chk_reviewsheet_score` CHECK (
    `total_score` >= 0 AND `total_max_score` >= 0 AND
    `total_score` <= `total_max_score` AND
    (`score_rate` IS NULL OR (`score_rate` >= 0 AND `score_rate` <= 1))
  )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='复习卷';

CREATE TABLE IF NOT EXISTS `reviewsheetquestion` (
  `review_sheet_question_id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '复习卷题目实例ID',
  `review_sheet_id`          BIGINT UNSIGNED NOT NULL                 COMMENT '复习卷ID',
  `question_id`              BIGINT UNSIGNED NOT NULL                 COMMENT '题目ID',
  `seq_no`                   INT UNSIGNED    NOT NULL                 COMMENT '卷内顺序，从1开始',
  `content_snapshot`         JSON            NOT NULL                 COMMENT '抽题时完整题干 JSON 快照',
  `image_keys_snapshot`      JSON                     DEFAULT NULL     COMMENT '抽题时图片 MinIO key 数组快照',
  `answer_snapshot`          MEDIUMTEXT               DEFAULT NULL     COMMENT '抽题时答案快照，仅服务端判分用',
  `created_at`               DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`review_sheet_question_id`),
  UNIQUE KEY `uk_reviewsheetquestion_seq` (`review_sheet_id`,`seq_no`),
  UNIQUE KEY `uk_reviewsheetquestion_question` (`review_sheet_id`,`question_id`),
  KEY `idx_reviewsheetquestion_question` (`question_id`,`review_sheet_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='复习卷题目实例';

CREATE TABLE IF NOT EXISTS `answerrecord` (
  `answer_record_id`         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '作答记录ID',
  `userid`                   BIGINT          NOT NULL                 COMMENT '作答学生',
  `question_id`              BIGINT UNSIGNED NOT NULL                 COMMENT '题目ID',
  `source_type`              ENUM('review_sheet','question_practice','other') NOT NULL DEFAULT 'question_practice' COMMENT '作答来源',
  `review_sheet_question_id` BIGINT UNSIGNED          DEFAULT NULL     COMMENT '来源复习卷题目实例ID；非复习卷作答为空',
  `user_answer`              TEXT                     DEFAULT NULL     COMMENT '用户作答内容；NULL 表示未作答',
  `score`                    DECIMAL(10,2)            DEFAULT NULL     COMMENT '本次得分；NULL 表示未评分',
  `max_score`                DECIMAL(10,2)            DEFAULT NULL     COMMENT '本次满分',
  PRIMARY KEY (`answer_record_id`),
  KEY `idx_answerrecord_student_question` (`userid`,`question_id`),
  KEY `idx_answerrecord_source` (`source_type`,`review_sheet_question_id`),
  CONSTRAINT `chk_answerrecord_score` CHECK (
    (`score` IS NULL AND `max_score` IS NULL) OR
    (`score` IS NOT NULL AND `max_score` IS NOT NULL AND `max_score` > 0 AND `score` >= 0 AND `score` <= `max_score`)
  ),
  CONSTRAINT `chk_answerrecord_source` CHECK (
    (`source_type` = 'review_sheet' AND `review_sheet_question_id` IS NOT NULL) OR
    (`source_type` <> 'review_sheet' AND `review_sheet_question_id` IS NULL)
  )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='题目作答历史';

CREATE TABLE IF NOT EXISTS `questionstat` (
  `userid`          BIGINT          NOT NULL COMMENT '统计所属学生',
  `question_id`     BIGINT UNSIGNED NOT NULL COMMENT '题目ID',
  `attempt_count`   INT UNSIGNED    NOT NULL DEFAULT '0'       COMMENT '已评分作答次数',
  `total_score`     DECIMAL(12,2)   NOT NULL DEFAULT '0.00'    COMMENT '累计得分',
  `total_max_score` DECIMAL(12,2)   NOT NULL DEFAULT '0.00'    COMMENT '累计满分',
  `score_rate`      DECIMAL(6,5)    NOT NULL DEFAULT '0.00000' COMMENT 'total_score/total_max_score，0~1',
  `updated_at`      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`userid`,`question_id`),
  KEY `idx_questionstat_student_rate` (`userid`,`score_rate`),
  KEY `idx_questionstat_student_attempt` (`userid`,`attempt_count`),
  CONSTRAINT `chk_questionstat_score` CHECK (
    `attempt_count` >= 0 AND `total_score` >= 0 AND `total_max_score` >= 0 AND
    `total_score` <= `total_max_score` AND `score_rate` >= 0 AND `score_rate` <= 1
  )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='题目得分统计';

CREATE TABLE IF NOT EXISTS `searchsync` (
  `sync_id`       BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `question_id`   BIGINT UNSIGNED NOT NULL COMMENT '待同步题目ID',
  `operation`     ENUM('upsert','delete') NOT NULL COMMENT 'ES 同步操作',
  `status`        ENUM('pending','processing','succeeded','failed') NOT NULL DEFAULT 'pending',
  `attempt_count` INT UNSIGNED    NOT NULL DEFAULT '0',
  `last_error`    TEXT                     DEFAULT NULL,
  `created_at`    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`sync_id`),
  KEY `idx_searchsync_status` (`status`,`updated_at`),
  KEY `idx_searchsync_question` (`question_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='题目搜索索引同步任务';
