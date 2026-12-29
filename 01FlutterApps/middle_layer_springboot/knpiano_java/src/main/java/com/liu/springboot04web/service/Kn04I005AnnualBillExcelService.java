package com.liu.springboot04web.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.PrintSetup;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.WorkbookUtil;
import org.apache.poi.xssf.usermodel.XSSFCell;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFRow;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.liu.springboot04web.bean.Kn04I005AnnualBillDetailBean;
import com.liu.springboot04web.dao.Kn04I005AnnualBillDao;

/**
 * [年度账单明细] 2026-12-28
 * 把一个学生一个年度的课和付款导出成Excel。一个科目一张工作表，每节课一行，按月份分组。
 * 有两个版本：给家长、核对账目（老师用）。布局相同，只是给家长的没有入账银行，坏账写成未支付，另外还列出没来上的课。
 * 业务规则见：4_KNPianoDoc/2_KnPiano/1_设计文档/4_综合管理/年度账单明细功能/ 概要设计2.9、详细设计第11章
 */
@Service
public class Kn04I005AnnualBillExcelService {

    private static final String[] PARENT_HEADERS = {"月份", "上课日期（签到）", "原计划日期", "课程种别", "节数",
                                                    "单价", "支付金额", "支付日期", "备注"};
    private static final int[] PARENT_WIDTHS = {9, 31, 26, 12, 8, 10, 13, 14, 36};
    private static final String[] TEACHER_HEADERS = {"月份", "上课日期（签到）", "原计划日期", "课程种别", "节数",
                                                     "单价", "支付金额", "支付日期", "入账银行", "备注"};
    private static final int[] TEACHER_WIDTHS = {9, 28, 26, 12, 8, 10, 13, 14, 18, 36};

    private static final int HEADER_ROW = 3;        // 表头所在行（从0开始）
    private static final int AMOUNT_COL = 6;        // 支付金额列，右边一列是支付日期
    private static final String BLACK = "000000";
    private static final String RED = "C00000";
    // 每节课的字体颜色，和Web端「课程信息管理」的排课明细（tab_lsn_by_stu.html）相同；零碎课拼整课的暗蓝色是导出专用
    private static final String BLUE = "2196F3";     // 月计划
    private static final String PINK = "FF69B4";     // 月加课、零碎课
    private static final String GREEN = "4CAF50";    // 课时支付
    private static final String BROWN = "8B4513";    // 加课换正课（粗体）
    private static final String NAVY = "1F3A7A";     // 零碎课拼整课换正课（粗体）
    private static final String GRAY = "808080";     // 没来上的课

    @Autowired
    private Kn04I005AnnualBillDao dao;

    // 下载用的文件名和内容
    public static class ExcelFile {
        public final String name;
        public final byte[] content;

        ExcelFile(String name, byte[] content) {
            this.name = name;
            this.content = content;
        }
    }

    // 金额和节数的累计（每月小计、合计）
    private static class Sum {
        BigDecimal paid = BigDecimal.ZERO;
        BigDecimal unpaid = BigDecimal.ZERO;
        BigDecimal badDebt = BigDecimal.ZERO;
        BigDecimal count = BigDecimal.ZERO;         // 节数（包含已付未上课的）

        void add(Sum s) {
            paid = paid.add(s.paid);
            unpaid = unpaid.add(s.unpaid);
            badDebt = badDebt.add(s.badDebt);
            count = count.add(s.count);
        }
    }

