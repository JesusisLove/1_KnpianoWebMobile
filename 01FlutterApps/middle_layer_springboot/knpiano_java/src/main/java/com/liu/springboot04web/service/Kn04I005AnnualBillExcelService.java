package com.liu.springboot04web.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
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
 * 有两个版本：给家长、核对账目（老师用）。
 * 业务规则见：4_KNPianoDoc/2_KnPiano/1_设计文档/4_综合管理/年度账单明细功能/ 概要设计2.9、详细设计第11章
 */
@Service
public class Kn04I005AnnualBillExcelService {

    private static final String[] PARENT_HEADERS = {"月份", "上课日期（签到）", "课程种别", "支付金额", "支付日期"};
    private static final int[] PARENT_WIDTHS = {9, 28, 14, 16, 18};
    private static final String[] TEACHER_HEADERS = {"月份", "上课日期（签到）", "原计划日期", "课程种别", "节数",
                                                     "单价", "支付金额", "支付日期", "入账银行", "备注"};
    private static final int[] TEACHER_WIDTHS = {9, 28, 22, 12, 8, 10, 13, 14, 18, 36};

    private static final int HEADER_ROW = 3;        // 表头所在行（从0开始）
    private static final String RED = "C00000";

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
        BigDecimal count = BigDecimal.ZERO;                          // 已上课的节数
        BigDecimal notYet = BigDecimal.ZERO;                         // 已付未上课的节数
        Map<String, BigDecimal> countByType = new LinkedHashMap<>(); // 已上课的节数（按课程种别）

