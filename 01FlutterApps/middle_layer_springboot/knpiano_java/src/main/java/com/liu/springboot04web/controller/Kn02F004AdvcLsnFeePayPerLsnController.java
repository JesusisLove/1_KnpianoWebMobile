package com.liu.springboot04web.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.liu.springboot04web.bean.Kn02F004AdvcLsnFeePayPerLsnBean;
import com.liu.springboot04web.bean.Kn03D003BnkBean;
import com.liu.springboot04web.dao.Kn02F004AdvcLsnFeePayPerLsnDao;
import com.liu.springboot04web.dao.Kn03D003StubnkDao;
import com.liu.springboot04web.mapper.Kn03D003BnkMapper;
import com.liu.springboot04web.othercommon.DateUtils;
import com.liu.springboot04web.service.ComboListInfoService;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Map;
import java.time.LocalDate;
import java.time.Year;
import java.time.format.DateTimeFormatter;
import java.text.SimpleDateFormat;

import com.fasterxml.jackson.databind.ObjectMapper;

@Controller
public class Kn02F004AdvcLsnFeePayPerLsnController {
    List<String> knYear = null;
    List<String> knMonth = null;
    // 把要付费的学生信息拿到前台画面，给学生下拉列表框做初期化
    List<Kn02F004AdvcLsnFeePayPerLsnBean> lsnStuList;

    @Autowired
    Kn02F004AdvcLsnFeePayPerLsnDao kn02F004Dao;
    @Autowired
    Kn03D003BnkMapper kn03D003BnkMapper;
    @Autowired
    Kn02F004AdvcLsnFeePayPerLsnDao kn02F004AdvcLsnFeePayPerLsnDao;
    @Autowired
    Kn03D003StubnkDao kn05S002StubnkDao;

    public Kn02F004AdvcLsnFeePayPerLsnController(ComboListInfoService combListInfo) {
        this.knYear = DateUtils.getYearList();
        this.knMonth = combListInfo.getMonths();
    }

    @GetMapping("/kn_advc_pay_per_lsn")
    public String list(Model model, @ModelAttribute("successMessage") String successMessage) {
        setModel(model);
        if (!successMessage.isEmpty()) {
            model.addAttribute("successMessage", successMessage);
        }
        return "kn_02f004_advc_pay_per_lsn/kn_02f001_advc_pay_per_lsn";
    }

    // AJAX: 根据学生ID取得该生按课时交费的科目列表（科目下拉选择器用）
    @GetMapping("/kn_advc_pay_per_lsn/subjects")
    @ResponseBody
    public List<Kn02F004AdvcLsnFeePayPerLsnBean> getSubjectsByStuId(@RequestParam("stuId") String stuId) {
        return kn02F004AdvcLsnFeePayPerLsnDao.getAdvcFeePayPerLsnSubjectsByStuId(stuId);
    }

    // 2026-12-17 按课时预支付改善（勾选式） 新增：点击Web页面上的「＋」按钮时，用 AJAX 取得排课推算结果（JSON）。
    // // 前端传入「已出行数 + 1」作为 lessonCount，取返回结果的最后一行，就是明细最后一行之后的下一节课。
    // 2026-12-18 按课时预支付改善（勾选式）「＋」的规则纠正：前端传入「明细里新课的行数 + 1」作为 newCount，返回结果的最后一行就是下一节未来的新课。
    // 原因：原来的方法会取到已签未付等既存的课，而「＋」只能追加未来的新课。
    // 2026-12-22 按课时预支付改善（勾选式）：lessonCount 以半节为单位，由 Integer 改为 BigDecimal
    @GetMapping("/kn_advc_pay_per_lsn/rows")
    @ResponseBody
    public List<Kn02F004AdvcLsnFeePayPerLsnBean> getScheduleRows(@RequestParam("stuId") String stuId,
            @RequestParam("yearMonth") String yearMonth,
            @RequestParam("lessonCount") BigDecimal lessonCount,
            @RequestParam("subjectId") String subjectId,
            @RequestParam("subjectSubId") String subjectSubId,
            @RequestParam("newCount") Integer newCount) {
        return kn02F004Dao.getAdvcFeePayPerLsnInfo(stuId, yearMonth, lessonCount, subjectId, subjectSubId, newCount);
    }

