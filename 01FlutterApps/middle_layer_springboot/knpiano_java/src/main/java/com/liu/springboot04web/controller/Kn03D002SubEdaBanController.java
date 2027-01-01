package com.liu.springboot04web.controller;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.liu.springboot04web.bean.Kn03D002SubBean;
import com.liu.springboot04web.bean.Kn03D002SubEdaBanBean;
import com.liu.springboot04web.dao.Kn03D002SubDao;
import com.liu.springboot04web.dao.Kn03D002SubEdaBanDao;
import com.liu.springboot04web.exception.PastYearNotEditableException;
import com.liu.springboot04web.othercommon.CommonProcess;

@Controller
public class Kn03D002SubEdaBanController {

    @Autowired
    Kn03D002SubEdaBanDao kn05S003SubjectEdabnDao;
    @Autowired
    Kn03D002SubDao kn01B002SubDao;

    // 【子科目管理設定】ボタンをクリックして，全ての情報を表示すること
    @GetMapping("/kn_05s003_subject_edabn_all")
    public String list(Model model) {
        int currentYear = kn05S003SubjectEdabnDao.getCurrentYear();
        Collection<Kn03D002SubEdaBanBean> collection = kn05S003SubjectEdabnDao.getInfoListByYear(currentYear);
        model.addAttribute("infoList", collection);
        setYearAttributes(model, currentYear, currentYear);
        return "kn_05s003_subject_edabn/kn05s003subjectedabn_list";
    }

    // 【明细検索一覧】検索ボタンを押下
    @GetMapping("/kn_05s003_subject_edabn/search")
    public String search(@RequestParam Map<String, Object> queryParams, Model model) {
        // 回传参数设置（画面检索部的查询参数）
        Map<String, Object> backForwordMap = new HashMap<>();
        backForwordMap.putAll(queryParams);
        model.addAttribute("edaSubMap", backForwordMap);

        // 年度：从检索条件里取出并移除（年度不参与模糊检索），没有时用当前年度
        int currentYear = kn05S003SubjectEdabnDao.getCurrentYear();
        Map<String, Object> params = new HashMap<>(queryParams);
        Object yearParam = params.remove("subjectYear");
        int selectedYear = (yearParam == null || yearParam.toString().isEmpty())
                ? currentYear
                : Integer.parseInt(yearParam.toString());

        Map<String, Object> conditions = CommonProcess.convertToSnakeCase(params);

        // 将queryParams传递给Service层或Mapper接口
        Collection<Kn03D002SubEdaBanBean> searchResults = kn05S003SubjectEdabnDao.searchEdaSubject(conditions, selectedYear);
        model.addAttribute("infoList", searchResults);
        setYearAttributes(model, selectedYear, currentYear);
        return "kn_05s003_subject_edabn/kn05s003subjectedabn_list";// 返回只包含搜索结果表格部分的Thymeleaf模板
    }

    // 【子科目管理設定】新規ボタンを押下して、【子科目管理設定】新規画面へ遷移すること
    // 新增到一览画面选中的年度（没传时为当前年度）
    @GetMapping("/kn_05s003_subject_edabn")
    public String toInfoAdd(Model model,
            @RequestParam(value = "subjectYear", required = false) Integer subjectYear) {
        model.addAttribute("subMap", getSubCodeValueMap());
        model.addAttribute("editYear", subjectYear != null ? subjectYear : kn05S003SubjectEdabnDao.getCurrentYear());
        return "kn_05s003_subject_edabn/kn05s003subjectedabn_add_update";
    }

    // 【子科目管理設定】新規画面にて、【保存】ボタンを押下して、新規情報を保存すること
    @PostMapping("/kn_05s003_subject_edabn")
    public String excuteInfoAdd(Model model, Kn03D002SubEdaBanBean kn05S003SubjectEdabnBean,
            @RequestParam(value = "returnTo", required = false) String returnTo) {
        // 画面数据有效性校验
        if (validate(model, kn05S003SubjectEdabnBean) || saveHasError(model, kn05S003SubjectEdabnBean)) {
            return "kn_05s003_subject_edabn/kn05s003subjectedabn_add_update";
        }
        return redirectAfterSave(returnTo, kn05S003SubjectEdabnBean);
    }

    // 【子科目管理設定】編集ボタンを押下して、【子科目管理設定】編集画面へ遷移すること（按年度打开）
    @GetMapping("/kn_05s003_subject_edabn/{subId}/{edabanId}/{year}")
    public String toInfoEdit(@PathVariable("subId") String subId,
            @PathVariable("edabanId") String edabanId, @PathVariable("year") int year, Model model) {
        Kn03D002SubEdaBanBean kn05S003SubjectEdabnBean = kn05S003SubjectEdabnDao.getInfoById(subId, edabanId, year);
        model.addAttribute("selectedinfo", kn05S003SubjectEdabnBean);
        model.addAttribute("editYear", year);
        return "kn_05s003_subject_edabn/kn05s003subjectedabn_add_update";
    }

