package com.liu.springboot04web.controller_mobile;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.liu.springboot04web.bean.Kn02F004AdvcLsnFeePayPerLsnBean;
import com.liu.springboot04web.dao.Kn02F004AdvcLsnFeePayPerLsnDao;
import com.liu.springboot04web.dao.Kn03D003StubnkDao;
import com.liu.springboot04web.dao.Kn03D004StuDocDao;

import java.math.BigDecimal;
import java.util.List;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.text.SimpleDateFormat;

@RestController
@Service
public class Kn02F004AdvcLsnFeePayPerLsnController4Mobile {

    @Autowired
    Kn02F004AdvcLsnFeePayPerLsnDao kn02F004Dao;
    @Autowired
    Kn03D004StuDocDao kn03D004StuDocDao;
    @Autowired
    Kn03D003StubnkDao kn05S002StubnkDao;

    // 取得指定学生的按课时交费科目列表（科目下拉选择器用）
    @GetMapping("/mb_kn_advc_per_lsn_subjects/{stuId}")
    public ResponseEntity<List<Kn02F004AdvcLsnFeePayPerLsnBean>> getSubjectsByStuId(@PathVariable("stuId") String stuId) {
        List<Kn02F004AdvcLsnFeePayPerLsnBean> list = kn02F004Dao.getAdvcFeePayPerLsnSubjectsByStuId(stuId);
        return ResponseEntity.ok(list);
    }

    // 取得按课时交费的在课学生名单列表
    @GetMapping("/mb_kn_advc_per_lsn_cur_stu/{year}")
    public ResponseEntity<List<Kn02F004AdvcLsnFeePayPerLsnBean>> getInfoStuList(@PathVariable("year") String year) {
        List<Kn02F004AdvcLsnFeePayPerLsnBean> list = kn02F004Dao.getAdvcFeePayPerLsnStuInfo();
        return ResponseEntity.ok(list);
    }

    // 点击手机前端画面"推算排课日期"按钮（返回N条记录，含处理模式A/B/C判定）
    // 2026-12-18 按课时预支付改善（勾选式）：「＋」取下一节未来的新课时，传入 newCount = 明细里新课的行数 + 1，取返回结果的最后一行；推算排课日期时不传
    // 2026-12-22 按课时预支付改善（勾选式）：lessonCount 以半节为单位，由 Integer 改为 BigDecimal
    @GetMapping("/mb_kn_advc_pay_per_lsn/{stuId}/{yearMonth}")
    public ResponseEntity<List<Kn02F004AdvcLsnFeePayPerLsnBean>> getInfoStuLsnList(
            @PathVariable("stuId") String stuId,
            @PathVariable("yearMonth") String yearMonth,
            @RequestParam("lessonCount") BigDecimal lessonCount,
            @RequestParam("subjectId") String subjectId,
            @RequestParam("subjectSubId") String subjectSubId,
            @RequestParam(value = "newCount", required = false) Integer newCount) {
        List<Kn02F004AdvcLsnFeePayPerLsnBean> list = kn02F004Dao.getAdvcFeePayPerLsnInfo(
                stuId, yearMonth, lessonCount, subjectId, subjectSubId, newCount);
        return ResponseEntity.ok(list);
    }

    // 该生指定年度的按课时预支付历史记录
    @GetMapping("/mb_kn_advc_paid_per_lsn_history/{stuId}/{yearMonth}")
    public ResponseEntity<List<Kn02F004AdvcLsnFeePayPerLsnBean>> getAdvcLsnPaidHistory(
            @PathVariable("stuId") String stuId,
            @PathVariable("yearMonth") String yearMonth) {
        List<Kn02F004AdvcLsnFeePayPerLsnBean> advcPaidHistorylist
                    = kn02F004Dao.getAdvcFeePaidPerLsnInfoByCondition(stuId,
                                                                      yearMonth.substring(0,4),
                                                                      null);
        return ResponseEntity.ok(advcPaidHistorylist);
    }