    // 点击Web页面上的【推算排课日期】按钮
    @GetMapping("/kn_advc_pay_per_lsn/search")
    public String search(@RequestParam Map<String, Object> queryParams,
            Model model) {
        String lsnMonth = (String) queryParams.get("selectedmonth");
        String stuId = (String) queryParams.get("stuId");
        String subjectId = (String) queryParams.get("subjectId");
        String subjectSubId = (String) queryParams.get("subjectSubId");
        String lessonCountStr = (String) queryParams.get("lessonCount");
        // int lessonCount = 4;
        // try { lessonCount = Integer.parseInt(lessonCountStr); } catch (Exception e) { /* default 4 */ }
        // 2026-12-22 按课时预支付改善（勾选式）：预支付课时以半节为单位。原来按整数解析，18.5 会解析失败，变成默认的 4 节
        BigDecimal lessonCount = new BigDecimal(4);
        try { lessonCount = new BigDecimal(lessonCountStr); } catch (Exception e) { /* default 4 */ }

        if (!validateHasError(model, queryParams, null)) {
            String yearMonth = queryParams.get("selectedyear") + "-" + lsnMonth;

            // 调用SP取得该生指定科目的N条排课日期推算结果（含处理模式A/B/C判定）
            if (subjectId != null && !subjectId.isEmpty() && subjectSubId != null && !subjectSubId.isEmpty()) {
                List<Kn02F004AdvcLsnFeePayPerLsnBean> scheduleList = kn02F004Dao.getAdvcFeePayPerLsnInfo(
                        stuId, yearMonth, lessonCount, subjectId, subjectSubId, null);

                if (scheduleList != null && !scheduleList.isEmpty()) {
                    model.addAttribute("infoList", scheduleList);
                } else {
                    // SP未返回结果（无固定排课信息）
                    model.addAttribute("infoList", new ArrayList<>());
                    model.addAttribute("noScheduleMessage",
                            "该生该科目无固定排课信息，暂不支持手动输入排课日期（功能开发中）。");
                }
            } else {
                model.addAttribute("infoList", new ArrayList<>());
            }

            // 提取预支付历史情况
            List<Kn02F004AdvcLsnFeePayPerLsnBean> advcPaidHistorylist = kn02F004Dao
                    .getAdvcFeePaidPerLsnInfoByCondition(stuId, yearMonth.substring(0, 4), null);
            model.addAttribute("historyList", advcPaidHistorylist);

            // 根据stuId从银行管理表，取得该学生使用的银行名称
            Map<String, String> stuBankMap = getStuBnkCodeValueMap(stuId);
            model.addAttribute("bankMap", stuBankMap);

            // 取得该生的科目列表（用于页面回显科目下拉选择器）
            List<Kn02F004AdvcLsnFeePayPerLsnBean> subjectList =
                    kn02F004AdvcLsnFeePayPerLsnDao.getAdvcFeePayPerLsnSubjectsByStuId(stuId);
            model.addAttribute("subjectList", subjectList);
        }

        // 回传参数设置
        // 2026-12-27 BUG-20261226-01：每次检索都新建一份，不能放在方法外面，否则两个人同时操作时，会显示成别人选的条件
        Map<String, Object> backForwordMap = new HashMap<>();
        backForwordMap.putAll(queryParams);
        model.addAttribute("advcPayMap", backForwordMap);

        setModel(model);
        return "kn_02f004_advc_pay_per_lsn/kn_02f001_advc_pay_per_lsn";
    }

