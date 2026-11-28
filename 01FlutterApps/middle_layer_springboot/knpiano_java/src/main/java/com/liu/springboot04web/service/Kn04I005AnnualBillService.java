package com.liu.springboot04web.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.liu.springboot04web.bean.Kn04I005AnnualBillBean;
import com.liu.springboot04web.bean.Kn04I005AnnualBillRowBean;
import com.liu.springboot04web.bean.Kn04I005AnnualBillStuBean;
import com.liu.springboot04web.bean.Kn04I005AnnualBillSubjectBean;
import com.liu.springboot04web.dao.Kn04I005AnnualBillDao;

/**
 * [年度账单明细] 2026-11-28
 * 把SQL取得的课时数，组装成 学生 → 科目 → 行 → 1~12月格子 的显示数据。
 * 手机端（Kn04I005AnnualBillController4Mobile）和Web端（Kn04I005AnnualBillController）共用。
 * 业务规则见：4_KNPianoDoc/2_KnPiano/1_设计文档/4_综合管理/年度账单明细功能/
 */
@Service
public class Kn04I005AnnualBillService {

    private static final String SEP = "，";       // 全角逗号
    private static final String YEN = "¥";
    private static final String ADVC_MONTHLY = "⭕️";

    private static final String PLAN = "PLAN";
    private static final String EXTRA = "EXTRA";
    private static final String PIECE = "PIECE";
    private static final String SETTLE = "SETTLE";

    @Autowired
    private Kn04I005AnnualBillDao dao;

    // 一个科目的取得数据
    private static class SubjectData {
        Kn04I005AnnualBillSubjectBean subject;
        List<Kn04I005AnnualBillBean> signed = new ArrayList<>();
        List<Kn04I005AnnualBillBean> advc = new ArrayList<>();
    }

    public List<Kn04I005AnnualBillStuBean> getAnnualBill(String year) {
        Map<String, Kn04I005AnnualBillStuBean> stuMap = new LinkedHashMap<>();
        Map<String, SubjectData> subjectMap = new LinkedHashMap<>();

        for (Kn04I005AnnualBillBean b : dao.getSignedLsnList(year)) {
            getSubjectData(stuMap, subjectMap, b).signed.add(b);
        }
        for (Kn04I005AnnualBillBean b : dao.getAdvcUnsignedLsnList(year)) {
            getSubjectData(stuMap, subjectMap, b).advc.add(b);
        }

        for (SubjectData sd : subjectMap.values()) {
            sd.subject.setRows(buildRows(sd));
        }
        return new ArrayList<>(stuMap.values());
    }

    // 按 学生 → 科目 分组（保持SQL的排序）
    private SubjectData getSubjectData(Map<String, Kn04I005AnnualBillStuBean> stuMap,
                                       Map<String, SubjectData> subjectMap,
                                       Kn04I005AnnualBillBean b) {
        Kn04I005AnnualBillStuBean stu = stuMap.computeIfAbsent(b.getStuId(), k -> {
            Kn04I005AnnualBillStuBean s = new Kn04I005AnnualBillStuBean();
            s.setStuId(b.getStuId());
            s.setStuName(b.getStuName());
            s.setSubjects(new ArrayList<>());
            return s;
        });
        return subjectMap.computeIfAbsent(b.getStuId() + "|" + b.getSubjectId(), k -> {
            SubjectData sd = new SubjectData();
            sd.subject = new Kn04I005AnnualBillSubjectBean();
            sd.subject.setSubjectId(b.getSubjectId());
            sd.subject.setSubjectName(b.getSubjectName());
            sd.subject.setPayStyle(b.getPayStyle());
            stu.getSubjects().add(sd.subject);
            return sd;
        });
    }

    // 按缴费方式生成行。第2个参数 true = 一定显示
    private List<Kn04I005AnnualBillRowBean> buildRows(SubjectData sd) {
        List<Kn04I005AnnualBillRowBean> rows = new ArrayList<>();
        if (sd.subject.getPayStyle() == 1) {
            // 按月支付：计划课、加时课、零碎课、预支付、坏账
            addRow(rows, true,  paidRow("计划课", sd.signed, PLAN, true));
            addRow(rows, false, paidRow("加时课", sd.signed, EXTRA, false));
            addRow(rows, false, paidRow("零碎课", sd.signed, PIECE, false));
            addRow(rows, false, advcMonthlyRow(sd));
            addRow(rows, false, badDebtRow(sd.signed, PLAN, EXTRA, PIECE));
        } else {
            // 课时结算：课结算、预支付、零碎课、坏账
            addRow(rows, true,  paidRow("课结算", sd.signed, SETTLE, false));
            addRow(rows, false, advcPerLsnRow(sd));
            addRow(rows, false, paidRow("零碎课", sd.signed, PIECE, false));
            addRow(rows, false, badDebtRow(sd.signed, SETTLE, PIECE));
        }
        return rows;
    }

    private void addRow(List<Kn04I005AnnualBillRowBean> rows, boolean always, Kn04I005AnnualBillRowBean row) {
        if (always || row.getCells().stream().anyMatch(c -> !c.isEmpty())) {
            rows.add(row);
        }
    }

