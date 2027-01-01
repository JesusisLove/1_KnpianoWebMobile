package com.liu.springboot04web.bean;

import java.sql.Date;

public class Kn03D002SubEdaBanBean implements KnPianoBean {

    protected String subjectSubId;
    protected String subjectSubName;
    protected String subjectId;
    protected String subjectName;
    protected float subjectPrice;
    protected Integer delFlg;
    protected Date createDate;
    protected Date updateDate;
    protected Integer subjectYear;   // 价格适用年度
    
    public String getSubjectSubId() {
        return subjectSubId;
    }
    public void setSubjectSubId(String subjectSubId) {
        this.subjectSubId = subjectSubId;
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
    public String getSubjectSubName() {
        return subjectSubName;
    }
    public void setSubjectSubName(String subjectSubName) {
        this.subjectSubName = subjectSubName;
    }
    public float getSubjectPrice() {
        return subjectPrice;
    }
    public void setSubjectPrice(float subjectPrice) {
        this.subjectPrice = subjectPrice;
    }
    public Integer getDelFlg() {
        return delFlg;
    }
    public void setDelFlg(Integer delFlg) {
        this.delFlg = delFlg;
    }
    public Date getCreateDate() {
        return createDate;
    }
    public void setCreateDate(Date createDate) {
        this.createDate = createDate;
    }
    public Date getUpdateDate() {
        return updateDate;
    }
    public void setUpdateDate(Date updateDate) {
        this.updateDate = updateDate;
    }
    public Integer getSubjectYear() {
        return subjectYear;
    }
    public void setSubjectYear(Integer subjectYear) {
        this.subjectYear = subjectYear;
    }
}