    // 【子科目管理設定】編集画面にて、【保存】ボタンを押下して、変更した情報を保存すること
    @PutMapping("/kn_05s003_subject_edabn")
    public String excuteInfoEdit(Model model, @ModelAttribute Kn03D002SubEdaBanBean kn05S003SubjectEdabnBean,
            @RequestParam(value = "returnTo", required = false) String returnTo) {
        // 画面数据有效性校验
        if (validate(model, kn05S003SubjectEdabnBean) || saveHasError(model, kn05S003SubjectEdabnBean)) {
            return "kn_05s003_subject_edabn/kn05s003subjectedabn_add_update";
        }
        return redirectAfterSave(returnTo, kn05S003SubjectEdabnBean);
    }

    // 保存；过去年度被拒绝时，留在编辑画面显示错误信息
    private boolean saveHasError(Model model, Kn03D002SubEdaBanBean bean) {
        try {
            kn05S003SubjectEdabnDao.save(bean);
            return false;
        } catch (PastYearNotEditableException e) {
            List<String> msgList = new ArrayList<String>();
            msgList.add(e.getMessage());
            model.addAttribute("errorMessageList", msgList);
            model.addAttribute("subMap", getSubCodeValueMap());
            model.addAttribute("selectedinfo", bean);
            model.addAttribute("editYear", bean.getSubjectYear());
            return true;
        }
    }

    // 保存后的去向：从子科目历史价格画面来的回到该科目的历史价格画面（keep=1：恢复勾选），否则回子科目一览
    private String redirectAfterSave(String returnTo, Kn03D002SubEdaBanBean bean) {
        if ("price_history".equals(returnTo)) {
            return "redirect:/kn_sub_001/price_history/" + bean.getSubjectId() + "?keep=1";
        }
        return redirectToYear(bean.getSubjectYear());
    }

    // 回到一览画面，停在操作的那一年
    private String redirectToYear(Integer year) {
        return "redirect:/kn_05s003_subject_edabn/search?subjectYear=" + year;
    }

    // 【子科目管理設定】削除ボタンを押下して、当該情報を削除すること
    // 只删选中的那一年（过去年度由 Dao 拒绝）
    @DeleteMapping("/kn_05s003_subject_edabn/{subId}/{edabanId}/{year}")
    public String excuteInfoDelete(@PathVariable("subId") String subId,
            @PathVariable("edabanId") String edabanId, @PathVariable("year") int year) {
        kn05S003SubjectEdabnDao.delete(subId, edabanId, year);
        return redirectToYear(year);
    }

    // 【科目基本信息】📈价格历史ボタンを押下して、子科目历史价格画面へ遷移すること
    @GetMapping("/kn_sub_001/price_history/{subjectId}")
    public String toPriceHistory(@PathVariable("subjectId") String subjectId, Model model) {
        Kn03D002SubBean subject = kn01B002SubDao.getInfoById(subjectId);
        model.addAttribute("subjectName", subject != null ? subject.getSubjectName() : subjectId);
        model.addAttribute("historyList", kn05S003SubjectEdabnDao.getPriceHistoryBySubject(subjectId));
        model.addAttribute("currentYear", kn05S003SubjectEdabnDao.getCurrentYear());
        return "kn_sub_001/knsub001_price_history";
    }

    // 年度下拉框、选中年度、当前年度（过去年度只读）
    private void setYearAttributes(Model model, int selectedYear, int currentYear) {
        model.addAttribute("yearList", kn05S003SubjectEdabnDao.getYearList());
        model.addAttribute("selectedYear", selectedYear);
        model.addAttribute("currentYear", currentYear);
    }

    // 科目下拉列表框初期化
    private Map<String, Object> getSubCodeValueMap() {
        Collection<Kn03D002SubBean> collection = kn01B002SubDao.getInfoList();

        Map<String, Object> map = new HashMap<>();
        for (Kn03D002SubBean bean : collection) {
            map.put(bean.getSubjectId(), bean);
        }
        return map;
    }

    private boolean validate(Model model, Kn03D002SubEdaBanBean kn05S003SubjectEdabnBean) {
        boolean bln = false;
        List<String> msgList = new ArrayList<String>();
        bln = inputDataHasError(kn05S003SubjectEdabnBean, msgList);
        if (bln == true) {
            model.addAttribute("errorMessageList", msgList);
            model.addAttribute("subMap", getSubCodeValueMap());
            model.addAttribute("selectedinfo", kn05S003SubjectEdabnBean);
            model.addAttribute("editYear", kn05S003SubjectEdabnBean.getSubjectYear());
        }
        return bln;
    }

    private boolean inputDataHasError(Kn03D002SubEdaBanBean kn05S003SubjectEdabnBean, List<String> msgList) {
        if (kn05S003SubjectEdabnBean.getSubjectId().isEmpty()) {
            msgList.add("请选择科目名称");
        }
        if (kn05S003SubjectEdabnBean.getSubjectSubName().isEmpty()) {
            msgList.add("请输入子科目名称");
        }
        if (kn05S003SubjectEdabnBean.getSubjectPrice() <= 0) {
            msgList.add("请输入该科目的价格");
        }
        return (msgList.size() != 0);
    }
}