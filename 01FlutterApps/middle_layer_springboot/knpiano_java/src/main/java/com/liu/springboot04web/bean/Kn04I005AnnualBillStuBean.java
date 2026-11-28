package com.liu.springboot04web.bean;

import java.util.List;

// [年度账单明细] 2026-11-28 学生卡片
public class Kn04I005AnnualBillStuBean implements KnPianoBean {
    private String stuId;                   // 学生ID
    private String stuName;                 // 学生姓名
    private List<Kn04I005AnnualBillSubjectBean> subjects;// 科目表一览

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

    public List<Kn04I005AnnualBillSubjectBean> getSubjects() {
        return subjects;
    }

    public void setSubjects(List<Kn04I005AnnualBillSubjectBean> subjects) {
        this.subjects = subjects;
    }
}
