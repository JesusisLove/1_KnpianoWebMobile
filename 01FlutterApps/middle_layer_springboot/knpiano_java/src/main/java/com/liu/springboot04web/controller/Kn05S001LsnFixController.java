package com.liu.springboot04web.controller;

import com.liu.springboot04web.bean.Kn05S001LsnFixBean;
import com.liu.springboot04web.dao.Kn05S001LsnFixDao;
import com.liu.springboot04web.othercommon.CommonProcess;
import com.liu.springboot04web.service.conflict.ConflictCheckService;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;



@Controller
public class Kn05S001LsnFixController {
    private final Kn05S001LsnFixDao knFixLsn001Dao;
    private final ConflictCheckService conflictCheckService;

    @Autowired
    public Kn05S001LsnFixController(Kn05S001LsnFixDao knFixLsn001Dao,
                                    ConflictCheckService conflictCheckService) {
        this.knFixLsn001Dao = knFixLsn001Dao;
        this.conflictCheckService = conflictCheckService;
    }

    // [固定排课新潮版 Web端] 2026-03-21 网格局部刷新专用JSON接口（保存后AJAX刷新网格，避免整页reload）
    @GetMapping("/kn_fixlsn_001_json")
    @ResponseBody
    public Collection<Kn05S001LsnFixBean> listJson() {
        return knFixLsn001Dao.getInfoList();
    }

    // 【KNPiano后台维护 固定课时信息】ボタンをクリック
    @GetMapping("/kn_fixlsn_001_all")
    public String list(Model model) {
        // 学生固定排课一览取得
        Collection<Kn05S001LsnFixBean> searchResults = knFixLsn001Dao.getInfoList();
        model.addAttribute("fixedLessonList", searchResults);

        List<String> resultsTabDays = CommonProcess.sortWeekdays(getResultsTabDays(searchResults));
        model.addAttribute("resultsTabDays", resultsTabDays);
        // 2026-12-27 BUG-20261226-01：刚删除完课的人，停在被删除的课的那个星期（由删除处理传过来）；其他情况都停在 Mon
        if (!model.containsAttribute("activeDay")) {
            model.addAttribute("activeDay", "Mon");
        }

        return "kn_fixlsn_001/knfixlsn001_list";
    }

    // 【明细検索一覧】検索ボタンを押下
    @GetMapping("/kn_fixlsn_001/search")
    public String search(@RequestParam Map<String, Object> queryParams, Model model) {
        // 回传参数设置（画面检索部的查询参数）
        Map<String, Object> backForwordMap = new HashMap<>();
        backForwordMap.putAll(queryParams);
        model.addAttribute("fixedLessonMap", backForwordMap);

        /* 对Map里的key值做转换更改：将Bean的项目值改成表字段的项目值。例如: stuId改成stu_id
           目的是，这个Map要传递到KnFixLsn001Mapper.xml哪里做SQL的Where的查询条件 */
        Map<String, Object> conditions = CommonProcess.convertToSnakeCase(queryParams);

        // 将queryParams传递给Service层或Mapper接口
        Collection<Kn05S001LsnFixBean> searchResults = knFixLsn001Dao.searchFixedLessons(conditions);
        model.addAttribute("fixedLessonList", searchResults);

        List<String> resultsTabDays = CommonProcess.sortWeekdays(getResultsTabDays(searchResults));
        model.addAttribute("resultsTabDays", resultsTabDays);
        // 学生一周有复数天的排课，则默认显示第一个卡片（从Mon到Sun）
        model.addAttribute("activeDay", resultsTabDays.size()>0?resultsTabDays.get(0):"");

        return "kn_fixlsn_001/knfixlsn001_list"; // 返回只包含搜索结果表格部分的Thymeleaf模板
    }

