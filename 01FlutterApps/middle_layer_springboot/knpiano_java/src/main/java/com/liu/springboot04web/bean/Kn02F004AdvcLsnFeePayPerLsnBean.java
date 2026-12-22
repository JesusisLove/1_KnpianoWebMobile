package com.liu.springboot04web.bean;

import java.math.BigDecimal;
import java.util.Date;

import com.fasterxml.jackson.annotation.JsonFormat;

public class Kn02F004AdvcLsnFeePayPerLsnBean extends Kn02F003AdvcLsnFeePayBean {
    // 按课时预支付时，用户指定的课时数（一次性预支付多少节课）
    // 2026-12-22 按课时预支付改善（勾选式）：以半节为单位（例：18.5 节），由 Integer 改为 BigDecimal
    private BigDecimal lessonCount;

    // Preview SP返回的处理模式标识（A=新建, B=复用lesson, C=复用lesson+fee）
    private String processingMode;
    // Preview SP返回的既存lesson_id（模式B/C时有值，模式A时为null）
    private String existingLessonId;
    // Preview SP返回的既存fee_id（模式C时有值，模式A/B时为null）
    private String existingFeeId;
    // Preview SP返回的显示顺序（1~N）
    private Integer sequenceNo;

    // 2026-12-17 按课时预支付改善（勾选式）：Preview SP 返回的节数（实际时长÷标准分钟，最大为1）、实际金额（单价×节数）、课程备注
    private Float lsnCount;
    private Float actualFee;
    private String memo;

    // 2026-12-20 按课时预支付改善（勾选式）：Preview SP 返回的调课日期（没调过课、新课时为null），只用于画面显示
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm")
    private Date lsnAdjustedDate;

    public BigDecimal getLessonCount() {
        return lessonCount;
    }
    public void setLessonCount(BigDecimal lessonCount) {
        this.lessonCount = lessonCount;
    }
    public String getProcessingMode() {
        return processingMode;
    }
    public void setProcessingMode(String processingMode) {
        this.processingMode = processingMode;
    }
    public String getExistingLessonId() {
        return existingLessonId;
    }
    public void setExistingLessonId(String existingLessonId) {
        this.existingLessonId = existingLessonId;
    }
    public String getExistingFeeId() {
        return existingFeeId;
    }
    public void setExistingFeeId(String existingFeeId) {
        this.existingFeeId = existingFeeId;
    }
    public Integer getSequenceNo() {
        return sequenceNo;
    }
    public void setSequenceNo(Integer sequenceNo) {
        this.sequenceNo = sequenceNo;
    }
    public Float getLsnCount() {
        return lsnCount;
    }
    public void setLsnCount(Float lsnCount) {
        this.lsnCount = lsnCount;
    }
    public Float getActualFee() {
        return actualFee;
    }
    public void setActualFee(Float actualFee) {
        this.actualFee = actualFee;
    }
    public String getMemo() {
        return memo;
    }
    public void setMemo(String memo) {
        this.memo = memo;
    }
    public Date getLsnAdjustedDate() {
        return lsnAdjustedDate;
    }
    public void setLsnAdjustedDate(Date lsnAdjustedDate) {
        this.lsnAdjustedDate = lsnAdjustedDate;
    }
}
