package com.liu.springboot04web.bean;

import java.math.BigDecimal;

// [年度账单明细] 2026-12-28 导出Excel用，每节课一行
public class Kn04I005AnnualBillDetailBean implements KnPianoBean {
    private String stuName;                 // 学生姓名（退学学生带「(已退学)」）
    private String subjectId;               // 科目ID
    private String subjectName;             // 科目名称
    private int payStyle;                   // 缴费方式 0：课时结算 1：按月支付
    private int lsnMon;                     // 课费月份 1~12
    private String lsnFeeId;                // 课费ID（月计划课一个月共用一个）
    private int lessonType;                 // 0：课结算 1：月计划 2：月加课
    private BigDecimal lsnCount;            // 课时数（空月课费为0）
    private BigDecimal subjectPrice;        // 单价
    private BigDecimal lsnFee;              // 该节课的课费
    private int ownFlg;                     // 0：未付 1：已付
    private int badDebtFlg;                 // 1：坏账
    private int extraToScheFlg;             // 1：加课换正课
    private int emptyMonthFlg;              // 1：空月课费（没有对应的课）
    private String scanqrDate;              // 签到日期 yyyy-MM-dd HH:mm（下同）
    private String schedualDate;            // 计划日期
    private String lsnAdjustedDate;         // 调课日期
    private String originalSchedualDate;    // 加课换正课之前的计划日期
    private BigDecimal lsnPay;              // 支付金额
    private String payDate;                 // 支付日期 yyyy/MM/dd
    private String bankName;                // 入账银行
    private String badDebtMemo;             // 坏账理由
    private int absentFlg;                  // 1：没来上的课（只有给家长的版本使用）
    private String lsnMemo;                 // 老师在课程表里写的备注（只有没来上的课才取）
    private String piecesScanqrDates;       // 零碎课拼整课：原来各节零碎课的签到日期 yyyy-MM-dd，用「,」连接；不是拼成的课为空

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

    public String getLsnFeeId() {
        return lsnFeeId;
    }

    public void setLsnFeeId(String lsnFeeId) {
        this.lsnFeeId = lsnFeeId;
    }

    public int getLessonType() {
        return lessonType;
    }

    public void setLessonType(int lessonType) {
        this.lessonType = lessonType;
    }

    public BigDecimal getLsnCount() {
        return lsnCount;
    }

    public void setLsnCount(BigDecimal lsnCount) {
        this.lsnCount = lsnCount;
    }

    public BigDecimal getSubjectPrice() {
        return subjectPrice;
    }

    public void setSubjectPrice(BigDecimal subjectPrice) {
        this.subjectPrice = subjectPrice;
    }

    public BigDecimal getLsnFee() {
        return lsnFee;
    }

    public void setLsnFee(BigDecimal lsnFee) {
        this.lsnFee = lsnFee;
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

    public int getExtraToScheFlg() {
        return extraToScheFlg;
    }

    public void setExtraToScheFlg(int extraToScheFlg) {
        this.extraToScheFlg = extraToScheFlg;
    }

    public int getEmptyMonthFlg() {
        return emptyMonthFlg;
    }

    public void setEmptyMonthFlg(int emptyMonthFlg) {
        this.emptyMonthFlg = emptyMonthFlg;
    }

    public String getScanqrDate() {
        return scanqrDate;
    }

    public void setScanqrDate(String scanqrDate) {
        this.scanqrDate = scanqrDate;
    }

    public String getSchedualDate() {
        return schedualDate;
    }

    public void setSchedualDate(String schedualDate) {
        this.schedualDate = schedualDate;
    }

    public String getLsnAdjustedDate() {
        return lsnAdjustedDate;
    }

    public void setLsnAdjustedDate(String lsnAdjustedDate) {
        this.lsnAdjustedDate = lsnAdjustedDate;
    }

    public String getOriginalSchedualDate() {
        return originalSchedualDate;
    }

    public void setOriginalSchedualDate(String originalSchedualDate) {
        this.originalSchedualDate = originalSchedualDate;
    }

    public BigDecimal getLsnPay() {
        return lsnPay;
    }

    public void setLsnPay(BigDecimal lsnPay) {
        this.lsnPay = lsnPay;
    }

    public String getPayDate() {
        return payDate;
    }

    public void setPayDate(String payDate) {
        this.payDate = payDate;
    }

    public String getBankName() {
        return bankName;
    }

    public void setBankName(String bankName) {
        this.bankName = bankName;
    }

    public String getBadDebtMemo() {
        return badDebtMemo;
    }

    public void setBadDebtMemo(String badDebtMemo) {
        this.badDebtMemo = badDebtMemo;
    }

    public int getAbsentFlg() {
        return absentFlg;
    }

    public void setAbsentFlg(int absentFlg) {
        this.absentFlg = absentFlg;
    }

    public String getLsnMemo() {
        return lsnMemo;
    }

    public void setLsnMemo(String lsnMemo) {
        this.lsnMemo = lsnMemo;
    }

    public String getPiecesScanqrDates() {
        return piecesScanqrDates;
    }

    public void setPiecesScanqrDates(String piecesScanqrDates) {
        this.piecesScanqrDates = piecesScanqrDates;
    }
}
