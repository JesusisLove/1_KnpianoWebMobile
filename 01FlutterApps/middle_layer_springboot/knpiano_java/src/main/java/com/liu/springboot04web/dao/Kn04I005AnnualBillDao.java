package com.liu.springboot04web.dao;

import java.util.List;

import org.apache.ibatis.annotations.Param;

import com.liu.springboot04web.bean.Kn04I005AnnualBillBean;

// [年度账单明细] 2026-11-28
public interface Kn04I005AnnualBillDao {
    // 已签到的课（含空月课费），按 学生×科目×月份×行类别×是否已付×是否坏账 汇总
    public List<Kn04I005AnnualBillBean> getSignedLsnList(@Param("year") String year);

    // 预支付：课费已付、还没签到的课，按 学生×科目×月份 汇总
    public List<Kn04I005AnnualBillBean> getAdvcUnsignedLsnList(@Param("year") String year);
}