    // 执行按课时预支付处理
    // 业务逻辑：前端发送 Preview 结果的完整列表，SP 直接按列表执行，不再重新计算。
    @PostMapping("/mb_kn_advc_pay_per_lsn_execute/{stuId}/{yearMonth}")
    public ResponseEntity<String> executeAdvcLsnFeePayPerLesson(
            @PathVariable("stuId") String stuId,
            @PathVariable("yearMonth") String yearMonth,
            @RequestBody List<Kn02F004AdvcLsnFeePayPerLsnBean> beans) {

        if (beans == null || beans.isEmpty()) {
            return ResponseEntity.ok("没有要处理的数据。");
        }

        String stuName = beans.get(0).getStuName();

        try {
            // 将 Preview 结果转换为 JSON 字符串
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            List<Map<String, Object>> previewList = new ArrayList<>();
            for (Kn02F004AdvcLsnFeePayPerLsnBean b : beans) {
                Map<String, Object> item = new HashMap<>();
                // Date 需要格式化为字符串，否则 ObjectMapper 会序列化为时间戳
                item.put("schedualDate", b.getSchedualDate() != null ? sdf.format(b.getSchedualDate()) : null);
                item.put("processingMode", b.getProcessingMode());
                item.put("existingLessonId", b.getExistingLessonId());
                item.put("existingFeeId", b.getExistingFeeId());
                /* 2026-11-16 BUG-20261116 按课时预支付每节课按自己的排课日期所在的档案钢琴级别价格区间取子科目和单价：把每节课自己的子科目、单价、课时分钟也传给存储过程。
                   原因：原来存储过程对 N 节课都用同一个子科目和单价（画面上选的那一个），
                         跨了档案钢琴级别价格区间时，后面区间的课会按旧价格记账。 */
                item.put("subjectSubId", b.getSubjectSubId());
                item.put("subjectPrice", b.getSubjectPrice());
                item.put("minutesPerLsn", b.getMinutesPerLsn());
                // 2026-12-17 按课时预支付改善（勾选式）：把每节课的实际金额传给存储过程（模式B、C按实际金额写支付记录，零碎课不再按整节收费）
                item.put("actualFee", b.getActualFee());
                previewList.add(item);
            }

            ObjectMapper objectMapper = new ObjectMapper();
            String previewJson = objectMapper.writeValueAsString(previewList);

            // 调用 SP 执行按课时预支付（直接按 Preview 结果执行）
            Kn02F004AdvcLsnFeePayPerLsnBean bean = beans.get(0);
            // 2026-12-28 BUG-20261228-01：检查执行结果（0=成功，0以外=失败）。原来不看结果，付款没有保存，画面也显示成功
            int result = kn02F004Dao.executeAdvcLsnFeePayPerLesson(bean, previewJson);
            if (result != 0) {
                // 手机端收到 200 以外的状态时，用错误提示框显示这句话
                return ResponseEntity.status(500).body(stuName + "的课费按课时预支付失败，付款没有保存，请重试。");
            }

            // String successMessage = stuName + "的课费按课时预支付成功。";
            /* 2026-11-16 BUG-20261116 按课时预支付每节课按自己的排课日期所在的档案钢琴级别价格区间取子科目和单价：N 节课跨了档案钢琴级别价格区间时，附上结果报告（含理由） */
            String successMessage = stuName + "的课费按课时预支付成功。" + makePriceIntervalReport(beans);
            return ResponseEntity.ok(successMessage);

        } catch (Exception e) {
            return ResponseEntity.ok("预支付处理失败：" + e.getMessage());
        }
    }

    /* 2026-11-16 BUG-20261116 按课时预支付每节课按自己的排课日期所在的档案钢琴级别价格区间取子科目和单价 新增
       N 节课按排课日期的先后，把子科目和单价相同的连续几节归成一组。
       只有一组（没有跨档案钢琴级别价格区间）时返回空字符串；
       有两组以上时，返回每组的日期、子科目、单价和理由。 */
    private String makePriceIntervalReport(List<Kn02F004AdvcLsnFeePayPerLsnBean> beans) {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
        List<String> groupLines = new ArrayList<>();
        String lastKey = null;
        StringBuilder dates = null;
        String groupInfo = null;
        for (Kn02F004AdvcLsnFeePayPerLsnBean b : beans) {
            String key = b.getSubjectSubId() + "|" + b.getSubjectPrice();
            String date = b.getSchedualDate() != null ? sdf.format(b.getSchedualDate()) : "";
            if (!key.equals(lastKey)) {
                if (dates != null) {
                    groupLines.add(dates + " 的课：" + groupInfo);
                }
                dates = new StringBuilder(date);
                groupInfo = b.getSubjectSubName() + "，单价 " + Math.round(b.getSubjectPrice()) + "。";
                lastKey = key;
            } else {
                dates.append("、").append(date);
            }
        }
        if (dates != null) {
            groupLines.add(dates + " 的课：" + groupInfo);
        }
        if (groupLines.size() <= 1) {
            return "";
        }
        return "\n" + String.join("\n", groupLines)
             + "\n理由：这几节课跨了档案钢琴级别价格区间，每节课按自己的排课日期所在的区间计算子科目和单价。";
    }
}
