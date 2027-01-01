package com.liu.springboot04web.controller_mobile;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import com.liu.springboot04web.bean.Kn04I005AnnualBillStuBean;
import com.liu.springboot04web.service.Kn04I005AnnualBillService;

// [年度账单明细] 2026-11-28
@RestController
public class Kn04I005AnnualBillController4Mobile {

    @Autowired
    private Kn04I005AnnualBillService service;

    // 手机前端取得指定年度的年度账单明细
    @GetMapping("/mb_kn_annual_bill/{year}")
    public ResponseEntity<List<Kn04I005AnnualBillStuBean>> getAnnualBill(@PathVariable("year") String year) {
        return ResponseEntity.ok(service.getAnnualBill(year));
    }
}
