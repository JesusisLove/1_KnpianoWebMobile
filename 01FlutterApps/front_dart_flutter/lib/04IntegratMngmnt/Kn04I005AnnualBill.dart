// [年度账单明细] 2026-11-28
// 每个学生一张卡片，卡片里每个科目一张表（行名、1~12月、合计）。
// 统计和显示字符串都由后端（Kn04I005AnnualBillService）组装，本页面只负责画表格。
import 'package:flutter/material.dart';
import 'package:flutter/cupertino.dart';
import 'dart:convert';
import 'package:http/http.dart' as http;
import '../ApiConfig/KnApiConfig.dart';
import '../CommonProcess/customUI/KnAppBar.dart';
import '../CommonProcess/customUI/KnLoadingIndicator.dart';
import '../Constants.dart';
import '../theme/theme_extensions.dart';

class Kn04I005AnnualBillRow {
  final String rowName;
  final bool highlight; // true：红色加粗（预支付行）
  final List<String> cells; // 1~12月，下标0=1月
  final String total;

  Kn04I005AnnualBillRow.fromJson(Map<String, dynamic> json)
      : rowName = json['rowName'] ?? '',
        highlight = json['highlight'] ?? false,
        cells = List<String>.from(json['cells'] ?? []),
        total = json['total'] ?? '';
}

class Kn04I005AnnualBillSubject {
  final String subjectName;
  final int payStyle; // 0：课时结算 1：按月支付
  final List<Kn04I005AnnualBillRow> rows;
  int monthlyIndex = 0; // 按月支付的表在画面上的顺序（0开始），用于蓝、橙交替

  Kn04I005AnnualBillSubject.fromJson(Map<String, dynamic> json)
      : subjectName = json['subjectName'] ?? '',
        payStyle = json['payStyle'] ?? 0,
        rows = (json['rows'] as List<dynamic>? ?? [])
            .map((e) => Kn04I005AnnualBillRow.fromJson(e))
            .toList();
}

class Kn04I005AnnualBillStu {
  final String stuName;
  final List<Kn04I005AnnualBillSubject> subjects;

  Kn04I005AnnualBillStu.fromJson(Map<String, dynamic> json)
      : stuName = json['stuName'] ?? '',
        subjects = (json['subjects'] as List<dynamic>? ?? [])
            .map((e) => Kn04I005AnnualBillSubject.fromJson(e))
            .toList();
}

class Kn04I005AnnualBill extends StatefulWidget {
  const Kn04I005AnnualBill({
    super.key,
    required this.knBgColor,
    required this.knFontColor,
    required this.pagePath,
  });

  final Color knBgColor;
  final Color knFontColor;
  final String pagePath;

  @override
  // ignore: library_private_types_in_public_api
  _Kn04I005AnnualBillState createState() => _Kn04I005AnnualBillState();
}

class _Kn04I005AnnualBillState extends State<Kn04I005AnnualBill> {
  static const double _nameColWidth = 64;
  static const double _cellWidth = 64;
  static const double _totalColWidth = 88;
  static const double _cellHeight = 32;

  // 表的主题色（与Web端相同）：按月支付蓝、橙交替，课时结算绿色。[0]=表头底色 [1]=隔行浅色底 [2]=格线
  static const List<Color> _themeBlue = [
    Color(0xFF4472C4),
    Color(0xFFD9E1F2),
    Color(0xFFB4C6E7)
  ];
  static const List<Color> _themeOrange = [
    Color(0xFFED7D31),
    Color(0xFFFBE4D5),
    Color(0xFFF8CBAD)
  ];
  static const List<Color> _themeGreen = [
    Color(0xFF00A84F),
    Color(0xFFE2EFDA),
    Color(0xFFC6E0B4)
  ];

  int selectedYear = DateTime.now().year;
  List<int> years = Constants.generateYearList(); // 使用统一的年度列表生成方法
  List<Kn04I005AnnualBillStu> billData = [];
  bool isLoading = true;
  final String titleName = '年度账单明细';
  late String pagePath;

  @override
  void initState() {
    super.initState();
    pagePath = '${widget.pagePath} >> $titleName';
    loadData();
  }

