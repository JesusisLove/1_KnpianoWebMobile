package com.liu.springboot04web.bean;

import java.util.List;

// [年度账单明细] 2026-11-28 科目表
public class Kn04I005AnnualBillSubjectBean implements KnPianoBean {
    private String subjectId;               // 科目ID
    private String subjectName;             // 科目名称
    private int payStyle;                   // 缴费方式 0：课时结算 1：按月支付
    private List<Kn04I005AnnualBillRowBean> rows;// 表的各行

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

    public List<Kn04I005AnnualBillRowBean> getRows() {
        return rows;
    }

    public void setRows(List<Kn04I005AnnualBillRowBean> rows) {
        this.rows = rows;
    }
}
