package com.liu.springboot04web.mapper;

import java.util.List;
import java.util.Map;

import org.apache.ibatis.annotations.Param;

import com.liu.springboot04web.bean.Kn03D002SubEdaBanBean;
public interface Kn03D002SubEdaBanMapper  {

    // 后台维护查询用
    public List<Kn03D002SubEdaBanBean> getInfoList();
    
    // 手机端查询用
    public List<Kn03D002SubEdaBanBean> getSubEdaList(@Param("subId")String subId);

    public Kn03D002SubEdaBanBean getInfoById(@Param("subId")String subId, 
                                                @Param("edabanId") String edabanId,
                                                @Param("year") int year);

    // 子科目画面一览：按年度
    public List<Kn03D002SubEdaBanBean> getInfoListByYear(@Param("year") int year);

    // 子科目画面年度下拉框：表里存在的全部年度 + 当前年度
    public List<Integer> getYearList();

    // 当前年度（与视图同一口径：MySQL 的 YEAR(CURDATE())）
    public int getCurrentYear();

    // KNDB3010 的执行时间描述（批处理作业配置表）
    public String getKndb3010CronDescription();

    // 子科目历史价格：指定科目的所有年度记录（查表，视图只有当前年度）
    public List<Kn03D002SubEdaBanBean> getPriceHistoryBySubject(@Param("subId") String subId);

    // 根据特定条模糊检索学生档案信息（按年度）
    public List<Kn03D002SubEdaBanBean> searchEdaSubject(@Param("params") Map<String, Object> queryparams,
                                                        @Param("year") int year);
                                                
    public void updateInfo(Kn03D002SubEdaBanBean bean);
    public void insertInfo(Kn03D002SubEdaBanBean bean);
    public void deleteInfo(@Param("subId")String subId, 
                           @Param("edabanId") String edabanId,
                           @Param("year") int year);

    // 执行数据库存储过程
    public void callProcedure(Map<String, Integer> map);
    // 获取下一个序列值
    public void getNextSequence(Map<String, Object> map);

}