  // 取得所选年度的数据 - /mb_kn_annual_bill/{year}
  Future<void> loadData() async {
    setState(() {
      isLoading = true;
    });
    try {
      final String apiUrl =
          '${KnConfig.apiBaseUrl}${Constants.intergAnnualBill}/$selectedYear';
      final response = await http.get(Uri.parse(apiUrl));
      if (response.statusCode == 200) {
        final decodedBody = utf8.decode(response.bodyBytes);
        List<dynamic> jsonData = json.decode(decodedBody);
        final data =
            jsonData.map((e) => Kn04I005AnnualBillStu.fromJson(e)).toList();
        // 只数按月支付的表，按出现顺序编号
        int monthlyCount = 0;
        for (final stu in data) {
          for (final sub in stu.subjects) {
            if (sub.payStyle == 1) sub.monthlyIndex = monthlyCount++;
          }
        }
        setState(() {
          billData = data;
          isLoading = false;
        });
      } else {
        throw Exception('Failed to load annual bill: ${response.statusCode}');
      }
    } catch (e) {
      print('Error loading annual bill: $e');
      setState(() {
        billData = [];
        isLoading = false;
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: KnAppBar(
        title: titleName,
        subtitle: pagePath,
        context: context,
        appBarBackgroundColor: widget.knBgColor,
        titleColor: Color.fromARGB(
            widget.knFontColor.alpha,
            widget.knFontColor.red - 20,
            widget.knFontColor.green - 20,
            widget.knFontColor.blue - 20),
        subtitleBackgroundColor: Color.fromARGB(
            widget.knBgColor.alpha,
            (widget.knBgColor.red * 0.6).round(),
            (widget.knBgColor.green * 0.6).round(),
            (widget.knBgColor.blue * 0.6).round()),
        subtitleTextColor: Colors.white,
        addInvisibleRightButton: false,
        leftBalanceCount: 0,
        currentNavIndex: 3,
        titleFontSize: 20.0,
        subtitleFontSize: 12.0,
      ),
      body: Column(
        children: [
          _buildFilterSection(),
          Expanded(
            child: isLoading
                ? Center(child: KnLoadingIndicator(color: widget.knBgColor))
                : billData.isEmpty
                    ? const Center(child: Text('该年度没有账单数据'))
                    : ListView.builder(
                        padding: const EdgeInsets.all(8),
                        itemCount: billData.length,
                        itemBuilder: (context, index) =>
                            _buildStudentCard(billData[index]),
                      ),
          ),
        ],
      ),
    );
  }

  Widget _buildFilterSection() {
    return Container(
      padding: const EdgeInsets.all(16.0),
      decoration: BoxDecoration(
        color: Colors.grey[50],
        border: Border(bottom: BorderSide(color: Colors.grey[300]!)),
      ),
      child: GestureDetector(
        onTap: () => _showYearPicker(context),
        child: Container(
          width: double.infinity,
          padding: const EdgeInsets.symmetric(vertical: 12, horizontal: 8),
          decoration: BoxDecoration(
            color: widget.knBgColor.withOpacity(0.1),
            borderRadius: BorderRadius.circular(8),
            border: Border.all(color: widget.knBgColor.withOpacity(0.3)),
          ),
          child: Column(
            children: [
              Text('统计年度',
                  style: TextStyle(
                      fontSize: 12,
                      color: Colors.grey[600],
                      fontWeight: FontWeight.w500)),
              const SizedBox(height: 4),
              Text('$selectedYear年',
                  style: TextStyle(
                      fontSize: 16,
                      fontWeight: FontWeight.bold,
                      color: widget.knBgColor)),
            ],
          ),
        ),
      ),
    );
  }

  // 学生卡片
  Widget _buildStudentCard(Kn04I005AnnualBillStu stu) {
    return Card(
      margin: const EdgeInsets.symmetric(vertical: 6),
      child: Padding(
        padding: const EdgeInsets.all(12),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(stu.stuName,
                style: TextStyle(
                    fontSize: 16,
                    fontWeight: FontWeight.bold,
                    color: widget.knBgColor)),
            for (final sub in stu.subjects) _buildSubjectTable(sub),
          ],
        ),
      ),
    );
  }

