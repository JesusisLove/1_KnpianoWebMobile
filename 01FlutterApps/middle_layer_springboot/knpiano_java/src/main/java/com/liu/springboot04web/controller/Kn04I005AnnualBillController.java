package com.liu.springboot04web.controller;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.liu.springboot04web.othercommon.DateUtils;
import com.liu.springboot04web.service.Kn04I005AnnualBillExcelService;
import com.liu.springboot04web.service.Kn04I005AnnualBillService;

// [年度账单明细] 2026-11-28
@Controller
public class Kn04I005AnnualBillController {
    final List<String> knYear;

    @Autowired
    private Kn04I005AnnualBillService service;
    @Autowired
    private Kn04I005AnnualBillExcelService excelService;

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

    // 导出Excel：type=parent 给家长，type=teacher 核对账目
    @GetMapping("/kn_annual_bill/export")
    public ResponseEntity<byte[]> export(@RequestParam("year") String year,
                                         @RequestParam("stuId") String stuId,
                                         @RequestParam("type") String type) throws IOException {
        Kn04I005AnnualBillExcelService.ExcelFile file = excelService.export(year, stuId, "teacher".equals(type));
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename(file.name, StandardCharsets.UTF_8).build());
        return ResponseEntity.ok().headers(headers).body(file.content);
    }

    private String show(String year, Model model) {
        model.addAttribute("infoList", service.getAnnualBill(year));
        model.addAttribute("selectedyear", year);
        model.addAttribute("knyearlist", knYear);
        return "kn_04i005_annual_bill/kn04i005_annual_bill_list";
    }
}
