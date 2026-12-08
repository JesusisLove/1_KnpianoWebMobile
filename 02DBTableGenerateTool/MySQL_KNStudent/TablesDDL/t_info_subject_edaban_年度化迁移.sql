-- ============================================================
-- t_info_subject_edaban 子科目价格年度化 迁移脚本
-- 设计书：4_KNPianoDoc/2_KnPiano/1_设计文档/3_档案管理/5子科目价格年度化功能/02_详细设计.md 2.1
-- 执行顺序：测试库 → 确认 → 生产库
-- 必须在视图 v_info_subject_edaban 修改之前执行（视图要用 subject_year 字段）
-- 只执行一次。重复执行第1步会报「字段已存在」错误。
-- ============================================================

-- 1. 追加年度字段，现有记录全部设为 2026
ALTER TABLE t_info_subject_edaban
  ADD COLUMN subject_year INT NOT NULL DEFAULT 2026 AFTER subject_sub_id;

-- 2. 去掉默认值（以后的新增记录必须明确写年度）
ALTER TABLE t_info_subject_edaban
  ALTER COLUMN subject_year DROP DEFAULT;

-- 3. 主键改为 (subject_id, subject_sub_id, subject_year)
--    注意：必须在同一条 ALTER 里先删后加。
--    外键 subject_edaban(subject_id) 依赖以 subject_id 开头的索引，
--    分成两条语句时，单独 DROP PRIMARY KEY 会报 1553 错误。
ALTER TABLE t_info_subject_edaban
  DROP PRIMARY KEY,
  ADD PRIMARY KEY (subject_id, subject_sub_id, subject_year);

-- 4. 确认
SELECT subject_year, COUNT(*) FROM t_info_subject_edaban GROUP BY subject_year;
