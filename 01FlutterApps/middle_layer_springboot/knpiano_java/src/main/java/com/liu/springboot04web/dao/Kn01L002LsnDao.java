package com.liu.springboot04web.dao;

import com.liu.springboot04web.bean.Kn01L002LsnBean;
import com.liu.springboot04web.bean.Kn02F002FeeBean;
import com.liu.springboot04web.bean.Kn02F003AdvcLsnFeePayBean;
import com.liu.springboot04web.bean.Kn02F004PayBean;
import com.liu.springboot04web.bean.Kn03D004StuDocBean;
import com.liu.springboot04web.constant.KNConstant;
import com.liu.springboot04web.mapper.Kn01L002LsnMapper;
import com.liu.springboot04web.othercommon.DateUtils;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class Kn01L002LsnDao {

    @Autowired
    private Kn01L002LsnMapper knLsn001Mapper;
    @Autowired
    private Kn03D004StuDocDao knStuDoc001Dao;
    @Autowired
    private Kn02F002FeeDao kn02F002FeeDao;
    @Autowired
    private Kn02F004PayDao kn02f004PayDao;
    @Autowired
    Kn02F003AdvcLsnFeePayDao kn02F003LsnFeeAdvcPayDao;

    public List<Kn01L002LsnBean> getInfoList(String year) {
        List<Kn01L002LsnBean> list = knLsn001Mapper.getInfoList(year);
        return list;
    }

    // 手机前端：上课进度管理用的在课学生一览
    public List<Kn01L002LsnBean> getStuNameList(String year) {
        List<Kn01L002LsnBean> list = knLsn001Mapper.getStuNameList(year);
        return list;
    }

    // 手机前端页面课程表页面，获取指定年月日这一天的学生的排课课程
    public List<Kn01L002LsnBean> getInfoListByDay(String schedualDate) {
        List<Kn01L002LsnBean> list = knLsn001Mapper.getInfoListByDay(schedualDate);
        return list;
    }

    // [性能优化] 2026-03-02 课程表新潮版：一次性获取一整周的课程数据
    public List<Kn01L002LsnBean> getInfoListByWeek(String startDate, String endDate) {
        return knLsn001Mapper.getInfoListByWeek(startDate, endDate);
    }

    // 获取该生最新正在上课的1节课时长
    public Integer getMinutesPerLsn(String stuId, String subjectId) {
        return knLsn001Mapper.getMinutesPerLsn(stuId, subjectId);
    } 

    // 获取所有符合查询条件的课程信息
    public List<Kn01L002LsnBean> searchLessons(Map<String, Object> params) {
        return knLsn001Mapper.searchLessons(params);
    }

    public Kn01L002LsnBean getInfoById(String id) {
        Kn01L002LsnBean knLsn001Bean = knLsn001Mapper.getInfoById(id);
        return knLsn001Bean;
    }

    public void save(Kn01L002LsnBean knLsn001Bean) {
        if (knLsn001Bean.getLessonId() == null
                || knLsn001Bean.getLessonId().isEmpty()) {

            Map<String, Object> map = new HashMap<String, Object>();
            map.put("parm_in", KNConstant.CONSTANT_KN_LSN_SEQ);
            // 授業自動採番
            knLsn001Mapper.getNextSequence(map);
            knLsn001Bean.setLessonId(KNConstant.CONSTANT_KN_LSN_SEQ + (Integer) map.get("parm_out"));

            insert(knLsn001Bean);
        } else {
            update(knLsn001Bean);
        }
    }

    // 执行签到
    /* 2026-11-16 BUG-20261116 签到时按排课日期所在的档案钢琴级别价格区间取单价，并纠正子科目 修正开始 */
    // 原因：签到时要按排课日期纠正课程表的子科目，并把纠正结果告诉用户，所以返回值由 void 改为 String。
    //       返回值：子科目被纠正时为结果报告（含理由），没有纠正时为 null。
    // @Transactional
    // public void excuteSign(Kn01L002LsnBean knLsn001Bean) {
    @Transactional
    public String excuteSign(Kn01L002LsnBean knLsn001Bean) {
        String correctMessage = null;
    /* 2026-11-16 BUG-20261116 签到时按排课日期所在的档案钢琴级别价格区间取单价，并纠正子科目 修正结束 */
        // 检查该课程是否是有效的课程
        if (checkThisLsn(knLsn001Bean)) {

            // 确认该生到目前为止的计划课有没有上完43节课，如果超过43节课了，这节课即便拍的是计划课，也要强行按照加课来计算
            if (knLsn001Bean.getLessonType() == 1) {
                correctLessonTypeIfOverLimit_43(knLsn001Bean);
            }

            /* 2026-11-16 BUG-20261116 签到时按排课日期所在的档案钢琴级别价格区间取单价，并纠正子科目 追加开始 */
            // 按排课日期找到这节课所在的档案钢琴级别价格区间，课程表的子科目不一致时自动纠正（下面的 save 会一起更新）
            correctMessage = correctSubjectSubIdBySchedualDate(knLsn001Bean);
            /* 2026-11-16 BUG-20261116 签到时按排课日期所在的档案钢琴级别价格区间取单价，并纠正子科目 追加结束 */

            // 进行签到登记：对knLsn001Bean里的上课日期执行数据库表的更新操作
            // 签到日期的yyyy/mm/dd，必须和计划课日期或者调课日期的yyyy/mm/dd一致。不一致的情况下，web端（后台维护）放开让其继续执行，手机端则需要check，不能执行，需要通知后台管理人员在web（后台维护）平台替用户执行。
            Date scanQRDate = knLsn001Bean.getLsnAdjustedDate() == null ? knLsn001Bean.getSchedualDate()
                    : knLsn001Bean.getLsnAdjustedDate();
            knLsn001Bean.setScanQrDate(scanQRDate);
            // 更新《课程表》
            save(knLsn001Bean);

            // 如果课费预支付表里已经有了该课的预支付记录，就表示不必再往《课费表》里进行插入操作，否则会发生主键冲突
            String lessonId = knLsn001Bean.getLessonId();
            Kn02F003AdvcLsnFeePayBean advcPaidBean = kn02F003LsnFeeAdvcPayDao.getAdvcFeePaidyInfoByIds(lessonId, null,
                    null);
            if (knLsn001Bean.getLessonType() == 1 && advcPaidBean != null) {
                // 对课费预支付表里的该当lesson_id的advc_flg值做更新操作（advc_flg值，从0更新为1）
                advcPaidBean.setAdvcFlg(1); // 设置成1，表示课费预支付状态结束。
                kn02F003LsnFeeAdvcPayDao.update(advcPaidBean);

                // 对课费表不做任何操作（月计划课程在课费预支付表里存在的话，不能再往课费表里执行插入操作）。
                // 重复的lesson_id会导致主键冲突的数据库错误。
            /* 2026-11-16 BUG-20261116 按课时预支付（模式A）的课签到时不再写课费，撤销签到时不删课费 修正开始 */
            // 原因：按课时预支付（模式A）的课结算课，预支付时已经写好了课费（已支付）。
            //       原来只有月计划课会跳过写课费，课结算课签到时会用新的课费ID再写一条（未支付），同一节课出现两条课费。
            //       是不是预支付的课只看预支付表；月计划和课结算的预支付业务不同，所以单独设一个分支，月计划分支不动。
            } else if (knLsn001Bean.getLessonType() == 0 && advcPaidBean != null) {
                // 课结算的预支付课（模式A）：课费已在预支付时写好，对课费表不做任何操作。
            /* 2026-11-16 BUG-20261116 按课时预支付（模式A）的课签到时不再写课费，撤销签到时不删课费 修正结束 */
            /* 2026-12-24 BUG-20261224 已经有课费的课签到时不再写课费，付过钱的课撤销签到时不删课费 修正开始 */
            // 原因：课已排好、还没签到就先付钱的课（按课时预支付的模式B），课费已经写好，但不记录在预支付表里。
            //       只看预支付表的话，签到时会再写一条未支付的课费，同一节课出现两条课费。所以这里直接看课费表。
            } else if (hasLsnFee(lessonId)) {
                // 这节课已经有课费：只登记签到，对课费表不做任何操作。
            /* 2026-12-24 BUG-20261224 已经有课费的课签到时不再写课费，付过钱的课撤销签到时不删课费 修正结束 */
            } else {
                // 对签到的课程执行课费计算
                addNewLsnFee(knLsn001Bean);
            }
        }
        /* 2026-11-16 BUG-20261116 签到时按排课日期所在的档案钢琴级别价格区间取单价，并纠正子科目 追加开始 */
        return correctMessage;
        /* 2026-11-16 BUG-20261116 签到时按排课日期所在的档案钢琴级别价格区间取单价，并纠正子科目 追加结束 */
    }

    /* 2026-11-16 BUG-20261116 签到时按排课日期所在的档案钢琴级别价格区间取单价，并纠正子科目 追加开始 */
    /**
     * 按排课日期找到这节课所在的档案钢琴级别价格区间，课程表的子科目和它不一致时，自动纠正 bean 的子科目。
     * 一节课属于哪个区间只看排课日期（调过课的课也看排课日期），区间唯一，所以不需要用户确认，但要把结果告诉用户。
     * 本方法只改 bean，不更新数据库（由调用方更新）。碎课拼成整课（Kn01L003ExtraPiesesIntoOneDao）也调用本方法。
     *
     * @return 子科目被纠正时为结果报告（含理由），没有纠正时为 null
     */
    public String correctSubjectSubIdBySchedualDate(Kn01L002LsnBean knLsn001Bean) {
        Kn03D004StuDocBean stuDocBean = knStuDoc001Dao.getLsnPriceBySchedualDate(knLsn001Bean.getStuId(),
                knLsn001Bean.getSubjectId(), knLsn001Bean.getSchedualDate());
        if (stuDocBean == null || stuDocBean.getSubjectSubId().equals(knLsn001Bean.getSubjectSubId())) {
            return null;
        }

        String oldSubName = knLsn001Bean.getSubjectSubName() != null ? knLsn001Bean.getSubjectSubName()
                : knLsn001Bean.getSubjectSubId();
        String newSubName = stuDocBean.getSubjectSubName();
        float price = stuDocBean.getLessonFeeAdjusted() > 0 ? stuDocBean.getLessonFeeAdjusted() : stuDocBean.getLessonFee();
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd");
        String schedualDate = fmt.format(knLsn001Bean.getSchedualDate());
        String stuName = knLsn001Bean.getStuName() != null ? "【" + knLsn001Bean.getStuName() + "】" : "";

        // 纠正课程的子科目（课程表的更新由调用方执行）
        knLsn001Bean.setSubjectSubId(stuDocBean.getSubjectSubId());
        knLsn001Bean.setSubjectSubName(newSubName);

        return stuName + schedualDate + " 的课：子科目已从「" + oldSubName + "」改为「" + newSubName + "」。"
                + "理由：排课日期 " + schedualDate + " 属于「" + newSubName + "」的档案钢琴级别价格区间（"
                + fmt.format(stuDocBean.getAdjustedDate()) + " 起），课费按「" + newSubName + "」" + price + " 计算。";
    }
    /* 2026-11-16 BUG-20261116 签到时按排课日期所在的档案钢琴级别价格区间取单价，并纠正子科目 追加结束 */

    // 撤销签到
    @Transactional
    public void excuteUndo(Kn01L002LsnBean knLsn001Bean) {
        // 将签到日期撤销
        knLsn001Bean.setScanQrDate(null);
        restoreSignedLsn(knLsn001Bean.getLessonId());

        // 课费撤销
        undoNewLsnFee(knLsn001Bean);
    }

    public int updateLessonTime(Kn01L002LsnBean knLsn001Bean) {
        // 更新当日的上课时间
        return knLsn001Mapper.updateLessonTime(knLsn001Bean);
    }

    /**
     * 过期的科目，签到不可（比如1月上钢琴3级，现在是5月份都已經上4级的钢琴课，3级的课已经不再上了
     * 这个时候，把1月份为签到的课，在5月份执行签到的时候，这个3级的课就是过期的科目），不予执行签到。
     * 
     * @param knLsn001Bean
     * @return
     */
    private boolean checkThisLsn(Kn01L002LsnBean knLsn001Bean) {
        // 计算该科目最新的费用
        // Kn03D002StuDocBean stuDocBean =
        // knStuDoc001Dao.getLsnPrice(knLsn001Bean.getStuId(),
        // knLsn001Bean.getSubjectId());
        // TODO

        return true;
    }

    // 超过年度总课时（43）以后的计划排课在签到的时候，都要被强行转为加课
    private void correctLessonTypeIfOverLimit_43(Kn01L002LsnBean knLsn001Bean) {
        // 取得该生到目前为止，本年度计划课总课时
        // ✅ 使用Optional处理当返回的对象为null时返回值为0L
        float lsnCnt =  Optional.ofNullable(knLsn001Mapper.stuLsnCountByNow(knLsn001Bean.getStuId(), knLsn001Bean.getSubjectId())).orElse(0L);
        
        // 获取该生该科目年度总课时
        // ✅ 使用Optional处理当返回的对象为null时返回值为0L
        float yearLsnCnt = Optional.ofNullable(knLsn001Mapper.getYearLsnCnt(knLsn001Bean.getStuId(), knLsn001Bean.getSubjectId())).orElse(0L);

        // 到目前为止的总课时还没有达到43节课的，返回
        if (lsnCnt < yearLsnCnt) return;  // if (lsnCnt < 43) return;

        // 总课时超过43节课的，该课由计划课强行转换为加课
        knLsn001Bean.setLessonType(2);
    }

    // 将该签到课程新规登录到《课费管理表》里
    private void addNewLsnFee(Kn01L002LsnBean knLsn001Bean) {
        // 该签到课程的课费信息作成处理
        Kn02F002FeeBean kn02F002FeeBean = setLsnFeeBean(knLsn001Bean);

        // 新规课程费信息，保存到《课费管理表》里
        kn02F002FeeDao.save(kn02F002FeeBean);
    }

    private Kn02F002FeeBean setLsnFeeBean(Kn01L002LsnBean knLsn001Bean) {
        /* 2026-11-16 BUG-20261116 签到时按排课日期所在的档案钢琴级别价格区间取单价，并纠正子科目 修正开始 */
        // 原因：原来按「学生+科目+子科目」取这个子科目最新的档案，不看排课日期。
        //       同一子科目调价后，再给调价前月份的课签到，会取到新价格（应按排课日期所在的档案钢琴级别价格区间取）。
        // // 取得该生最新的档案记录信息
        // Kn03D004StuDocBean stuDocBean = knStuDoc001Dao.getLsnPrice(knLsn001Bean.getStuId(), knLsn001Bean.getSubjectId(),
        //         knLsn001Bean.getSubjectSubId());
        // 按排课日期取得这节课所在的档案钢琴级别价格区间的档案
        Kn03D004StuDocBean stuDocBean = knStuDoc001Dao.getLsnPriceBySchedualDate(knLsn001Bean.getStuId(),
                knLsn001Bean.getSubjectId(), knLsn001Bean.getSchedualDate());
        /* 2026-11-16 BUG-20261116 签到时按排课日期所在的档案钢琴级别价格区间取单价，并纠正子科目 修正结束 */

        Kn02F002FeeBean bean = new Kn02F002FeeBean();
        bean.setStuId(knLsn001Bean.getStuId());
        bean.setLessonId(knLsn001Bean.getLessonId());
        // 有调整价格的使用调整价格
        bean.setLsnFee(
                stuDocBean.getLessonFeeAdjusted() > 0 ? stuDocBean.getLessonFeeAdjusted() : stuDocBean.getLessonFee());
        // 利用计划课取得产生课费的月份
        bean.setLsnMonth(DateUtils.getCurrentDateYearMonth(knLsn001Bean.getSchedualDate()));

        // 课程类型lessonType 0:按课时结算的课程（课结算） 1:按月结算的课程（月计划） 2:按月结算的课程（月加课）
        bean.setLessonType(knLsn001Bean.getLessonType());
        bean.setSubjectId(knLsn001Bean.getSubjectId());
        bean.setPayStyle(stuDocBean.getPayStyle());
        bean.setOwnFlg(0);

        // 按月精算的课程的own_flg设定处理
        // 计划课还分为月计划:(lessonType=1)，和月加课:(lessonType=2)，这里处理的对象是月计划。月加课的费用另结算
        if (bean.getPayStyle() == 1 && bean.getLessonType() == 1) {
            setOwnFlg(bean);
        }

        return bean;
    }

    /**
     * 检测对象：月计划课在该月是否未满4节课的情况下做了结算操作
     * 对象场景：该月的计划课时签到未满（一个月4节课或5节课）的情况下，就执行了月精算处理
     * （也就是说，该月计划课程还没上满4节课（该月有第五周就时5节课）就已经执行了精算处理）
     * 业务场景：签到了1节课，就执行了按月计算处理，这样课费表里只有这一节签到课的ownFlg变更为0了
     * 那么剩下的这3节课，因为是计划课，所以在签到的同时也应当把自身的ownFlg设置为0存到课费金额表里
     */
    private void setOwnFlg(Kn02F002FeeBean bean) {
        List<Kn02F004PayBean> list = kn02f004PayDao.isHasMonthlyPaid(bean.getStuId(), bean.getSubjectId(),
                bean.getLsnMonth());
        if (list.size() > 0) {
            bean.setOwnFlg(1);
        }

    }

    /* 2026-12-24 BUG-20261224 已经有课费的课签到时不再写课费，付过钱的课撤销签到时不删课费 追加开始 */
    // 课费表里有没有这节课的课费（不管是签到时写的，还是预支付时写的）
    private boolean hasLsnFee(String lessonId) {
        Map<String, Object> condition = new HashMap<>();
        condition.put("lesson_id", lessonId);
        return !kn02F002FeeDao.searchLsnFee(condition).isEmpty();
    }
    /* 2026-12-24 BUG-20261224 已经有课费的课签到时不再写课费，付过钱的课撤销签到时不删课费 追加结束 */

    // 撤销时，对课费管理表登录的该科目的课费执行删除操作
    private void undoNewLsnFee(Kn01L002LsnBean knLsn001Bean) {
        // 从课费管理表取得该课的lsn_fee_id
        Map<String, Object> condition = new HashMap<>();
        condition.put("lesson_id", knLsn001Bean.getLessonId());

        // 此处虽然用的是Kn02F002FeeMapper的模糊查询，因为lesson_id在课费管理表里也是唯一值，所以不会出现多条记录的现象，所以使用该函数没有问题。
        List<Kn02F002FeeBean> searchResults = kn02F002FeeDao.searchLsnFee(condition);
        
        // 增强代码健壮性，防止抛出null异常
        if (searchResults.size() == 0) return;

        Kn02F002FeeBean feeBean = searchResults.get(0);

        // 如果课费预支付表里已经有了该课的预支付记录，就表示不必再往课费表里进行插入操作，否则会发生主键冲突
        String lessonId = knLsn001Bean.getLessonId();
        Kn02F003AdvcLsnFeePayBean advcPaidBean = kn02F003LsnFeeAdvcPayDao.getAdvcFeePaidyInfoByIds(lessonId, null,
                null);
        if (knLsn001Bean.getLessonType() == 1 && advcPaidBean != null) {
            // 对课费预支付表里的该当lesson_id的advc_flg值做更新操作（advc_flg值，从1还原为0）
            advcPaidBean.setAdvcFlg(0);
            kn02F003LsnFeeAdvcPayDao.update(advcPaidBean);

            // 因为课费预支付操作就有了《课程表》与《课费表》直接有外建约束的数据完整性，，此处不能执行课费表的删除操作。
            // 对《课费表》当日的课费记录不做删除处理
        /* 2026-11-16 BUG-20261116 按课时预支付（模式A）的课签到时不再写课费，撤销签到时不删课费 修正开始 */
        // 原因：按课时预支付（模式A）的课结算课，课费是预支付时写的（已支付），不是签到时写的。
        //       原来撤销签到会把这条课费物理删除，支付记录就对不上任何课。
        //       撤销签到只撤销签到日期（excuteUndo 的 restoreSignedLsn 已做），回到预支付刚做完的状态。
        } else if (knLsn001Bean.getLessonType() == 0 && advcPaidBean != null) {
            // 课结算的预支付课（模式A）：课费不删除。
        /* 2026-11-16 BUG-20261116 按课时预支付（模式A）的课签到时不再写课费，撤销签到时不删课费 修正结束 */
        /* 2026-12-24 BUG-20261224 已经有课费的课签到时不再写课费，付过钱的课撤销签到时不删课费 修正开始 */
        // 原因：付过钱的课撤销签到时，原来会把课费物理删除，支付记录就对不上任何课。
        //       只限按节付钱的课（课结算、月加课）。月计划课整月一起付钱，几节课共用一个课费编号，保持原来的处理。
        } else if (knLsn001Bean.getLessonType() != 1 && feeBean.getOwnFlg() == 1) {
            // 课费已支付：课费和支付记录都保留，只撤销签到。
        /* 2026-12-24 BUG-20261224 已经有课费的课签到时不再写课费，付过钱的课撤销签到时不删课费 修正结束 */
        } else {
            // 对《课费表》当日的课费记录做删除处理
            kn02F002FeeDao.delete(feeBean.getLsnFeeId(), feeBean.getLessonId());
        }
    }

    // 撤销签到
    public void restoreSignedLsn(String lessonId) {
        knLsn001Mapper.restoreSignedLsn(lessonId);
    }

    // 撤销调课
    public void reScheduleLsnCancel(String lessonId) {
        knLsn001Mapper.reScheduleLsnCancel(lessonId);
    }

    // 新規排课
    private void insert(Kn01L002LsnBean knLsn001Bean) {
        if (knLsn001Bean.getMemo() != null && knLsn001Bean.getMemo().isEmpty()) {
            knLsn001Bean.setMemo(null);
        }
        knLsn001Mapper.insertInfo(knLsn001Bean);
    }

    // 修改排课
    private void update(Kn01L002LsnBean knLsn001Bean) {
        knLsn001Mapper.updateInfo(knLsn001Bean);
        String memo = knLsn001Bean.getMemo();
        knLsn001Mapper.updateMemo(knLsn001Bean.getLessonId(),
                (memo != null && memo.isEmpty()) ? null : memo);
    }

    // 削除排课
    public void delete(String id) {
        knLsn001Mapper.deleteInfo(id);
    }

    // 更新备注
    public int updateMemo(String id, String memo) {
        // 空字符串统一转为null，与Web端保存行为保持一致
        return knLsn001Mapper.updateMemo(id, (memo != null && memo.isEmpty()) ? null : memo);
    }

    // 手机前端：课程进度统计--【还未上课统计】Tab，提取未上课（未签到）的 处理
    public List<Kn01L002LsnBean> getUnScanSQDateLsnInfoByYear(String stuId, String year) {
        return knLsn001Mapper.getUnScanSQDateLsnInfoByYear(stuId, year);
    }

    // 手机前端：课程进度统计，提取当前年度已经签到完了的课程详细记录（体现排课信息【计】和调课信息【调？】，加课换正课【转】零碎课拼凑1整节课之后换正课信息【拼】）
    public List<Kn01L002LsnBean> getScanSQDateLsnInfoByYear(String stuId, String year) {
        return knLsn001Mapper.getScanSQLsnInfoByYear(stuId, year);
    }

    // [课程排他状态功能] 查询指定时间段内的冲突课程
    public List<Kn01L002LsnBean> findConflictLessons(Date schedualDate, Integer classDuration, String excludeLessonId) {
        return knLsn001Mapper.findConflictLessons(schedualDate, classDuration, excludeLessonId);
    }

}