  // 科目表：左边行名列固定，右边1~12月和合计横向滚动
  Widget _buildSubjectTable(Kn04I005AnnualBillSubject sub) {
    final String payStyleName = sub.payStyle == 1 ? '按月支付' : '课时结算';
    final List<Color> theme = sub.payStyle == 1
        ? (sub.monthlyIndex % 2 == 0 ? _themeBlue : _themeOrange)
        : _themeGreen;
    const headerStyle = TextStyle(
        fontSize: 12, fontWeight: FontWeight.bold, color: Colors.white);

    return Padding(
      padding: const EdgeInsets.only(top: 8),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text('${sub.subjectName}（$payStyleName）',
              style:
                  const TextStyle(fontSize: 14, fontWeight: FontWeight.w600)),
          const SizedBox(height: 4),
          Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              // 固定的行名列
              Column(
                children: [
                  _cell('', _nameColWidth, headerStyle,
                      bg: theme[0], border: theme[2]),
                  for (int i = 0; i < sub.rows.length; i++)
                    _cell(sub.rows[i].rowName, _nameColWidth,
                        _rowStyle(sub.rows[i]),
                        bg: _rowBg(i, theme),
                        border: theme[2],
                        alignLeft: true),
                ],
              ),
              // 横向滚动部分
              Expanded(
                child: SingleChildScrollView(
                  scrollDirection: Axis.horizontal,
                  child: Column(
                    children: [
                      Row(children: [
                        for (int m = 1; m <= 12; m++)
                          _cell('$m月', _cellWidth, headerStyle,
                              bg: theme[0], border: theme[2]),
                        _cell('合计', _totalColWidth, headerStyle,
                            bg: theme[0], border: theme[2]),
                      ]),
                      for (int i = 0; i < sub.rows.length; i++)
                        Row(children: [
                          for (final c in sub.rows[i].cells)
                            _cell(c, _cellWidth, _rowStyle(sub.rows[i]),
                                bg: _rowBg(i, theme), border: theme[2]),
                          _cell(sub.rows[i].total, _totalColWidth,
                              _rowStyle(sub.rows[i]),
                              bg: _rowBg(i, theme), border: theme[2]),
                        ]),
                    ],
                  ),
                ),
              ),
            ],
          ),
        ],
      ),
    );
  }

  // 各行文字颜色（与Web端相同）：计划课蓝、加时课/零碎课粉红、课结算绿、预支付粉色加粗、坏账红
  TextStyle _rowStyle(Kn04I005AnnualBillRow row) {
    Color color;
    switch (row.rowName) {
      case '计划课':
        color = const Color(0xFF0070C0);
        break;
      case '课结算':
        color = const Color(0xFF00A84F);
        break;
      case '坏账':
        color = Colors.red;
        break;
      default: // 加时课、零碎课、预支付
        color = const Color(0xFFFF3399);
    }
    return TextStyle(
        fontSize: 12,
        color: color,
        fontWeight: row.highlight ? FontWeight.bold : FontWeight.normal);
  }

  // 隔行浅色底：第1、3…行浅色，第2、4…行白色
  Color? _rowBg(int index, List<Color> theme) {
    return index % 2 == 0 ? theme[1] : null;
  }

  Widget _cell(String text, double width, TextStyle style,
      {Color? bg, required Color border, bool alignLeft = false}) {
    return Container(
      width: width,
      height: _cellHeight,
      padding: const EdgeInsets.symmetric(horizontal: 4),
      alignment: alignLeft ? Alignment.centerLeft : Alignment.center,
      decoration: BoxDecoration(
        color: bg,
        border: Border.all(color: border, width: 0.5),
      ),
      child: FittedBox(
        fit: BoxFit.scaleDown,
        child: Text(text, style: style),
      ),
    );
  }

  void _showYearPicker(BuildContext context) {
    int tempSelectedIndex = years.indexOf(selectedYear);
    showCupertinoModalPopup(
      context: context,
      builder: (_) => StatefulBuilder(
        builder: (context, setPickerState) => Container(
          height: 350,
          color: Colors.white,
          child: Column(
            children: [
              Container(
                height: 50,
                padding: const EdgeInsets.symmetric(horizontal: 16),
                decoration: BoxDecoration(color: widget.knBgColor),
                child: Row(
                  mainAxisAlignment: MainAxisAlignment.spaceBetween,
                  children: [
                    CupertinoButton(
                      onPressed: () => Navigator.of(context).pop(),
                      padding: EdgeInsets.zero,
                      child: Text('取消',
                          style: KnPickerTextStyle.pickerButton(context,
                              color: Colors.white)),
                    ),
                    Text('选择年度',
                        style: KnPickerTextStyle.pickerTitle(context,
                            color: Colors.white)),
                    CupertinoButton(
                      onPressed: () {
                        Navigator.of(context).pop();
                        setState(() {
                          selectedYear = years[tempSelectedIndex];
                        });
                        loadData();
                      },
                      padding: EdgeInsets.zero,
                      child: Text('确定',
                          style: KnPickerTextStyle.pickerButton(context,
                              color: Colors.white)),
                    ),
                  ],
                ),
              ),
              Expanded(
                child: CupertinoPicker(
                  backgroundColor: Colors.white,
                  itemExtent: 40,
                  scrollController: FixedExtentScrollController(
                      initialItem: tempSelectedIndex),
                  children: years
                      .asMap()
                      .entries
                      .map((entry) => Center(
                          child: Text('${entry.value}年',
                              style: entry.key == tempSelectedIndex
                                  ? KnPickerTextStyle.pickerItemSelected(
                                      context,
                                      color: context
                                          .getModuleColor('summary')
                                          .primary)
                                  : KnPickerTextStyle.pickerItem(context,
                                      color: context
                                          .getModuleColor('summary')
                                          .primary))))
                      .toList(),
                  onSelectedItemChanged: (int index) {
                    setPickerState(() {
                      tempSelectedIndex = index;
                    });
                  },
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