    public ExcelFile export(String year, String stuId, boolean forTeacher) throws IOException {
        List<Kn04I005AnnualBillDetailBean> list = dao.getLsnDetailList(year, stuId);
        if (!forTeacher) {
            // 没来上的课，放在同一个科目、同一个月的最后（排序不会打乱原来的先后）
            list.addAll(dao.getAbsentLsnList(year, stuId, LocalDate.now().toString()));
            list.sort(Comparator.comparing(Kn04I005AnnualBillDetailBean::getSubjectId)
                    .thenComparing(Kn04I005AnnualBillDetailBean::getLsnMon));
        }
        String stuName = list.isEmpty() ? stuId : list.get(0).getStuName();

        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (List<Kn04I005AnnualBillDetailBean> subject
                    : groupBy(list, Kn04I005AnnualBillDetailBean::getSubjectId).values()) {
                new SheetWriter(wb, year, subject, forTeacher).write();
            }
            if (list.isEmpty()) {
                wb.createSheet("没有数据");
            }
            wb.write(out);
            String name = stuName.trim() + "_" + year + "年度账单明细" + (forTeacher ? "_核对账目" : "") + ".xlsx";
            return new ExcelFile(name, out.toByteArray());
        }
    }

    // 按指定项目分组，保持SQL的排序
    private static <K> Map<K, List<Kn04I005AnnualBillDetailBean>> groupBy(
            List<Kn04I005AnnualBillDetailBean> list, Function<Kn04I005AnnualBillDetailBean, K> key) {
        Map<K, List<Kn04I005AnnualBillDetailBean>> map = new LinkedHashMap<>();
        for (Kn04I005AnnualBillDetailBean b : list) {
            map.computeIfAbsent(key.apply(b), k -> new ArrayList<>()).add(b);
        }
        return map;
    }

    // 写一张工作表（一个科目）
    private static class SheetWriter {
        private final XSSFWorkbook wb;
        private final XSSFSheet sheet;
        private final String year;
        private final List<Kn04I005AnnualBillDetailBean> lsnList;
        private final boolean forTeacher;
        private final boolean monthly;      // true：按月支付
        private final int colCount;
        private final Map<String, XSSFCellStyle> styles = new LinkedHashMap<>();
        private final Map<String, Sum> kindSums = new LinkedHashMap<>();    // 按课程种别的合计（按月支付的科目用）
        private int rowNo = HEADER_ROW + 1;

        SheetWriter(XSSFWorkbook wb, String year, List<Kn04I005AnnualBillDetailBean> lsnList, boolean forTeacher) {
            this.wb = wb;
            this.year = year;
            this.lsnList = lsnList;
            this.forTeacher = forTeacher;
            // 缴费方式以有课费的课为准，整年都没来上课的科目才用没来上的课的
            this.monthly = lsnList.stream().filter(b -> b.getAbsentFlg() == 0).findFirst()
                    .orElse(lsnList.get(0)).getPayStyle() == 1;
            this.colCount = forTeacher ? TEACHER_HEADERS.length : PARENT_HEADERS.length;
            this.sheet = wb.createSheet(WorkbookUtil.createSafeSheetName(lsnList.get(0).getSubjectName()));
        }

        void write() {
            writeHeader();
            Sum total = new Sum();
            for (List<Kn04I005AnnualBillDetailBean> month
                    : groupBy(lsnList, Kn04I005AnnualBillDetailBean::getLsnMon).values()) {
                total.add(writeMonth(month));
            }
            if (monthly) {
                for (String kind : new String[]{"月计划", "月加课", "零碎课"}) {
                    if (kindSums.containsKey(kind)) {
                        writeSumRow(kind + "合计", kindSums.get(kind), "EDEDED", "月计划".equals(kind) ? BLUE : PINK);
                    }
                }
            }
            writeSumRow(monthly ? "总合计" : "合计", total, "D9D9D9", BLACK);
            writeTitle(total);
            setPrint();
        }

        private void writeHeader() {
            String[] headers = forTeacher ? TEACHER_HEADERS : PARENT_HEADERS;
            int[] widths = forTeacher ? TEACHER_WIDTHS : PARENT_WIDTHS;
            XSSFRow row = sheet.createRow(HEADER_ROW);
            row.setHeightInPoints(24);
            for (int c = 0; c < colCount; c++) {
                sheet.setColumnWidth(c, widths[c] * 256);
                XSSFCell cell = row.createCell(c);
                cell.setCellValue(headers[c]);
                cell.setCellStyle(style("header", monthly ? "4472C4" : "00A84F", "FFFFFF", true, HorizontalAlignment.CENTER));
            }
        }

        // 一个月：一张课费单一组（月计划课一个月共用一张，其他每节课一张）
        private Sum writeMonth(List<Kn04I005AnnualBillDetailBean> month) {
            Sum sum = new Sum();
            int firstRow = rowNo;
            String monthName = month.get(0).getLsnMon() + "月";
            for (List<Kn04I005AnnualBillDetailBean> fee
                    : groupBy(month, Kn04I005AnnualBillDetailBean::getLsnFeeId).values()) {
                writeFee(fee, sum);
            }
            for (int r = firstRow; r < rowNo; r++) {
                text(sheet.getRow(r), 0, r == firstRow ? monthName : "", monthStyle());
            }
            merge(firstRow, rowNo - 1, 0, 0);
            writeSumRow(monthName + "小计", sum, "F2F2F2", BLACK);
            return sum;
        }

        private void writeFee(List<Kn04I005AnnualBillDetailBean> fee, Sum monthSum) {
            int firstRow = rowNo;
            Sum sum = new Sum();
            for (Kn04I005AnnualBillDetailBean b : fee) {
                writeLsn(b, sum);
            }
            if (fee.get(0).getAbsentFlg() == 1) {
                return;     // 没来上的课没有课费
            }
            writePayment(fee, sheet.getRow(firstRow), sum);
            monthSum.add(sum);
            kindSums.computeIfAbsent(kindName(fee.get(0)), k -> new Sum()).add(sum);
            merge(firstRow, rowNo - 1, AMOUNT_COL, AMOUNT_COL);
            merge(firstRow, rowNo - 1, AMOUNT_COL + 1, AMOUNT_COL + 1);
            if (forTeacher) {
                merge(firstRow, rowNo - 1, AMOUNT_COL + 2, AMOUNT_COL + 2);
            }
        }

        private void writeLsn(Kn04I005AnnualBillDetailBean b, Sum sum) {
            XSSFRow row = sheet.createRow(rowNo++);
            row.setHeightInPoints(20);
            for (int c = 0; c < colCount; c++) {
                text(row, c, "", body(BLACK));
            }
            String color = fontColor(b);
            text(row, 1, lsnDate(b), body(color));
            text(row, 2, originalDate(b), body(color));
            text(row, 3, kindName(b), body(color));
            if (b.getAbsentFlg() == 1) {
                number(row, 4, BigDecimal.ZERO, "General", body(color));
            } else {
                number(row, 4, b.getLsnCount().setScale(2, RoundingMode.HALF_UP), "General", body(color));
                money(row, 5, b.getSubjectPrice(), right(color));
                sum.count = sum.count.add(b.getLsnCount());
            }
            String remark = remark(b);
            text(row, colCount - 1, remark, left(color));
            int lines = lineCount(remark);
            if (lines > 1) {
                row.setHeightInPoints(18 * lines);      // 备注一行写不下时，按行数留出高度
            }
        }

        // 一张课费单的支付金额、支付日期、入账银行
        private void writePayment(List<Kn04I005AnnualBillDetailBean> fee, XSSFRow row, Sum sum) {
            Kn04I005AnnualBillDetailBean first = fee.get(0);
            BigDecimal due = dueAmount(fee);
            if (first.getBadDebtFlg() == 1) {
                sum.badDebt = sum.badDebt.add(due);
                money(row, AMOUNT_COL, due, redRight());
                text(row, AMOUNT_COL + 1, forTeacher ? "坏账" : "未支付", red());
            } else if (first.getOwnFlg() == 1) {
                BigDecimal paid = first.getLsnPay() == null ? due : first.getLsnPay();
                sum.paid = sum.paid.add(paid);
                String color = typeColor(first.getLessonType());
                money(row, AMOUNT_COL, paid, right(color));
                text(row, AMOUNT_COL + 1, first.getPayDate(), body(color));
                if (forTeacher) {
                    text(row, AMOUNT_COL + 2, first.getBankName(), body(color));
                }
            } else {
                sum.unpaid = sum.unpaid.add(due);
                money(row, AMOUNT_COL, due, redRight());
                text(row, AMOUNT_COL + 1, "未支付", red());
            }
        }

        // 应付金额：月计划课＝单价×4（每月第5节课的单价可能是0，所以取最大值），其他＝该节课的课费
        private BigDecimal dueAmount(List<Kn04I005AnnualBillDetailBean> fee) {
            if (fee.get(0).getLessonType() != 1) {
                return fee.get(0).getLsnFee();
            }
            BigDecimal price = BigDecimal.ZERO;
            for (Kn04I005AnnualBillDetailBean b : fee) {
                price = price.max(b.getSubjectPrice());
            }
            return price.multiply(new BigDecimal(4));
        }

        // 每月小计、合计：节数、已支付金额，右边写未支付和坏账
        private void writeSumRow(String label, Sum sum, String bg, String color) {
            XSSFRow row = sheet.createRow(rowNo++);
            row.setHeightInPoints(20);
            XSSFCellStyle base = style("sum" + bg + color, bg, color, true, HorizontalAlignment.CENTER);
            XSSFCellStyle num = style("sumR" + bg + color, bg, color, true, HorizontalAlignment.RIGHT);
            XSSFCellStyle red = style("sumRed" + bg, bg, RED, true, HorizontalAlignment.LEFT);
            for (int c = 0; c < colCount; c++) {
                text(row, c, "", base);
            }
            text(row, 0, label, base);
            merge(row.getRowNum(), row.getRowNum(), 0, 3);
            number(row, 4, sum.count.setScale(2, RoundingMode.HALF_UP), "General", base);
            money(row, AMOUNT_COL, sum.paid, num);
            text(row, AMOUNT_COL + 1, unpaidText(sum), red);
            merge(row.getRowNum(), row.getRowNum(), AMOUNT_COL + 1, colCount - 1);
        }

        // 最上面两行：标题、导出日期；学生、科目、已支付和未支付总额
        private void writeTitle(Sum total) {
            Kn04I005AnnualBillDetailBean first = lsnList.get(0);
            String today = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd"));
            XSSFRow title = sheet.createRow(0);
            title.setHeightInPoints(28);
            XSSFCellStyle titleStyle = plain(16, "000000");
            titleStyle.setAlignment(HorizontalAlignment.LEFT);
            text(title, 0, year + "年度 上课与支付明细" + (forTeacher ? "（核对账目）" : ""), titleStyle);

            XSSFRow info = sheet.createRow(1);
            info.setHeightInPoints(20);
            text(info, 0, "学生：" + first.getStuName() + "　　科目：" + first.getSubjectName()
                    + "（" + (monthly ? "按月支付" : "课时支付") + "）　　导出日期：" + today, plain(11, "000000"));

            XSSFRow summary = sheet.createRow(2);
            summary.setHeightInPoints(20);
            String unpaid = unpaidText(total);
            text(summary, 0, "已支付 " + yen(total.paid), plain(11, "000000"));
            text(summary, 2, unpaid.isEmpty() ? "没有未支付的课费" : unpaid,
                    plain(11, unpaid.isEmpty() ? "000000" : RED));
        }

        // 给家长的版本，坏账算在未支付里
        private String unpaidText(Sum sum) {
            BigDecimal unpaid = forTeacher ? sum.unpaid : sum.unpaid.add(sum.badDebt);
            List<String> parts = new ArrayList<>();
            if (unpaid.signum() > 0) {
                parts.add("未支付 " + yen(unpaid));
            }
            if (forTeacher && sum.badDebt.signum() > 0) {
                parts.add("坏账 " + yen(sum.badDebt));
            }
            return String.join("　", parts);
        }

        // 没来上的课、加课换正课、零碎课拼整课有自己的颜色，其他按课程种别（未支付、坏账另外用红色字）
        private String fontColor(Kn04I005AnnualBillDetailBean b) {
            if (b.getAbsentFlg() == 1) {
                return GRAY;
            }
            if (b.getPiecesScanqrDates() != null) {
                return NAVY;
            }
            return b.getExtraToScheFlg() == 1 ? BROWN : typeColor(b.getLessonType());
        }

        private String typeColor(int lessonType) {
            switch (lessonType) {
                case 1:  return BLUE;
                case 2:  return PINK;
                default: return GREEN;
            }
        }

        // 课程种别。不足一节的加课叫零碎课，和年度账单明细画面的分法相同
        private String kindName(Kn04I005AnnualBillDetailBean b) {
            switch (b.getLessonType()) {
                case 1:  return "月计划";
                case 2:  return b.getAbsentFlg() == 0 && b.getLsnCount().compareTo(BigDecimal.ONE) < 0 ? "零碎课" : "月加课";
                default: return "课时支付";
            }
        }

        // 签到日期就是实际上课日期；还没签到的写计划日期，并注明未上课
        // 加课换正课写换成正课的日期，和手机端的「现正课」相同（没有选时间的只写日期）。原来加课的签到日期写在备注里
        private String lsnDate(Kn04I005AnnualBillDetailBean b) {
            if (b.getEmptyMonthFlg() == 1) {
                return "本月没有课";
            }
            if (b.getScanqrDate() != null) {
                if (b.getExtraToScheFlg() == 1) {
                    return dateText(b.getSchedualDate()).replace("00:00", "");
                }
                return dateText(b.getScanqrDate());
            }
            return dateText(b.getLsnAdjustedDate() != null ? b.getLsnAdjustedDate() : b.getSchedualDate())
                    + (b.getAbsentFlg() == 1 ? " 没来上课" : " 未上课");
        }

        private String originalDate(Kn04I005AnnualBillDetailBean b) {
            if (b.getOriginalSchedualDate() != null) {
                return dateText(b.getOriginalSchedualDate());
            }
            return b.getLsnAdjustedDate() != null ? dateText(b.getSchedualDate()) : "";
        }

        private String remark(Kn04I005AnnualBillDetailBean b) {
            List<String> parts = new ArrayList<>();
            if (b.getPiecesScanqrDates() != null) {
                List<String> dates = new ArrayList<>();
                for (String date : b.getPiecesScanqrDates().split(",")) {
                    dates.add(dayText(date));
                }
                parts.add("零碎课拼整课换正课，签到日期：\n" + String.join("、", dates));
            } else if (b.getExtraToScheFlg() == 1) {
                parts.add("加课换正课" + (b.getScanqrDate() == null ? "" : "，签到日期：\n" + dateText(b.getScanqrDate())));
            } else if (b.getLsnAdjustedDate() != null) {
                parts.add("调课From " + dateText(b.getSchedualDate()));
            }
            // 给家长的版本不写坏账理由，因为坏账要写成未支付
            if (forTeacher && b.getBadDebtFlg() == 1 && b.getBadDebtMemo() != null && !b.getBadDebtMemo().isEmpty()) {
                parts.add("坏账理由：" + b.getBadDebtMemo());
            }
            if (b.getLsnMemo() != null && !b.getLsnMemo().trim().isEmpty()) {
                parts.add(b.getLsnMemo().trim());
            }
            return String.join("，", parts);
        }

        // 备注需要几行：备注列的宽度约能写34个半角字符，汉字占2个
        private int lineCount(String remark) {
            int lines = 0;
            for (String line : remark.split("\n")) {
                int width = line.chars().map(c -> c > 0xFF ? 2 : 1).sum();
                lines += Math.max(1, (width + 33) / 34);
            }
            return lines;
        }

        // 2026-12-14 17:00 → 2026/12/14（一）17:00
        private String dateText(String date) {
            return dayText(date.substring(0, 10)) + date.substring(11);
        }

        // 2026-12-14 → 2026/12/14（一）
        private String dayText(String date) {
            LocalDate d = LocalDate.parse(date);
            return d.format(DateTimeFormatter.ofPattern("yyyy/MM/dd"))
                    + "（" + "一二三四五六日".charAt(d.getDayOfWeek().getValue() - 1) + "）";
        }

        // 和单元格里的金额写法相同：整数不带小数点，有小数时显示两位
        private String yen(BigDecimal v) {
            return "¥" + new DecimalFormat(isInteger(v) ? "#,##0" : "#,##0.00").format(v);
        }

        private boolean isInteger(BigDecimal v) {
            return v.stripTrailingZeros().scale() <= 0;
        }

        private void setPrint() {
            sheet.setDisplayGridlines(false);
            sheet.createFreezePane(0, HEADER_ROW + 1);
            sheet.setRepeatingRows(new CellRangeAddress(HEADER_ROW, HEADER_ROW, 0, colCount - 1));
            sheet.setHorizontallyCenter(true);
            sheet.setFitToPage(true);
            PrintSetup print = sheet.getPrintSetup();
            print.setPaperSize(PrintSetup.A4_PAPERSIZE);
            print.setLandscape(true);
            print.setFitWidth((short) 1);
            print.setFitHeight((short) 0);
        }

        // ---- 单元格和样式 ----

        private void merge(int r1, int r2, int c1, int c2) {
            if (r1 != r2 || c1 != c2) {
                sheet.addMergedRegion(new CellRangeAddress(r1, r2, c1, c2));
            }
        }

        private XSSFCell cell(XSSFRow row, int col) {
            XSSFCell cell = row.getCell(col);
            return cell != null ? cell : row.createCell(col);
        }

        private void text(XSSFRow row, int col, String value, XSSFCellStyle style) {
            XSSFCell cell = cell(row, col);
            cell.setCellValue(value);
            cell.setCellStyle(style);
        }

        // 金额：整数不带小数点，有小数时显示两位
        private void money(XSSFRow row, int col, BigDecimal value, XSSFCellStyle base) {
            number(row, col, value, isInteger(value) ? "\"¥\"#,##0" : "\"¥\"#,##0.00", base);
        }

        private void number(XSSFRow row, int col, BigDecimal value, String format, XSSFCellStyle base) {
            XSSFCell cell = cell(row, col);
            cell.setCellValue(value.doubleValue());
            cell.setCellStyle(styles.computeIfAbsent(base.getIndex() + format, k -> {
                XSSFCellStyle s = wb.createCellStyle();
                s.cloneStyleFrom(base);
                s.setDataFormat(wb.createDataFormat().getFormat(format));
                return s;
            }));
        }

        // 换成正课的课用粗体
        private boolean isBold(String color) {
            return BROWN.equals(color) || NAVY.equals(color);
        }

        private XSSFCellStyle body(String color) {
            return style("body" + color, null, color, isBold(color), HorizontalAlignment.CENTER);
        }

        private XSSFCellStyle left(String color) {
            return style("left" + color, null, color, isBold(color), HorizontalAlignment.LEFT);
        }

        private XSSFCellStyle right(String color) {
            return style("right" + color, null, color, isBold(color), HorizontalAlignment.RIGHT);
        }

        private XSSFCellStyle red() {
            return style("red", null, RED, true, HorizontalAlignment.CENTER);
        }

        private XSSFCellStyle redRight() {
            return style("redRight", null, RED, true, HorizontalAlignment.RIGHT);
        }

        private XSSFCellStyle monthStyle() {
            return style("month", monthly ? "D9E1F2" : "E2EFDA", "000000", true, HorizontalAlignment.CENTER);
        }

        private XSSFCellStyle style(String key, String bg, String fontColor, boolean bold, HorizontalAlignment align) {
            return styles.computeIfAbsent(key, k -> {
                XSSFCellStyle s = plain(11, fontColor);
                s.getFont().setBold(bold);
                s.setAlignment(align);
                s.setWrapText(true);
                if (bg != null) {
                    s.setFillForegroundColor(color(bg));
                    s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
                }
                XSSFColor line = color(monthly ? "B4C6E7" : "C6E0B4");
                s.setBorderTop(BorderStyle.THIN);
                s.setBorderBottom(BorderStyle.THIN);
                s.setBorderLeft(BorderStyle.THIN);
                s.setBorderRight(BorderStyle.THIN);
                s.setTopBorderColor(line);
                s.setBottomBorderColor(line);
                s.setLeftBorderColor(line);
                s.setRightBorderColor(line);
                return s;
            });
        }

        private XSSFCellStyle plain(int size, String fontColor) {
            XSSFFont font = wb.createFont();
            font.setFontName("微软雅黑");
            font.setFontHeightInPoints((short) size);
            font.setColor(color(fontColor));
            font.setBold(size > 11);
            XSSFCellStyle s = wb.createCellStyle();
            s.setFont(font);
            s.setVerticalAlignment(VerticalAlignment.CENTER);
            return s;
        }

        private XSSFColor color(String rgb) {
            int v = Integer.parseInt(rgb, 16);
            return new XSSFColor(new byte[]{(byte) (v >> 16), (byte) (v >> 8), (byte) v}, null);
        }
    }
}
