package com.liu.springboot04web.bean;

import java.util.List;

// [年度账单明细] 2026-11-28 表的一行
public class Kn04I005AnnualBillRowBean implements KnPianoBean {
    private String rowName;                 // 行名（计划课、加时课、零碎课、课结算、预支付、坏账）
    private boolean highlight;              // true：红色加粗显示（预支付行）
    private List<String> cells;             // 1~12月的显示字符串（下标0=1月）
    private String total;                   // 合计栏的显示字符串

    public String getRowName() {
        return rowName;
    }

    public void setRowName(String rowName) {
        this.rowName = rowName;
    }

    public boolean getHighlight() {
        return highlight;
    }

    public void setHighlight(boolean highlight) {
        this.highlight = highlight;
    }

    public List<String> getCells() {
        return cells;
    }

    public void setCells(List<String> cells) {
        this.cells = cells;
    }

    public String getTotal() {
        return total;
    }

    public void setTotal(String total) {
        this.total = total;
    }
}