    /**
     * 计划课、加时课、零碎课、课结算（坏账除外）
     * 月份格：未付在前、已付在后，如「6，2¥」；只有一种时只显示一种，如「4¥」「1.5」
     * 合计栏：totalMerged=true（计划课）→ 不区分是否已付直接相加；false → 未付、已付分别累计
     */
    private Kn04I005AnnualBillRowBean paidRow(String rowName, List<Kn04I005AnnualBillBean> signed,
                                              String rowType, boolean totalMerged) {
        BigDecimal[] unpaid = new BigDecimal[13];
        BigDecimal[] paid = new BigDecimal[13];
        for (Kn04I005AnnualBillBean b : signed) {
            if (b.getBadDebtFlg() == 1 || !rowType.equals(b.getRowType())) {
                continue;
            }
            BigDecimal[] target = (b.getOwnFlg() == 1) ? paid : unpaid;
            target[b.getLsnMon()] = add(target[b.getLsnMon()], b.getLsnCount());
        }

        List<String> cells = new ArrayList<>();
        BigDecimal unpaidTotal = null;
        BigDecimal paidTotal = null;
        for (int m = 1; m <= 12; m++) {
            cells.add(joinPaid(unpaid[m], paid[m]));
            unpaidTotal = add(unpaidTotal, unpaid[m]);
            paidTotal = add(paidTotal, paid[m]);
        }

        String total;
        if (totalMerged) {
            BigDecimal sum = add(unpaidTotal, paidTotal);
            total = (sum == null) ? "" : fmt(sum);
        } else {
            total = joinPaid(unpaidTotal, paidTotal);
        }
        return newRow(rowName, false, cells, total);
    }

    /**
     * 按月支付的预支付：该月有「已付未签到」的课，且该月没有已签到的计划课 → 「⭕️」
     * 已签到的计划课用 lsnCount > 0 判断，这样空月课费（课时数0）不算已签到，
     * 同月有空月课费时，计划课行「0¥」、预支付行「⭕️」各自显示。
     */
    private Kn04I005AnnualBillRowBean advcMonthlyRow(SubjectData sd) {
        boolean[] signedPlan = new boolean[13];
        for (Kn04I005AnnualBillBean b : sd.signed) {
            if (PLAN.equals(b.getRowType()) && b.getLsnCount().compareTo(BigDecimal.ZERO) > 0) {
                signedPlan[b.getLsnMon()] = true;
            }
        }
        List<String> cells = emptyCells();
        for (Kn04I005AnnualBillBean b : sd.advc) {
            if (!signedPlan[b.getLsnMon()]) {
                cells.set(b.getLsnMon() - 1, ADVC_MONTHLY);
            }
        }
        return newRow("预支付", true, cells, "");
    }

    // 课时结算的预支付：各月已付未签到的节数
    private Kn04I005AnnualBillRowBean advcPerLsnRow(SubjectData sd) {
        BigDecimal[] cnt = new BigDecimal[13];
        for (Kn04I005AnnualBillBean b : sd.advc) {
            cnt[b.getLsnMon()] = add(cnt[b.getLsnMon()], b.getLsnCount());
        }
        List<String> cells = new ArrayList<>();
        for (int m = 1; m <= 12; m++) {
            cells.add(cnt[m] == null ? "" : fmt(cnt[m]));
        }
        return newRow("预支付", true, cells, "");
    }

    /**
     * 坏账：按原来的课程类型并列，如「3（计划课），2（加时课）」
     * types 的顺序就是显示顺序。合计栏为全部类型的节数合计。
     */
    private Kn04I005AnnualBillRowBean badDebtRow(List<Kn04I005AnnualBillBean> signed, String... types) {
        List<String> typeList = Arrays.asList(types);
        BigDecimal[][] cnt = new BigDecimal[13][types.length];
        BigDecimal total = null;
        for (Kn04I005AnnualBillBean b : signed) {
            int t = typeList.indexOf(b.getRowType());
            if (b.getBadDebtFlg() != 1 || t < 0) {
                continue;
            }
            cnt[b.getLsnMon()][t] = add(cnt[b.getLsnMon()][t], b.getLsnCount());
            total = add(total, b.getLsnCount());
        }
        List<String> cells = new ArrayList<>();
        for (int m = 1; m <= 12; m++) {
            List<String> parts = new ArrayList<>();
            for (int t = 0; t < types.length; t++) {
                if (cnt[m][t] != null) {
                    parts.add(fmt(cnt[m][t]) + "（" + typeName(types[t]) + "）");
                }
            }
            cells.add(String.join(SEP, parts));
        }
        return newRow("坏账", false, cells, total == null ? "" : fmt(total));
    }

    private String typeName(String rowType) {
        switch (rowType) {
            case PLAN:   return "计";// 计划课
            case EXTRA:  return "加";// 加时课
            case PIECE:  return "碎";// 零碎课
            default:     return "时";// 课结算
        }
    }

    // 未付在前、已付（带¥）在后
    private String joinPaid(BigDecimal unpaid, BigDecimal paid) {
        if (unpaid != null && paid != null) {
            return fmt(unpaid) + SEP + fmt(paid) + YEN;
        } else if (paid != null) {
            return fmt(paid) + YEN;
        } else if (unpaid != null) {
            return fmt(unpaid);
        }
        return "";
    }

    // null 表示没有数据（和 0 区分开，空月课费要显示「0¥」）
    private BigDecimal add(BigDecimal a, BigDecimal b) {
        if (a == null) return b;
        if (b == null) return a;
        return a.add(b);
    }

    // 四舍五入保留两位，去掉末尾的0：4.00→4，1.50→1.5，0.3333→0.33
    private String fmt(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    private List<String> emptyCells() {
        List<String> cells = new ArrayList<>();
        for (int m = 1; m <= 12; m++) {
            cells.add("");
        }
        return cells;
    }

    private Kn04I005AnnualBillRowBean newRow(String rowName, boolean highlight, List<String> cells, String total) {
        Kn04I005AnnualBillRowBean row = new Kn04I005AnnualBillRowBean();
        row.setRowName(rowName);
        row.setHighlight(highlight);
        row.setCells(cells);
        row.setTotal(total);
        return row;
    }
}
