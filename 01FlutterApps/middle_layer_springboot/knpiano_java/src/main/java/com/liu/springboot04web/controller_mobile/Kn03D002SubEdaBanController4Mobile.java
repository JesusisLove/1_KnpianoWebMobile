package com.liu.springboot04web.controller_mobile;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collection;

import com.liu.springboot04web.bean.Kn03D002SubEdaBanBean;
import com.liu.springboot04web.dao.Kn03D002SubEdaBanDao;
import com.liu.springboot04web.exception.PastYearNotEditableException;

@RestController
public class Kn03D002SubEdaBanController4Mobile {

    @Autowired
    Kn03D002SubEdaBanDao kn05S003SubjectEdabnDao;

    @GetMapping("/mb_kn_05s003_subject_edabn_by_subid/{subId}")
    public ResponseEntity<Collection<Kn03D002SubEdaBanBean>> getSubdentList(@PathVariable("subId") String subId) {
        // 获取目前所有科目信息显示在画面一览上
        Collection<Kn03D002SubEdaBanBean> collection = kn05S003SubjectEdabnDao.getSubEdaList(subId);
        return ResponseEntity.ok(collection);
    }

    // 新建学生档案用（手机端、Web 画面共用）：指定年度的所有科目的子科目和标准价格
    // 该年度还没有标准价格表时返回 400 和提示信息
    @GetMapping("/mb_kn_05s003_subject_edabn_by_year/{year}")
    public ResponseEntity<?> getSubEdaListByYear(@PathVariable("year") int year) {
        String noPriceMessage = kn05S003SubjectEdabnDao.getNoPriceMessage(year);
        if (noPriceMessage != null) {
            return ResponseEntity.badRequest().body(noPriceMessage);
        }
        return ResponseEntity.ok(kn05S003SubjectEdabnDao.getInfoListByYear(year));
    }

    // 子科目历史价格：指定科目的所有年度记录
    @GetMapping("/mb_kn_05s003_subject_edabn_history/{subId}")
    public ResponseEntity<Collection<Kn03D002SubEdaBanBean>> getPriceHistory(@PathVariable("subId") String subId) {
        return ResponseEntity.ok(kn05S003SubjectEdabnDao.getPriceHistoryBySubject(subId));
    }

    // 【新規/编辑】画面にて、【保存】ボタンを押下
    // subjectYear：保存到哪一年（没传时为当前年度）；过去年度返回 400 和错误信息
    @PostMapping("/mb_kn_05s003_subject_edabn")
    public ResponseEntity<String> excuteInfoAdd(@RequestBody Kn03D002SubEdaBanBean knSub001Bean) {
        try {
            kn05S003SubjectEdabnDao.save(knSub001Bean);
            return ResponseEntity.ok("success");
        } catch (PastYearNotEditableException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    // 【学科一覧】削除ボタンを押下
    // subjectYear：删除哪一年（没传时为当前年度）；过去年度返回 400 和错误信息
    @DeleteMapping("/mb_kn_05s003_subject_edabn/{subId}/{edabanId}")
    public ResponseEntity<String> executeInfoDelete(@PathVariable("subId") String subId,
                                                    @PathVariable("edabanId") String edabanId,
                                                    @RequestParam(value = "subjectYear", required = false) Integer subjectYear) {
        try {
            kn05S003SubjectEdabnDao.delete(subId, edabanId, subjectYear);
            return ResponseEntity.ok("success");
        } catch (PastYearNotEditableException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        } catch (DataIntegrityViolationException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT)  // 409 Conflict
                    .body("学科级别编号为【" + edabanId + "】的科目有学生在用。所以删除不了。");
        }
    }
}