        void add(Sum s) {
            paid = paid.add(s.paid);
            unpaid = unpaid.add(s.unpaid);
            badDebt = badDebt.add(s.badDebt);
            count = count.add(s.count);
            notYet = notYet.add(s.notYet);
            s.countByType.forEach((k, v) -> countByType.merge(k, v, BigDecimal::add));
        }
    }

    public ExcelFile export(String year, String stuId, boolean forTeacher) throws IOException {
        List<Kn04I005AnnualBillDetailBean> list = dao.getLsnDetailList(year, stuId);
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
        private final int amountCol;        // 支付金额列，右边一列是支付日期
        private final Map<String, XSSFCellStyle> styles = new LinkedHashMap<>();
        private int rowNo = HEADER_ROW + 1;

        SheetWriter(XSSFWorkbook wb, String year, List<Kn04I005AnnualBillDetailBean> lsnList, boolean forTeacher) {
            this.wb = wb;
            this.year = year;
            this.lsnList = lsnList;
            this.forTeacher = forTeacher;
            this.monthly = lsnList.get(0).getPayStyle() == 1;
            this.colCount = forTeacher ? TEACHER_HEADERS.length : PARENT_HEADERS.length;
            this.amountCol = forTeacher ? 6 : 3;
            this.sheet = wb.createSheet(WorkbookUtil.createSafeSheetName(lsnList.get(0).getSubjectName()));
        }

        void write() {
            writeHeader();
            Sum total = new Sum();
            for (List<Kn04I005AnnualBillDetailBean> month
                    : groupBy(lsnList, Kn04I005AnnualBillDetailBean::getLsnMon).values()) {
                total.add(writeMonth(month));
            }
            writeTotal(total);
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
            if (forTeacher) {
                writeSumRow(monthName + "小计", sum, "F2F2F2");
            }
            return sum;
        }

        private void writeFee(List<Kn04I005AnnualBillDetailBean> fee, Sum sum) {
            int firstRow = rowNo;
            for (Kn04I005AnnualBillDetailBean b : fee) {
                writeLsn(b, sum);
            }
            writePayment(fee, sheet.getRow(firstRow), sum);
            merge(firstRow, rowNo - 1, amountCol, amountCol);
            merge(firstRow, rowNo - 1, amountCol + 1, amountCol + 1);
            if (forTeacher) {
                merge(firstRow, rowNo - 1, amountCol + 2, amountCol + 2);
            }
        }

        private void writeLsn(Kn04I005AnnualBillDetailBean b, Sum sum) {
            XSSFRow row = sheet.createRow(rowNo++);
            row.setHeightInPoints(20);
            for (int c = 0; c < colCount; c++) {
                text(row, c, "", body());
            }
            String type = typeName(b.getLessonType());
            boolean isPiece = b.getEmptyMonthFlg() == 0 && b.getLsnCount().compareTo(BigDecimal.ONE) < 0;
            text(row, 1, lsnDate(b), body());
            if (forTeacher) {
                text(row, 2, originalDate(b), body());
                text(row, 3, type, body());
                number(row, 4, b.getLsnCount().setScale(2, RoundingMode.HALF_UP), "General", body());
                money(row, 5, b.getSubjectPrice(), right());
                String remark = remark(b);
                text(row, 9, remark, left());
                if (remark.length() > 26) {
                    row.setHeightInPoints(36);      // 备注一行写不下（调课＋坏账理由等），留出两行的高度
                }
            } else {
                text(row, 2, isPiece ? type + "\n" + fmt(b.getLsnCount()) + " 节" : type, body());
                if (isPiece) {
                    row.setHeightInPoints(32);
                }
            }

            if (b.getEmptyMonthFlg() == 0 && b.getScanqrDate() == null) {
                sum.notYet = sum.notYet.add(b.getLsnCount());
            } else {
                sum.count = sum.count.add(b.getLsnCount());
                sum.countByType.merge(type, b.getLsnCount(), BigDecimal::add);
            }
        }

        // 一张课费单的支付金额、支付日期、入账银行
        private void writePayment(List<Kn04I005AnnualBillDetailBean> fee, XSSFRow row, Sum sum) {
            Kn04I005AnnualBillDetailBean first = fee.get(0);
            BigDecimal due = dueAmount(fee);
            if (first.getBadDebtFlg() == 1) {
                sum.badDebt = sum.badDebt.add(due);
                money(row, amountCol, due, redRight());
                text(row, amountCol + 1, forTeacher ? "坏账" : "未支付", red());
            } else if (first.getOwnFlg() == 1) {
                BigDecimal paid = first.getLsnPay() == null ? due : first.getLsnPay();
                sum.paid = sum.paid.add(paid);
                money(row, amountCol, paid, right());
                text(row, amountCol + 1, first.getPayDate(), body());
                if (forTeacher) {
                    text(row, amountCol + 2, first.getBankName(), body());
                }
            } else {
                sum.unpaid = sum.unpaid.add(due);
                money(row, amountCol, due, redRight());
                text(row, amountCol + 1, "未支付", red());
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

        // 每月小计、合计（老师用）：节数、已支付金额，右边写未支付和坏账
        private void writeSumRow(String label, Sum sum, String bg) {
            XSSFRow row = sheet.createRow(rowNo++);
            row.setHeightInPoints(20);
            XSSFCellStyle base = style("sum" + bg, bg, "000000", true, HorizontalAlignment.CENTER);
            XSSFCellStyle num = style("sumR" + bg, bg, "000000", true, HorizontalAlignment.RIGHT);
            XSSFCellStyle red = style("sumRed" + bg, bg, RED, true, HorizontalAlignment.LEFT);
            for (int c = 0; c < colCount; c++) {
                text(row, c, "", base);
            }
            text(row, 0, label, base);
            merge(row.getRowNum(), row.getRowNum(), 0, 3);
            number(row, 4, sum.count.add(sum.notYet).setScale(2, RoundingMode.HALF_UP), "General", base);
            money(row, amountCol, sum.paid, num);
            text(row, amountCol + 1, unpaidText(sum), red);
            merge(row.getRowNum(), row.getRowNum(), amountCol + 1, colCount - 1);
        }

        private void writeTotal(Sum total) {
            String bg = "D9D9D9";
            if (forTeacher) {
                writeSumRow("合计", total, bg);
                return;
            }
            XSSFRow row = sheet.createRow(rowNo++);
            row.setHeightInPoints(24);
            XSSFCellStyle base = style("sum" + bg, bg, "000000", true, HorizontalAlignment.CENTER);
            for (int c = 0; c < colCount; c++) {
                text(row, c, "", base);
            }
            text(row, 0, "合计　" + countText(total), base);
            merge(row.getRowNum(), row.getRowNum(), 0, amountCol - 1);
            money(row, amountCol, total.paid, style("sumR" + bg, bg, "000000", true, HorizontalAlignment.RIGHT));
            text(row, amountCol + 1, unpaidText(total), style("sumRed" + bg, bg, RED, true, HorizontalAlignment.CENTER));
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

        private String countText(Sum sum) {
            List<String> parts = new ArrayList<>();
            sum.countByType.forEach((type, cnt) -> parts.add(type + " " + fmt(cnt) + " 节"));
            if (sum.notYet.signum() > 0) {
                parts.add("未上课 " + fmt(sum.notYet) + " 节");
            }
            return String.join("　", parts);
        }

        private String typeName(int lessonType) {
            switch (lessonType) {
                case 1:  return "月计划";
                case 2:  return "月加课";
                default: return "课时支付";
            }
        }

        // 签到日期就是实际上课日期；还没签到的写计划日期，并注明未上课
        private String lsnDate(Kn04I005AnnualBillDetailBean b) {
            if (b.getEmptyMonthFlg() == 1) {
                return "本月没有课";
            }
            if (b.getScanqrDate() != null) {
                return dateText(b.getScanqrDate());
            }
            return dateText(b.getLsnAdjustedDate() != null ? b.getLsnAdjustedDate() : b.getSchedualDate()) + " 未上课";
        }

        private String originalDate(Kn04I005AnnualBillDetailBean b) {
            if (b.getOriginalSchedualDate() != null) {
                return dateText(b.getOriginalSchedualDate());
            }
            return b.getLsnAdjustedDate() != null ? dateText(b.getSchedualDate()) : "";
        }

        private String remark(Kn04I005AnnualBillDetailBean b) {
            List<String> parts = new ArrayList<>();
            if (b.getExtraToScheFlg() == 1) {
                parts.add("加课换正课");
            } else if (b.getLsnAdjustedDate() != null) {
                parts.add("调课From " + dateText(b.getSchedualDate()));
            }
            if (b.getBadDebtFlg() == 1 && b.getBadDebtMemo() != null && !b.getBadDebtMemo().isEmpty()) {
                parts.add("坏账理由：" + b.getBadDebtMemo());
            }
            return String.join("，", parts);
        }

        // 2026-12-14 17:00 → 2026/12/14（一）17:00
        private String dateText(String date) {
            LocalDate d = LocalDate.parse(date.substring(0, 10));
            return d.format(DateTimeFormatter.ofPattern("yyyy/MM/dd"))
                    + "（" + "一二三四五六日".charAt(d.getDayOfWeek().getValue() - 1) + "）" + date.substring(11);
        }

        private String fmt(BigDecimal v) {
            return v.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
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
            print.setLandscape(forTeacher);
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

        private XSSFCellStyle body() {
            return style("body", null, "000000", false, HorizontalAlignment.CENTER);
        }

        private XSSFCellStyle left() {
            return style("left", null, "000000", false, HorizontalAlignment.LEFT);
        }

        private XSSFCellStyle right() {
            return style("right", null, "000000", false, HorizontalAlignment.RIGHT);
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