    // 点击Web页面上的【课费预支付】按钮
    // 业务逻辑：前端发送 Preview 结果的完整列表，SP 直接按列表执行，不再重新计算。
    @PostMapping("/kn_advc_pay_per_lsn_execute")
    public String executeAdvanceLsnFeePayPerLesson(@RequestParam Map<String, Object> queryParams,
            @RequestBody List<Kn02F004AdvcLsnFeePayPerLsnBean> beans,
            RedirectAttributes redirectAttributes,
            Model model) {

        if (beans == null || beans.isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "没有要处理的数据。");
            return "redirect:/kn_advc_pay_per_lsn";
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
                /* 2026-12-16 BUG-20261116 Web端遗漏补修：把每节课自己的子科目、单价、课时分钟也传给存储过程（与手机端 Kn02F004AdvcLsnFeePayPerLsnController4Mobile 一致）。
                   原因：2026-12-01 修复时只改了手机端，Web 端漏改。不传的话存储过程会退回用画面上选的那一个，
                         跨了档案钢琴级别价格区间时，后面区间的课会按旧子科目、旧价格记账。 */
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
                redirectAttributes.addFlashAttribute("errorMessage", stuName + "的课费按课时预支付失败，付款没有保存，请重试。");
                return "redirect:/kn_advc_pay_per_lsn";
            }

            // redirectAttributes.addFlashAttribute("successMessage", stuName + "的课费按课时预支付成功。");
            /* 2026-12-16 BUG-20261116 Web端遗漏补修：N 节课跨了档案钢琴级别价格区间时，附上结果报告（含理由），与手机端一致 */
            redirectAttributes.addFlashAttribute("successMessage", stuName + "的课费按课时预支付成功。" + makePriceIntervalReport(beans));

        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "预支付处理失败：" + e.getMessage());
        }

        return "redirect:/kn_advc_pay_per_lsn";
    }

    /* 2026-12-16 BUG-20261116 Web端遗漏补修 新增（与手机端 Kn02F004AdvcLsnFeePayPerLsnController4Mobile.makePriceIntervalReport 相同）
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

    // 学生银行下拉列表框初期化
    private Map<String, String> getStuBnkCodeValueMap(String stuId) {
        Collection<Kn03D003BnkBean> collection = kn03D003BnkMapper.getInfoList();
        Map<String, String> map = new HashMap<>();
        for (Kn03D003BnkBean bean : collection) {
            map.put(bean.getBankId(), bean.getBankName());
        }
        return map;
    }

    // 画面基本数据初始化
    private void setModel(Model model) {
        lsnStuList = kn02F004AdvcLsnFeePayPerLsnDao.getAdvcFeePayPerLsnStuInfo();
        model.addAttribute("lsnfeestuList", lsnStuList);

        int currentYear = Year.now().getValue();
        model.addAttribute("currentyear", currentYear);
        model.addAttribute("knyearlist", knYear);

        String currentMonth = LocalDate.now().format(DateTimeFormatter.ofPattern("MM"));
        model.addAttribute("currentmonth", currentMonth);
        model.addAttribute("knmonthlist", knMonth);
    }

    private boolean validateHasError(Model model, Map<String, Object> queryParams, Kn02F004AdvcLsnFeePayPerLsnBean bean) {
        boolean hasError = false;
        List<String> msgList = new ArrayList<String>();
        hasError = inputDataHasError(queryParams, bean, msgList);
        if (hasError == true) {
            model.addAttribute("selectedinfo", bean);
            model.addAttribute("errorMessageList", msgList);
            model.addAttribute("selectedinfo", bean);
        }
        return hasError;
    }

    private boolean inputDataHasError(Map<String, Object> queryParams, Kn02F004AdvcLsnFeePayPerLsnBean bean,
            List<String> msgList) {
        if (queryParams != null) {
            String stuId = (String) queryParams.get("stuId");
            if (stuId.isEmpty()) {
                msgList.add("请选择学生姓名。");
            }
            String subjectId = (String) queryParams.get("subjectId");
            if (subjectId == null || subjectId.isEmpty()) {
                msgList.add("请选择科目。");
            }
        }
        if (bean != null) {
            if (bean.getBankId().isEmpty()) {
                msgList.add("请选择该生使用的银行。");
            }
            if (bean.getSchedualDate() == null) {
                msgList.add("请输入'yyyy-MM-dd hh:mm'格式的日期。");
            }
        }
        return (msgList.size() != 0);
    }
}
