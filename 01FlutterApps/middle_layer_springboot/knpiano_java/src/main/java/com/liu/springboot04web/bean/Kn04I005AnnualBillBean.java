package com.liu.springboot04web.bean;

import java.math.BigDecimal;

// [年度账单明细] 2026-11-28 SQL取得结果的一行
public class Kn04I005AnnualBillBean implements KnPianoBean {
    private String stuId;                   // 学生ID
    private String stuName;                 // 学生姓名（退学学生带「(已退学)」）
    private String subjectId;               // 科目ID
    private String subjectName;             // 科目名称
    private int payStyle;                   // 缴费方式 0：课时结算 1：按月支付
    private int lsnMon;                     // 课费月份 1~12
    private String rowType;                 // 行类别 PLAN/EXTRA/PIECE/SETTLE（预支付SQL不使用）
    private int ownFlg;                     // 0：未付 1：已付（预支付SQL不使用）
    private int badDebtFlg;                 // 1：坏账（预支付SQL不使用）
    private BigDecimal lsnCount;            // 课时数合计

    public String getStuId() {
        return stuId;
    }

    public void setStuId(String stuId) {
        this.stuId = stuId;
    }

    public String getStuName() {
        return stuName;
    }

    public void setStuName(String stuName) {
        this.stuName = stuName;
    }

    public String getSubjectId() {
        return subjectId;
    }

    public void setSubjectId(String subjectId) {
        this.subjectId = subjectId;
    }

    public String getSubjectName() {
        return subjectName;
    }

    public void setSubjectName(String subjectName) {
        this.subjectName = subjectName;
    }

    public int getPayStyle() {
        return payStyle;
    }

    public void setPayStyle(int payStyle) {
        this.payStyle = payStyle;
    }

    public int getLsnMon() {
        return lsnMon;
    }

    public void setLsnMon(int lsnMon) {
        this.lsnMon = lsnMon;
    }

    public String getRowType() {
        return rowType;
    }

    public void setRowType(String rowType) {
        this.rowType = rowType;
    }

    public int getOwnFlg() {
        return ownFlg;
    }

    public void setOwnFlg(int ownFlg) {
        this.ownFlg = ownFlg;
    }

    public int getBadDebtFlg() {
        return badDebtFlg;
    }

    public void setBadDebtFlg(int badDebtFlg) {
        this.badDebtFlg = badDebtFlg;
    }

    public BigDecimal getLsnCount() {
        return lsnCount;
    }

    public void setLsnCount(BigDecimal lsnCount) {
        this.lsnCount = lsnCount;
    }
}
