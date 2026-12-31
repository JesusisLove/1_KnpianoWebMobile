package com.liu.springboot04web.dao;

import com.liu.springboot04web.bean.Kn03D002SubEdaBanBean;
import com.liu.springboot04web.constant.KNConstant;
import com.liu.springboot04web.exception.PastYearNotEditableException;
import com.liu.springboot04web.mapper.Kn03D002SubEdaBanMapper;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
public class Kn03D002SubEdaBanDao implements InterfaceKnPianoDao {

    @Autowired
    private Kn03D002SubEdaBanMapper kn05S003SubjectEdabnMapper;

    public List<Kn03D002SubEdaBanBean> getInfoList() {
        List<Kn03D002SubEdaBanBean> list = kn05S003SubjectEdabnMapper.getInfoList();
        return list;
    }

    // 手机端查询用
    public List<Kn03D002SubEdaBanBean> getSubEdaList(String subId) {
        List<Kn03D002SubEdaBanBean> list = kn05S003SubjectEdabnMapper.getSubEdaList(subId);
        return list;
    }

    // 子科目画面一览：按年度
    public List<Kn03D002SubEdaBanBean> getInfoListByYear(int year) {
        return kn05S003SubjectEdabnMapper.getInfoListByYear(year);
    }

    // 新建学生档案时的检查：科目升级变动日期的年度有没有标准价格表
    // 有时返回 null；没有时返回提示信息（Web 画面、手机端共用）
    public String getNoPriceMessage(int year) {
        if (!getInfoListByYear(year).isEmpty()) {
            return null;
        }
        String message = "还没有 " + year + " 年的标准价格，现在不能登记 " + year + " 年的档案。";
        // 过去的年度不会再生成价格，不提示执行 KNDB3010
        if (year < getCurrentYear()) {
            return message;
        }
        // 执行时间从批处理作业配置表里取，那边改了时间，这里不用改
        return message + "请选择下面一种方法：\n"
                + "1. 等批处理作业 KNDB3010 自动执行（" + kn05S003SubjectEdabnMapper.getKndb3010CronDescription() + "）。\n"
                + "2. 现在就到批处理画面，找到 KNDB3010，点【手动执行】，输入 " + year + "。";
    }

    public String getNoPriceMessage(Date adjustedDate) {
        return getNoPriceMessage(Integer.parseInt(new SimpleDateFormat("yyyy").format(adjustedDate)));
    }

    // 子科目画面年度下拉框
    public List<Integer> getYearList() {
        return kn05S003SubjectEdabnMapper.getYearList();
    }

    // 当前年度（MySQL 的 YEAR(CURDATE())）
    public int getCurrentYear() {
        return kn05S003SubjectEdabnMapper.getCurrentYear();
    }

    // 子科目历史价格（Web 画面、Mobile API 共用）
    public List<Kn03D002SubEdaBanBean> getPriceHistoryBySubject(String subId) {
        return kn05S003SubjectEdabnMapper.getPriceHistoryBySubject(subId);
    }

    // 获取所有符合查询条件的学生档案信息（按年度）
    public List<Kn03D002SubEdaBanBean> searchEdaSubject(Map<String, Object> params, int year) {
        return kn05S003SubjectEdabnMapper.searchEdaSubject(params, year);
    }

    public Kn03D002SubEdaBanBean getInfoById(String id) {
        return null;
    }

    public Kn03D002SubEdaBanBean getInfoById(String subId, String edabanId, int year) {
        Kn03D002SubEdaBanBean kn05S003SubjectEdabnBean = kn05S003SubjectEdabnMapper.getInfoById(subId, edabanId, year);
        return kn05S003SubjectEdabnBean;
    }

    // 新增、修改、删除的年度：没传时按当前年度；小于当前年度（过去年度）一律不允许
    private int resolveEditableYear(Integer year) {
        int currentYear = getCurrentYear();
        if (year == null) {
            return currentYear;
        }
        if (year < currentYear) {
            throw new PastYearNotEditableException(year);
        }
        return year;
    }

    public void save(Kn03D002SubEdaBanBean kn05S003SubjectEdabnBean) {
        kn05S003SubjectEdabnBean.setSubjectYear(resolveEditableYear(kn05S003SubjectEdabnBean.getSubjectYear()));
        if (kn05S003SubjectEdabnBean.getSubjectSubId() == null
                || kn05S003SubjectEdabnBean.getSubjectSubId().isEmpty()) {

            Map<String, Object> map = new HashMap<String, Object>();
            map.put("parm_in", KNConstant.CONSTANT_KN_SUB_EDA_SEQ);
            // 授業自動採番
            kn05S003SubjectEdabnMapper.getNextSequence(map);
            kn05S003SubjectEdabnBean
                    .setSubjectSubId(KNConstant.CONSTANT_KN_SUB_EDA_SEQ + (Integer) map.get("parm_out"));

            insert(kn05S003SubjectEdabnBean);
        } else {
            update(kn05S003SubjectEdabnBean);
        }
    }

    // 新規
    private void insert(Kn03D002SubEdaBanBean kn05S003SubjectEdabnBean) {
        kn05S003SubjectEdabnMapper.insertInfo(kn05S003SubjectEdabnBean);

    }

    // 変更
    private void update(Kn03D002SubEdaBanBean kn05S003SubjectEdabnBean) {
        kn05S003SubjectEdabnMapper.updateInfo(kn05S003SubjectEdabnBean);
    }

    // 削除
    public void delete(String subId, String edabanId, Integer year) {
        kn05S003SubjectEdabnMapper.deleteInfo(subId, edabanId, resolveEditableYear(year));
    }
}