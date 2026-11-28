package com.liu.springboot04web.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.liu.springboot04web.othercommon.DateUtils;
import com.liu.springboot04web.service.Kn04I005AnnualBillService;

// [年度账单明细] 2026-11-28
@Controller
public class Kn04I005AnnualBillController {
    final List<String> knYear;

    @Autowired
    private Kn04I005AnnualBillService service;

    public Kn04I005AnnualBillController() {
        // 初期化年度下拉列表框
        this.knYear = DateUtils.getYearList();
    }

    // 初期表示：当前年度
    @GetMapping("/kn_annual_bill")
    public String list(Model model) {
        return show(String.valueOf(LocalDate.now().getYear()), model);
    }

    // 检索：点击检索按钮
    @GetMapping("/kn_annual_bill/search")
    public String search(@RequestParam("year") String year, Model model) {
        return show(year, model);
    }

    private String show(String year, Model model) {
        model.addAttribute("infoList", service.getAnnualBill(year));
        model.addAttribute("selectedyear", year);
        model.addAttribute("knyearlist", knYear);
        return "kn_04i005_annual_bill/kn04i005_annual_bill_list";
    }
}