    // [固定排课新潮版 Web端] 2026-03-20 新潮版网格专用JSON保存端点（带冲突检测）
    // 用于 knfixlsn001_list.html 新潮版的 Quick Add / Add Modal / Edit Modal / 拖拽 操作
    @PostMapping("/kn_fixlsn_001_grid")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> executeFixedLessonGridSave(
            @RequestBody Kn05S001LsnFixBean knFixLsn001Bean) {

        String originalFixedWeek = knFixLsn001Bean.getOriginalFixedWeek();
        boolean addNewMode = (originalFixedWeek == null || originalFixedWeek.isEmpty());

        Boolean forceOverlap = knFixLsn001Bean.getForceOverlap();
        if (forceOverlap == null) forceOverlap = false;

        // 冲突检测
        if (!forceOverlap) {
            Integer classDuration = knFixLsn001Bean.getClassDuration();

            String excludeStuId    = addNewMode ? null : knFixLsn001Bean.getStuId();
            String excludeSubjectId = addNewMode ? null : knFixLsn001Bean.getSubjectId();

            List<Kn05S001LsnFixBean> conflictLessons = knFixLsn001Dao.findConflictLessons(
                    knFixLsn001Bean.getFixedWeek(),
                    knFixLsn001Bean.getFixedHour(),
                    knFixLsn001Bean.getFixedMinute(),
                    classDuration,
                    excludeStuId,
                    excludeSubjectId);

            if (conflictLessons != null && !conflictLessons.isEmpty()) {
                Map<String, Object> conflictResponse = conflictCheckService.buildConflictResponse(
                        conflictLessons, knFixLsn001Bean.getStuId());
                return conflictCheckService.toResponseEntity(conflictResponse);
            }
        }

        // 无冲突或强制保存，执行保存
        if (addNewMode) {
            // [BUG Fix 2026-03-21] 预检查：同一学生+同科目+同星期已存在时，返回可读错误提示
            // （原来依赖DataIntegrityViolationException静默捕获，用户感知为"无反应"）
            Kn05S001LsnFixBean existingLesson = knFixLsn001Dao.getInfoByKey(
                    knFixLsn001Bean.getStuId(),
                    knFixLsn001Bean.getSubjectId(),
                    knFixLsn001Bean.getFixedWeek());
            if (existingLesson != null) {
                Map<String, Object> errResponse = new HashMap<>();
                errResponse.put("success", false);
                errResponse.put("hasConflict", false);
                errResponse.put("message", "该学生的同一科目在 " + knFixLsn001Bean.getFixedWeek() + " 已有固定排课，不能重复添加。");
                return ResponseEntity.ok(errResponse);
            }
            try {
                knFixLsn001Dao.save(knFixLsn001Bean, true);
            } catch (DataIntegrityViolationException e) {
                // 竞争条件安全网：并发INSERT同一主键时静默忽略
            }
        } else if (originalFixedWeek != null && !originalFixedWeek.isEmpty()) {
            // 拖拽/编辑星期变更时，检查目标槽位是否已被自身占用
            if (!knFixLsn001Bean.getFixedWeek().equals(originalFixedWeek)) {
                Kn05S001LsnFixBean existingAtTarget = knFixLsn001Dao.getInfoByKey(
                        knFixLsn001Bean.getStuId(),
                        knFixLsn001Bean.getSubjectId(),
                        knFixLsn001Bean.getFixedWeek());
                if (existingAtTarget != null) {
                    Map<String, Object> conflictResponse = conflictCheckService.buildConflictResponse(
                            Collections.singletonList(existingAtTarget), knFixLsn001Bean.getStuId());
                    return conflictCheckService.toResponseEntity(conflictResponse);
                }
            }
            knFixLsn001Dao.save(knFixLsn001Bean, false, originalFixedWeek);
        } else {
            knFixLsn001Dao.save(knFixLsn001Bean, false);
        }

        // [固定排课新潮版 Web端] 2026-03-21 保存成功时在响应中附带最新课程列表，供前端直接刷新网格
        Map<String, Object> successResponse = conflictCheckService.buildSuccessResponse();
        successResponse.put("lessonList", knFixLsn001Dao.getInfoList());
        return conflictCheckService.toResponseEntity(successResponse);
    }

    // 【明细検索一覧】削除ボタンを押下
    @DeleteMapping("/kn_fixlsn_001/{stuId}/{subjectId}/{fixedWeek}")
    public String executeFixedLessonDelete (@PathVariable("stuId") String stuId, 
                                            @PathVariable("subjectId") String subjectId, 
                                            @PathVariable("fixedWeek") String fixedWeek, 
                                            RedirectAttributes redirectAttributes) {
        knFixLsn001Dao.deleteByKeys(stuId, subjectId, fixedWeek);
        // 2026-12-27 BUG-20261226-01：星期只传给删除的这个人。原来放在方法外面，别人打开画面也会停在这个星期
        redirectAttributes.addFlashAttribute("activeDay", fixedWeek);
        return "redirect:/kn_fixlsn_001_all";
    }

    // 从结果集中去除掉重复的星期，前端页面脚本以此定义tab名
    private List<String> getResultsTabDays(Collection<Kn05S001LsnFixBean> collection) {

        List<String> activeDaysList = new ArrayList<>();
        for (Kn05S001LsnFixBean bean : collection) {
            activeDaysList.add(bean.getFixedWeek());
        }
        return CommonProcess.removeDuplicates(activeDaysList) ;
    }

}