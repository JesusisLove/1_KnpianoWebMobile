package com.liu.springboot04web.mapper;

import org.apache.ibatis.annotations.Param;

import com.liu.springboot04web.bean.Kn02F004AdvcLsnFeePayPerLsnBean;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface Kn02F004AdvcLsnFeePayPerLsnMapper {

    public List<Kn02F004AdvcLsnFeePayPerLsnBean> getAdvcFeePayPerLsnStuInfo();

    public List<Kn02F004AdvcLsnFeePayPerLsnBean> getAdvcFeePayPerLsnSubjectsByStuId(@Param("stuId") String stuId);

    // 2026-12-22 按课时预支付改善（勾选式）：lessonCount 以半节为单位，由 Integer 改为 BigDecimal
    public List<Kn02F004AdvcLsnFeePayPerLsnBean> getAdvcFeePayPerLsnInfo(@Param("stuId") String stuId,
                                                                          @Param("yearMonth") String yearMonth,
                                                                          @Param("lessonCount") BigDecimal lessonCount,
                                                                          @Param("subjectId") String subjectId,
                                                                          @Param("subjectSubId") String subjectSubId,
                                                                          @Param("newCount") Integer newCount);

    public List<Kn02F004AdvcLsnFeePayPerLsnBean> getAdvcFeePaidPerLsnInfoByCondition(@Param("stuId") String stuId,
                                                                                      @Param("year") String year,
                                                                                      @Param("yearMonth") String yearMonth);

    public Kn02F004AdvcLsnFeePayPerLsnBean getAdvcFeePaidPerLsnInfoByIds(@Param("lessonId") String lessonId,
                                                                          @Param("lsnFeeId") String lsnFeeId,
                                                                          @Param("lsnPayId") String lsnPayId);

    public void updateInfo(Kn02F004AdvcLsnFeePayPerLsnBean bean);

    void executeAdvcLsnFeePayPerLesson(
        @Param("stuId") String stuId,
        @Param("subjectId") String subjectId,
        @Param("subjectSubId") String subjectSubId,
        @Param("lessonType") Integer lessonType,
        @Param("minutesPerLsn") Integer minutesPerLsn,
        @Param("subjectPrice") float subjectPrice,
        @Param("bankId") String bankId,
        @Param("lsnSeqCode") String lsnSeqCode,
        @Param("feeSeqCode") String feeSeqCode,
        @Param("paySeqCode") String paySeqCode,
        @Param("payDate") LocalDate payDate,
        @Param("previewJson") String previewJson,
        @Param("paramMap") Map<String, Object> paramMap
    );
}
