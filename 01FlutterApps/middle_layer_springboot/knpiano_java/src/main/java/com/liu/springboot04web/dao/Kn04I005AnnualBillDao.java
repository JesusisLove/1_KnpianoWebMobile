package com.liu.springboot04web.dao;

import java.util.List;

import org.apache.ibatis.annotations.Param;

import com.liu.springboot04web.bean.Kn04I005AnnualBillBean;
import com.liu.springboot04web.bean.Kn04I005AnnualBillDetailBean;

// [年度账单明细] 2026-11-28
public interface Kn04I005AnnualBillDao {
    // 已签到的课（含空月课费），按 学生×科目×月份×行类别×是否已付×是否坏账 汇总
    public List<Kn04I005AnnualBillBean> getSignedLsnList(@Param("year") String year);

    // 预支付：课费已付、还没签到的课，按 学生×科目×月份 汇总
    public List<Kn04I005AnnualBillBean> getAdvcUnsignedLsnList(@Param("year") String year);

    // 导出Excel：一个学生该年度的每节课一行（已签到的课、已付未签到的课、空月课费）
    public List<Kn04I005AnnualBillDetailBean> getLsnDetailList(@Param("year") String year, @Param("stuId") String stuId);

    // 导出Excel（给家长）：一个学生该年度没来上的课（排课日期在today之前、没有签到），每节课一行
    public List<Kn04I005AnnualBillDetailBean> getAbsentLsnList(@Param("year") String year, @Param("stuId") String stuId,
                                                               @Param("today") String today);
}
