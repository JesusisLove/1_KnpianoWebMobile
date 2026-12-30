-- ============================================================
-- KNDB3020 配置脚本 - 年度固定总课时更新
-- 该模块开发完后，需要做该模块数据的初期化，请执行此文件！
-- 顺序：先执行此文件，再部署 Batch 程序（部署命令最后会重启 Batch，重启后定时执行才生效）
-- ============================================================
-- 数据库: KNStudent (192.168.50.101:*****)
-- ============================================================

-- 1. 插入批处理作业配置
INSERT INTO t_batch_job_config (
    job_id, bean_name, description, cron_expression, cron_description, target_description, batch_enabled
) VALUES (
    'KNDB3020', 'kndb3020Job', '年度固定总课时更新', '0 10 0 1 1 ?', '每年1月1日 00:10执行',
    '把前一年度固定总课时小于43节的学生，在学生档案里更新成43节', 1
);

-- 2. 插入批处理邮件配置
-- 发件人和收件人与 KNDB1010 相同
INSERT INTO t_batch_mail_config (job_id, email_from, mail_to_devloper, email_to_user, mail_content_for_user)
SELECT 'KNDB3020', email_from, mail_to_devloper, email_to_user, ''
  FROM t_batch_mail_config
 WHERE job_id = 'KNDB1010';

-- 3. 验证插入结果
SELECT '=== 作业配置 ===' as check_type;
SELECT
    job_id,
    bean_name,
    description,
    cron_expression,
    batch_enabled
FROM t_batch_job_config
WHERE job_id = 'KNDB3020';

SELECT '=== 邮件配置 ===' as check_type;
SELECT
    job_id,
    email_from,
    mail_to_devloper,
    email_to_user
FROM t_batch_mail_config
WHERE job_id = 'KNDB3020';

SELECT '=== 所有作业列表 ===' as check_type;
SELECT job_id, description, batch_enabled FROM t_batch_job_config ORDER BY job_id;
