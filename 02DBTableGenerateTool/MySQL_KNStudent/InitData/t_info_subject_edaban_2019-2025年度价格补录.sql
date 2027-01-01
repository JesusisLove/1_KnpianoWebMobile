-- 子科目表补 2019～2025 年度标准价格
-- 来源：学生档案按建档日期（adjusted_date）所在年度统计标准价格 lesson_fee
-- 规则：同一年有几个价格取学生最多的，人数相同取较高的；没有档案的年度复制前一年；
--       eda-4 的 2019 年写 70；kn-sub-4 eda-0 的 0 元排除；eda-11（LRSM-FTCL）全部年度为 100（生产环境用）。
-- 子科目名称取 2026 年度的名称。

START TRANSACTION;

-- ① 删除测试用的 2025 年度数据
DELETE FROM t_info_subject_edaban WHERE subject_year = 2025;

-- ② 插入 2019～2025 年度
INSERT INTO t_info_subject_edaban (subject_id, subject_sub_id, subject_year, subject_sub_name, subject_price, del_flg)
SELECT p.subject_id, p.subject_sub_id, p.y, n.subject_sub_name, p.price, 0
  FROM (
    SELECT 'kn-sub-1' subject_id, 'kn-sub-eda-1' subject_sub_id, 2019 y, 55 price
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-1',2020,55
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-1',2021,55
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-1',2022,60
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-1',2023,60
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-1',2024,60
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-1',2025,60
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-2',2019,55
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-2',2020,55
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-2',2021,60
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-2',2022,60
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-2',2023,60
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-2',2024,60
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-2',2025,60
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-3',2019,60
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-3',2020,60
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-3',2021,60
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-3',2022,60
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-3',2023,60
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-3',2024,60
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-3',2025,60
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-4',2019,70
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-4',2020,70
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-4',2021,70
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-4',2022,70
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-4',2023,70
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-4',2024,70
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-4',2025,70
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-5',2019,70
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-5',2020,70
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-5',2021,75
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-5',2022,75
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-5',2023,75
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-5',2024,75
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-5',2025,75
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-6',2019,75
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-6',2020,75
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-6',2021,80
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-6',2022,80
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-6',2023,80
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-6',2024,80
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-6',2025,80
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-7',2019,80
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-7',2020,80
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-7',2021,85
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-7',2022,85
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-7',2023,85
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-7',2024,85
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-7',2025,85
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-8',2019,85
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-8',2020,90
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-8',2021,90
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-8',2022,90
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-8',2023,90
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-8',2024,90
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-8',2025,90
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-9',2019,90
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-9',2020,90
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-9',2021,100
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-9',2022,100
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-9',2023,100
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-9',2024,100
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-9',2025,100
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-10',2019,95
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-10',2020,95
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-10',2021,95
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-10',2022,95
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-10',2023,95
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-10',2024,105
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-10',2025,105
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-11',2019,100
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-11',2020,100
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-11',2021,100
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-11',2022,100
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-11',2023,100
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-11',2024,100
    UNION ALL SELECT 'kn-sub-1','kn-sub-eda-11',2025,100
    UNION ALL SELECT 'kn-sub-2','kn-sub-eda-0',2019,55
    UNION ALL SELECT 'kn-sub-2','kn-sub-eda-0',2020,55
    UNION ALL SELECT 'kn-sub-2','kn-sub-eda-0',2021,55
    UNION ALL SELECT 'kn-sub-2','kn-sub-eda-0',2022,55
    UNION ALL SELECT 'kn-sub-2','kn-sub-eda-0',2023,55
    UNION ALL SELECT 'kn-sub-2','kn-sub-eda-0',2024,55
    UNION ALL SELECT 'kn-sub-2','kn-sub-eda-0',2025,55
    UNION ALL SELECT 'kn-sub-3','kn-sub-eda-0',2019,85
    UNION ALL SELECT 'kn-sub-3','kn-sub-eda-0',2020,85
    UNION ALL SELECT 'kn-sub-3','kn-sub-eda-0',2021,85
    UNION ALL SELECT 'kn-sub-3','kn-sub-eda-0',2022,85
    UNION ALL SELECT 'kn-sub-3','kn-sub-eda-0',2023,85
    UNION ALL SELECT 'kn-sub-3','kn-sub-eda-0',2024,85
    UNION ALL SELECT 'kn-sub-3','kn-sub-eda-0',2025,85
    UNION ALL SELECT 'kn-sub-4','kn-sub-eda-0',2019,85
    UNION ALL SELECT 'kn-sub-4','kn-sub-eda-0',2020,85
    UNION ALL SELECT 'kn-sub-4','kn-sub-eda-0',2021,85
    UNION ALL SELECT 'kn-sub-4','kn-sub-eda-0',2022,85
    UNION ALL SELECT 'kn-sub-4','kn-sub-eda-0',2023,85
    UNION ALL SELECT 'kn-sub-4','kn-sub-eda-0',2024,85
    UNION ALL SELECT 'kn-sub-4','kn-sub-eda-0',2025,85
  ) p
  JOIN t_info_subject_edaban n
    ON n.subject_id = p.subject_id
   AND n.subject_sub_id = p.subject_sub_id
   AND n.subject_year = 2026;

-- ③ 确认：应为 98 条（14 个子科目 × 7 年）
SELECT COUNT(*) FROM t_info_subject_edaban WHERE subject_year BETWEEN 2019 AND 2025;

-- ④ 确认无误后执行 COMMIT，有问题执行 ROLLBACK
-- COMMIT;
-- ROLLBACK;
