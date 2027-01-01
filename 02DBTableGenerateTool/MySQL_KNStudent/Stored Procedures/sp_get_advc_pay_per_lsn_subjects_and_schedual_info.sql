DELIMITER //

DROP PROCEDURE IF EXISTS sp_get_advc_pay_per_lsn_subjects_and_schedual_info //

CREATE DEFINER=`root`@`%` PROCEDURE `sp_get_advc_pay_per_lsn_subjects_and_schedual_info`(
    IN p_stuId VARCHAR(32),
    IN p_yearMonth VARCHAR(7),
    -- IN p_lessonCount INT,
    -- 2026-12-22 按课时预支付改善（勾选式）：预支付课时以半节为单位（例：18.5 节），INT 会把 18.5 四舍五入成 19
    IN p_lessonCount DECIMAL(5,1),
    IN p_subjectId VARCHAR(32),
    IN p_subjectSubId VARCHAR(32),
    -- 2026-12-18 按课时预支付改善（勾选式）：新课（模式 A）的节数。NULL = 自动推算；画面的「＋」用它指定要排到第几节新课
    IN p_newCount INT
)
BEGIN
    -- ============================================================
    -- 按课时预支付：推算排课日期（Preview）
    --
    -- 2026-12-18 按课时预支付改善（勾选式）：改为先列既存课程，再排未来的新课（见下面的修改记录）
    --   1: 指定月 1 号以后的既存课程，按日期升序（没付清的全部返回，不受 N 限制）
    --   2: 未来的新课（模式 A），排在最后一节课之后的固定排课日
    -- （原来：双指针合并遍历）
    --   数据源1: 固定排课候选日期（每周+7天推算）
    --   数据源2: 既存非固定课程（CURSOR按日期升序）
    -- 按日期顺序合并处理，返回N条有效记录。
    --
    -- 处理模式：
    --   A = 无既存课程 → 全新创建
    --   B = 未签到既存课程 → 复用lesson
    --   C = 已签到未支付既存课程 → 复用lesson+fee
    --   D = 已签到已支付 或 已有预支付记录 → 处理对象外（不计入N）
    --
    -- 2026-12-17 按课时预支付改善（勾选式）：
    --   ① 从指定月的 1 号开始找课（原来从指定月第一个固定排课日开始，早于该日的课被漏掉）
    --   ② 每行追加返回：课程实际时长 class_duration、节数 lsn_count、实际金额 actual_fee、备注 memo
    --      节数 = 实际时长 ÷ 每节标准分钟（最大为 1）；实际金额 = 单价 × 节数（零碎课按实际时长折算）
    --
    -- 2026-12-18 按课时预支付改善（勾选式）：「＋」的规则纠正
    --   ① 没付清的既存课（模式 B、C）全部返回，不受预支付课时 N 的限制
    --   ② 新课（模式 A）只排在最后一节课（含已付清的课，看调课后的日期）之后的固定排课日；一节课都没有时从指定月 1 号起找
    --   ③ 追加参数 p_newCount（新课的节数）
    --
    -- 2026-12-20 按课时预支付改善（勾选式）：每行追加返回调课日期 lsn_adjusted_date（没调过课、新课时为 NULL）
    --   画面的「推算排课日期」列有调课日期时显示调课日期。schedual_date 不变，单价和课费月份仍按它计算
    -- 2026-12-21 按课时预支付改善（勾选式）：既存课程按画面显示的日期排列（找课范围仍按 schedual_date）
    -- 2026-12-22 按课时预支付改善（勾选式）：预支付课时 N 以半节为单位，参数 p_lessonCount 由 INT 改为 DECIMAL(5,1)。新课仍只能是整节
    -- ============================================================

    DECLARE v_first_day DATE;
    DECLARE v_next_fixed_date DATETIME;
    DECLARE v_fixed_week VARCHAR(3);
    DECLARE v_fixed_hour INT;
    DECLARE v_fixed_minute INT;
    DECLARE v_target_weekday INT;
    DECLARE v_processed_count INT DEFAULT 0;
    -- 2026-12-18 按课时预支付改善（勾选式）：既存课程要全部返回，不再限制循环次数
    -- DECLARE v_iteration INT DEFAULT 0;
    -- DECLARE v_max_iteration INT DEFAULT 100;
    DECLARE v_last_date DATETIME;                          -- 最后一节课的日期（推算新课的基准）
    DECLARE v_new_total INT DEFAULT p_newCount;            -- 要排的新课节数
    DECLARE v_new_count INT DEFAULT 0;                     -- 已排的新课节数
    DECLARE v_auto_lsn_count DECIMAL(10,4) DEFAULT 0;      -- 画面会自动勾选的既存课节数
    DECLARE v_auto_stopped INT DEFAULT 0;                  -- 1 = 有既存课因为超出 N 没勾

    -- 每次迭代用到的变量
    DECLARE v_current_date DATETIME;
    DECLARE v_current_lesson_id VARCHAR(50);
    DECLARE v_current_fee_id VARCHAR(50);
    -- DECLARE v_exist_count INT;  -- 2026-12-18 按课时预支付改善（勾选式）：不再使用
    DECLARE v_fee_count INT;
    DECLARE v_pay_count INT;
    DECLARE v_advc_count INT;
    DECLARE v_mode VARCHAR(1);

    -- 学生档案信息
    DECLARE v_stu_name VARCHAR(100);
    DECLARE v_subject_name VARCHAR(100);
    DECLARE v_subject_sub_name VARCHAR(100);
    DECLARE v_subject_price DECIMAL(10,2);
    DECLARE v_minutes_per_lsn INT;

    /* 2026-11-16 BUG-20261116 按课时预支付每节课按自己的排课日期所在的档案钢琴级别价格区间取子科目和单价：每节课按自己的排课日期取的档案信息 */
    DECLARE v_row_sub_id VARCHAR(32);
    DECLARE v_row_sub_name VARCHAR(100);
    DECLARE v_row_price DECIMAL(10,2);
    DECLARE v_row_minutes INT;

    /* 2026-12-17 按课时预支付改善（勾选式）：每节课的实际时长、节数、实际金额、备注 */
    DECLARE v_row_duration INT;
    DECLARE v_row_lsn_count DECIMAL(10,4);
    DECLARE v_row_actual_fee DECIMAL(10,2);
    DECLARE v_row_memo VARCHAR(255);
    DECLARE v_row_adjusted_date DATETIME;                  -- 2026-12-20 按课时预支付改善（勾选式）：调课日期

    -- ============================
    -- 1. 获取固定排课信息
    -- ============================
    SELECT fixed_week, fixed_hour, fixed_minute
    INTO v_fixed_week, v_fixed_hour, v_fixed_minute
    FROM v_earliest_fixed_week_info
    WHERE stu_id = p_stuId AND subject_id = p_subjectId
    LIMIT 1;

    -- 如果没有固定排课信息，返回空结果集
    IF v_fixed_week IS NULL THEN
        SELECT NULL AS stu_id, NULL AS stu_name,
               NULL AS subject_id, NULL AS subject_name,
               NULL AS subject_sub_id, NULL AS subject_sub_name,
               NULL AS lesson_type, NULL AS schedual_date,
               NULL AS subject_price, NULL AS minutes_per_lsn,
               NULL AS processing_mode, NULL AS existing_lesson_id,
               NULL AS existing_fee_id, NULL AS sequence_no,
               -- 2026-12-17 按课时预支付改善（勾选式）：追加的返回项目
               NULL AS class_duration, NULL AS lsn_count,
               NULL AS actual_fee, NULL AS memo,
               -- 2026-12-20 按课时预支付改善（勾选式）：追加调课日期
               NULL AS lsn_adjusted_date
        WHERE 1 = 0;
        -- 直接退出，不做后续处理
    ELSE
        -- ============================
        -- 2. 获取学生档案的科目信息
        -- ============================
        SELECT
            stu_name,
            subject_name,
            subject_sub_name,
            CASE WHEN lesson_fee_adjusted > 0 THEN lesson_fee_adjusted
                 ELSE lesson_fee
            END,
            minutes_per_lsn
        INTO v_stu_name, v_subject_name, v_subject_sub_name, v_subject_price, v_minutes_per_lsn
        FROM v_latest_subject_info_from_student_document
        WHERE stu_id = p_stuId
          AND subject_id = p_subjectId
          AND subject_sub_id = p_subjectSubId
        LIMIT 1;

        -- ============================
        -- 3. 指定月 1 号和固定排课日的星期（2026-12-18 按课时预支付改善（勾选式）：原来在这里计算对象月第一个固定排课日）
        -- ============================
        SET v_first_day = DATE(CONCAT(p_yearMonth, '-01'));

        -- 将固定星期转换为MySQL的DAYOFWEEK值（1=Sun, 2=Mon, ..., 7=Sat）
        SET v_target_weekday = CASE v_fixed_week
            WHEN 'Sun' THEN 1
            WHEN 'Mon' THEN 2
            WHEN 'Tue' THEN 3
            WHEN 'Wed' THEN 4
            WHEN 'Thu' THEN 5
            WHEN 'Fri' THEN 6
            WHEN 'Sat' THEN 7
        END;

        -- 2026-12-18 按课时预支付改善（勾选式）：新课改为排在最后一节课之后，日期在 5.1 推算
        -- -- 计算对象月的第一个固定排课日期
        -- IF DAYOFWEEK(v_first_day) <= v_target_weekday THEN
            -- SET v_next_fixed_date = DATE_ADD(v_first_day, INTERVAL (v_target_weekday - DAYOFWEEK(v_first_day)) DAY);
        -- ELSE
            -- SET v_next_fixed_date = DATE_ADD(v_first_day, INTERVAL (7 - DAYOFWEEK(v_first_day) + v_target_weekday) DAY);
        -- END IF;

        -- -- 加上时间部分（时:分）
        -- SET v_next_fixed_date = CAST(CONCAT(DATE(v_next_fixed_date), ' ',
            -- LPAD(v_fixed_hour, 2, '0'), ':', LPAD(v_fixed_minute, 2, '0'), ':00') AS DATETIME);

        -- ============================
        -- 4. 创建结果临时表
        -- ============================
        DROP TEMPORARY TABLE IF EXISTS temp_preview_result;
        CREATE TEMPORARY TABLE temp_preview_result (
            stu_id VARCHAR(32),
            stu_name VARCHAR(100),
            subject_id VARCHAR(32),
            subject_name VARCHAR(100),
            subject_sub_id VARCHAR(32),
            subject_sub_name VARCHAR(100),
            lesson_type INT,
            schedual_date DATETIME,
            subject_price DECIMAL(10,2),
            minutes_per_lsn INT,
            processing_mode VARCHAR(1),
            existing_lesson_id VARCHAR(50),
            existing_fee_id VARCHAR(50),
            sequence_no INT,
            -- 2026-12-17 按课时预支付改善（勾选式）：追加的返回项目
            class_duration INT,
            lsn_count DECIMAL(10,4),
            actual_fee DECIMAL(10,2),
            memo VARCHAR(255),
            -- 2026-12-20 按课时预支付改善（勾选式）：追加调课日期
            lsn_adjusted_date DATETIME
        );

        -- ============================
        -- 5. 遍历循环：先既存课程，后未来的新课
        --    使用嵌套BEGIN...END块隔离CURSOR和CONTINUE HANDLER的作用域，
        --    防止影响外层的SELECT INTO语句。
        -- ============================
        BEGIN
            DECLARE v_nfix_done INT DEFAULT 0;
            DECLARE v_nfix_lesson_id VARCHAR(50);
            DECLARE v_nfix_date DATETIME;

            -- 2026-12-18 按课时预支付改善（勾选式）：改为取全部既存课程（含固定时间点的课）
            -- （原来）非固定课程游标：查询该学生该科目在指定月 1 号之后的（2026-12-17 按课时预支付改善（勾选式）：原来是第一个固定排课日之后）
            -- 非固定时间点的既存课程，按日期升序
            DECLARE cur_nfix CURSOR FOR
                SELECT lesson_id, schedual_date
                FROM t_info_lesson
                WHERE stu_id = p_stuId
                  AND subject_id = p_subjectId
                  -- 2026-11-17 BUG-20261116 按课时预支付每节课按自己的排课日期所在的档案钢琴级别价格区间取子科目和单价：去掉子科目条件，只按 学生 + 科目 + 日期 找既存课程。
                  -- 原因：p_subjectSubId 是画面下拉框的子科目（档案里最高的级别）。要预支付的课落在
                  --       更早的档案钢琴级别价格区间时，既存课程的子科目和它不同，会找不到，被错判成模式 A，同一天多建一节课。
                  -- AND subject_sub_id = p_subjectSubId
                  -- 2026-12-17 按课时预支付改善（勾选式）：找课起点改为指定月的 1 号。
                  -- 原因：原来从指定月第一个固定排课日开始，指定月里早于该日的非固定课程会被漏掉。
                  -- AND schedual_date >= v_next_fixed_date
                  AND schedual_date >= v_first_day
                  AND del_flg = 0
                  -- AND NOT (
                      -- DAYOFWEEK(schedual_date) = v_target_weekday
                      -- AND HOUR(schedual_date) = v_fixed_hour
                      -- AND MINUTE(schedual_date) = v_fixed_minute
                  -- )
                -- 2026-12-21 按课时预支付改善（勾选式）：明细按画面显示的日期排列（有调课日期用调课日期，没有用计划排课日期）
                -- ORDER BY schedual_date;
                ORDER BY COALESCE(lsn_adjusted_date, schedual_date), schedual_date;

            DECLARE CONTINUE HANDLER FOR NOT FOUND SET v_nfix_done = 1;

            -- 打开游标，取出第一条既存课程
            OPEN cur_nfix;
            FETCH cur_nfix INTO v_nfix_lesson_id, v_nfix_date;

            -- 主循环
            -- WHILE v_processed_count < p_lessonCount AND v_iteration < v_max_iteration DO
            main_loop: LOOP

                -- 初始化每次迭代的变量
                SET v_current_lesson_id = NULL;
                SET v_current_fee_id = NULL;
                SET v_current_date = NULL;
                SET v_mode = NULL;

                -- ============================================
                -- 5.1 选择下一个要处理的日期
                -- ============================================
                /* 2026-12-18 按课时预支付改善（勾选式）「＋」的规则纠正 修正开始
                   原因：原来把固定排课日候选和既存课程按日期合并，取满 N 条为止。这样会
                         ① 超出 N 的没付清的既存课不显示；
                         ② 在两节课中间空着的固定排课日（日期可能已经过去）补建新课；
                         ③ 「＋」追加时取到的是既存课，而不是未来的新课。
                         改为：先取完全部既存课程，再把新课（模式 A）排在最后一节课之后。
                   原来的代码（已停用）： */
                -- IF v_nfix_done = 0 AND v_nfix_date < v_next_fixed_date THEN
                    -- -- ─── 非固定课程日期更早 → 先处理非固定课程 ───
                    -- SET v_current_date = v_nfix_date;
                    -- SET v_current_lesson_id = v_nfix_lesson_id;

                    -- -- 预取下一条非固定课程（为下次循环做准备）
                    -- FETCH cur_nfix INTO v_nfix_lesson_id, v_nfix_date;

                -- ELSE
                    -- -- ─── 固定候选日期更早（或非固定已耗尽）→ 处理固定日期 ───
                    -- SET v_current_date = v_next_fixed_date;

                    -- -- 检查该固定日期是否有既存课程
                    -- SELECT COUNT(*) INTO v_exist_count
                    -- FROM t_info_lesson
                    -- WHERE stu_id = p_stuId
                      -- AND subject_id = p_subjectId
                      -- -- 2026-11-17 BUG-20261116 按课时预支付每节课按自己的排课日期所在的档案钢琴级别价格区间取子科目和单价：去掉子科目条件（原因见上面的游标 cur_nfix）
                      -- -- AND subject_sub_id = p_subjectSubId
                      -- AND schedual_date = v_next_fixed_date
                      -- AND del_flg = 0;

                    -- IF v_exist_count > 0 THEN
                        -- -- 固定日期有既存课程 → 获取lesson_id
                        -- SELECT lesson_id INTO v_current_lesson_id
                        -- FROM t_info_lesson
                        -- WHERE stu_id = p_stuId
                          -- AND subject_id = p_subjectId
                          -- -- 2026-11-17 BUG-20261116 按课时预支付每节课按自己的排课日期所在的档案钢琴级别价格区间取子科目和单价：去掉子科目条件（原因见上面的游标 cur_nfix）
                          -- -- AND subject_sub_id = p_subjectSubId
                          -- AND schedual_date = v_next_fixed_date
                          -- AND del_flg = 0
                        -- LIMIT 1;
                    -- END IF;
                    -- -- 如果v_exist_count = 0，则v_current_lesson_id仍为NULL → 模式A

                    -- -- 固定日期指针前进+7天
                    -- SET v_next_fixed_date = DATE_ADD(v_next_fixed_date, INTERVAL 7 DAY);
                -- END IF;
                IF v_nfix_done = 0 THEN
                    -- ─── 还有既存课程 → 按日期顺序处理 ───
                    SET v_current_date = v_nfix_date;
                    SET v_current_lesson_id = v_nfix_lesson_id;

                    -- 预取下一条既存课程（为下次循环做准备）
                    FETCH cur_nfix INTO v_nfix_lesson_id, v_nfix_date;

                ELSE
                    -- ─── 既存课程处理完了 → 排未来的新课（模式 A） ───

                    -- 新课的节数：p_newCount 有值时按它；没有时自动推算 =（N − 自动勾选的既存课节数）的整数部分。
                    -- 有既存课因为超出 N 没勾时，不排新课（先付清既存的课，再付未来的课）
                    IF v_new_total IS NULL THEN
                        SET v_new_total = IF(v_auto_stopped = 1, 0, FLOOR(p_lessonCount - v_auto_lsn_count + 0.01));
                    END IF;

                    IF v_new_count >= v_new_total THEN
                        LEAVE main_loop;
                    END IF;

                    IF v_next_fixed_date IS NULL THEN
                        -- 最后的日期：指定月 1 号以后这个科目的最后一节课（已付清的课也算；有调课日期时用调课日期）
                        SELECT MAX(COALESCE(lsn_adjusted_date, schedual_date)) INTO v_last_date
                        FROM t_info_lesson
                        WHERE stu_id = p_stuId
                          AND subject_id = p_subjectId
                          AND COALESCE(lsn_adjusted_date, schedual_date) >= v_first_day
                          AND del_flg = 0;

                        -- 从最后的日期的第二天起找；一节课都没有时，从指定月 1 号起找（不看系统当前日期）
                        SET v_next_fixed_date = IF(v_last_date IS NULL, v_first_day, DATE_ADD(DATE(v_last_date), INTERVAL 1 DAY));
                        -- 往后找最近的固定排课日（星期几），再加上时、分
                        SET v_next_fixed_date = DATE_ADD(v_next_fixed_date,
                            INTERVAL MOD(v_target_weekday - DAYOFWEEK(v_next_fixed_date) + 7, 7) DAY);
                        SET v_next_fixed_date = CAST(CONCAT(DATE(v_next_fixed_date), ' ',
                            LPAD(v_fixed_hour, 2, '0'), ':', LPAD(v_fixed_minute, 2, '0'), ':00') AS DATETIME);
                    END IF;

                    -- 课程表里这一天已经有这个科目的课时（原排课日期或调课日期是这一天），再往后找下一个固定排课日
                    WHILE EXISTS (
                        SELECT 1 FROM t_info_lesson
                        WHERE stu_id = p_stuId
                          AND subject_id = p_subjectId
                          AND (DATE(schedual_date) = DATE(v_next_fixed_date)
                               OR DATE(lsn_adjusted_date) = DATE(v_next_fixed_date))
                          AND del_flg = 0
                    ) DO
                        SET v_next_fixed_date = DATE_ADD(v_next_fixed_date, INTERVAL 7 DAY);
                    END WHILE;

                    SET v_current_date = v_next_fixed_date;
                    SET v_new_count = v_new_count + 1;
                    SET v_next_fixed_date = DATE_ADD(v_next_fixed_date, INTERVAL 7 DAY);
                END IF;
                /* 2026-12-18 按课时预支付改善（勾选式）「＋」的规则纠正 修正结束 */

                -- ============================================
                -- 5.2 判定处理模式（A/B/C/D）
                -- ============================================
                IF v_current_lesson_id IS NULL THEN
                    -- 无既存课程（仅固定候选日期会出现此情况）
                    SET v_mode = 'A';
                ELSE
                    -- 有既存课程 → 进一步判定

                    -- 5.2.1 检查是否已有预支付记录
                    SELECT COUNT(*) INTO v_advc_count
                    FROM t_info_lsn_fee_advc_pay
                    WHERE lesson_id = v_current_lesson_id
                      AND del_flg = 0;

                    IF v_advc_count > 0 THEN
                        -- 已有预支付记录 → 处理对象外（模式D）
                        SET v_mode = 'D';
                    ELSE
                        -- 5.2.2 检查课费记录
                        SELECT COUNT(*) INTO v_fee_count
                        FROM t_info_lesson_fee
                        WHERE lesson_id = v_current_lesson_id
                          AND pay_style = 0
                          AND del_flg = 0;

                        IF v_fee_count = 0 THEN
                            -- 无课费记录 → 模式B（未签到或已签到但无fee的异常情况）
                            SET v_mode = 'B';
                        ELSE
                            -- 有课费记录，获取fee_id
                            SELECT lsn_fee_id INTO v_current_fee_id
                            FROM t_info_lesson_fee
                            WHERE lesson_id = v_current_lesson_id
                              AND pay_style = 0
                              AND del_flg = 0
                            LIMIT 1;

                            -- 5.2.3 检查支付记录
                            SELECT COUNT(*) INTO v_pay_count
                            FROM t_info_lesson_pay
                            WHERE lsn_fee_id = v_current_fee_id
                              AND del_flg = 0;

                            IF v_pay_count = 0 THEN
                                -- 有fee无pay → 模式C（已签到未支付）
                                SET v_mode = 'C';
                            ELSE
                                -- 有fee有pay → 模式D（已签到已支付 → 处理对象外）
                                SET v_mode = 'D';
                            END IF;
                        END IF;
                    END IF;
                END IF;

                -- ============================================
                -- 5.3 根据模式写入结果
                -- ============================================
                IF v_mode IN ('A', 'B', 'C') THEN
                    SET v_processed_count = v_processed_count + 1;

                    /* 2026-11-16 BUG-20261116 按课时预支付每节课按自己的排课日期所在的档案钢琴级别价格区间取子科目和单价 修正开始
                       原因：原来 N 节课全部用第 2 步取到的同一个子科目和单价（看的是系统日期的最新档案）。
                             N 节课跨了档案钢琴级别价格区间时（例：11 月到 12 月，12/1 起涨价），12 月的课也按旧价格记账。
                             改为：每节课按自己的排课日期，取调整日期 ≤ 排课日期的最新一条档案的子科目和单价。
                             取不到时（排课日期早于第一条档案，用户确认不会发生）仍用第 2 步的值。
                    INSERT INTO temp_preview_result VALUES (
                        p_stuId,
                        v_stu_name,
                        p_subjectId,
                        v_subject_name,
                        p_subjectSubId,
                        v_subject_sub_name,
                        0,  -- lesson_type = 0 (按课时)
                        v_current_date,
                        v_subject_price,
                        v_minutes_per_lsn,
                        v_mode,
                        v_current_lesson_id,  -- NULL if mode A
                        v_current_fee_id,     -- NULL if mode A or B
                        v_processed_count     -- sequence_no
                    );
                    */
                    SET v_row_sub_id = p_subjectSubId;
                    SET v_row_sub_name = v_subject_sub_name;
                    SET v_row_price = v_subject_price;
                    SET v_row_minutes = v_minutes_per_lsn;

                    -- 用单独的块包住，取不到数据时不触发外层游标的 NOT FOUND 处理（否则会把 v_nfix_done 置 1）
                    BEGIN
                        DECLARE CONTINUE HANDLER FOR NOT FOUND BEGIN END;
                        SELECT
                            subject_sub_id,
                            subject_sub_name,
                            CASE WHEN lesson_fee_adjusted > 0 THEN lesson_fee_adjusted
                                 ELSE lesson_fee
                            END,
                            minutes_per_lsn
                        INTO v_row_sub_id, v_row_sub_name, v_row_price, v_row_minutes
                        FROM v_info_student_document
                        WHERE stu_id = p_stuId
                          AND subject_id = p_subjectId
                          AND adjusted_date <= DATE(v_current_date)
                        ORDER BY adjusted_date DESC
                        LIMIT 1;
                    END;

                    /* 2026-12-17 按课时预支付改善（勾选式） 修正开始
                       原因：原来每行只返回单价，零碎课也按整节计算（例：30 分钟的半节课被算成一整节的钱）。
                             改为：取既存课程的实际时长和备注，算出节数和实际金额一起返回。
                             模式 A 没有既存课程，按档案标准时长新建，节数 = 1，实际金额 = 单价。
                    INSERT INTO temp_preview_result VALUES (
                        p_stuId,
                        v_stu_name,
                        p_subjectId,
                        v_subject_name,
                        v_row_sub_id,
                        v_row_sub_name,
                        0,  -- lesson_type = 0 (按课时)
                        v_current_date,
                        v_row_price,
                        v_row_minutes,
                        v_mode,
                        v_current_lesson_id,  -- NULL if mode A
                        v_current_fee_id,     -- NULL if mode A or B
                        v_processed_count     -- sequence_no
                    );
                    */
                    SET v_row_duration = v_row_minutes;
                    SET v_row_memo = NULL;
                    SET v_row_adjusted_date = NULL;
                    IF v_current_lesson_id IS NOT NULL THEN
                        -- 用单独的块包住，取不到数据时不触发外层游标的 NOT FOUND 处理
                        BEGIN
                            DECLARE CONTINUE HANDLER FOR NOT FOUND BEGIN END;
                            SELECT IFNULL(class_duration, v_row_minutes), memo, lsn_adjusted_date
                            INTO v_row_duration, v_row_memo, v_row_adjusted_date
                            FROM t_info_lesson
                            WHERE lesson_id = v_current_lesson_id;
                        END;
                    END IF;
                    -- 一节课最多算 1 节
                    SET v_row_lsn_count = CAST(LEAST(v_row_duration, v_row_minutes) AS DECIMAL(10,4)) / v_row_minutes;
                    SET v_row_actual_fee = ROUND(v_row_price * LEAST(v_row_duration, v_row_minutes) / v_row_minutes, 2);

                    INSERT INTO temp_preview_result VALUES (
                        p_stuId,
                        v_stu_name,
                        p_subjectId,
                        v_subject_name,
                        v_row_sub_id,
                        v_row_sub_name,
                        0,  -- lesson_type = 0 (按课时)
                        v_current_date,
                        v_row_price,
                        v_row_minutes,
                        v_mode,
                        v_current_lesson_id,  -- NULL if mode A
                        v_current_fee_id,     -- NULL if mode A or B
                        v_processed_count,    -- sequence_no
                        v_row_duration,       -- class_duration
                        v_row_lsn_count,      -- lsn_count
                        v_row_actual_fee,     -- actual_fee
                        v_row_memo,           -- memo
                        v_row_adjusted_date   -- lsn_adjusted_date（NULL if mode A）
                    );
                    /* 2026-12-17 按课时预支付改善（勾选式） 修正结束 */

                    -- 2026-12-18 按课时预支付改善（勾选式）：按画面的自动勾选规则累计既存课的节数（有备注的课不勾；超过 N 的课及其后的课不勾）
                    IF v_mode IN ('B', 'C') AND CHAR_LENGTH(IFNULL(v_row_memo, '')) = 0 AND v_auto_stopped = 0 THEN
                        IF v_auto_lsn_count + v_row_lsn_count <= p_lessonCount + 0.01 THEN
                            SET v_auto_lsn_count = v_auto_lsn_count + v_row_lsn_count;
                        ELSE
                            SET v_auto_stopped = 1;
                        END IF;
                    END IF;
                    /* 2026-11-16 BUG-20261116 按课时预支付每节课按自己的排课日期所在的档案钢琴级别价格区间取子科目和单价 修正结束 */
                END IF;
                -- 模式D不插入结果表，不增加processed_count

                -- SET v_iteration = v_iteration + 1;

            -- END WHILE;
            END LOOP main_loop;

            CLOSE cur_nfix;
        END;

        -- ============================
        -- 6. 返回结果
        -- ============================
        SELECT * FROM temp_preview_result ORDER BY sequence_no;

        -- ============================
        -- 7. 清理临时表
        -- ============================
        DROP TEMPORARY TABLE IF EXISTS temp_preview_result;

    END IF;

END //

DELIMITER ;

-- 调用存储过程的示例
-- CALL sp_get_advc_pay_per_lsn_subjects_and_schedual_info('kn-stu-82', '2026-02', 7, 'kn-sub-6', 'kn-sub-6-1', NULL);
