// ignore_for_file: library_private_types_in_public_api

import 'package:flutter/material.dart';
import 'package:flutter/cupertino.dart';
import 'package:http/http.dart' as http;
import 'dart:convert';
import 'package:intl/intl.dart';

import '../ApiConfig/KnApiConfig.dart';
import '../CommonProcess/CommonMethod.dart';
import '../CommonProcess/customUI/KnDialog.dart';
import '../CommonProcess/customUI/KnLoadingIndicator.dart';
import '../CommonProcess/KnMsg.dart';
import '../Constants.dart';
import 'Kn02F004AdvcLsnFeePayPerLsnBean.dart';

// ignore: must_be_immutable
class Kn02F004AdvcLsnFeePayPerLsnPage extends StatefulWidget {
  final String stuId;
  final String stuName;
  final Color knBgColor;
  final Color knFontColor;
  late String pagePath;
  final int selectedYear;

  Kn02F004AdvcLsnFeePayPerLsnPage({
    super.key,
    required this.stuId,
    required this.stuName,
    required this.knBgColor,
    required this.knFontColor,
    required this.pagePath,
    required this.selectedYear,
  });

  @override
  _Kn02F004AdvcLsnFeePayPerLsnPageState createState() =>
      _Kn02F004AdvcLsnFeePayPerLsnPageState();
}

class _Kn02F004AdvcLsnFeePayPerLsnPageState
    extends State<Kn02F004AdvcLsnFeePayPerLsnPage> {
  late int selectedYear;
  int selectedMonth = DateTime.now().month;
  // 科目列表（该生所有按课时交费的科目）
  List<Kn02F004AdvcLsnFeePayPerLsnBean> subjectList = [];
  // 选中的科目
  Kn02F004AdvcLsnFeePayPerLsnBean? selectedSubject;
  // SP返回的排课预览Bean列表（服务器端遍历候选日期后返回的N条记录）
  List<Kn02F004AdvcLsnFeePayPerLsnBean> serverScheduleBeans = [];
  // 排课日期预览列表
  List<Map<String, dynamic>> schedulePreviewList = [];
  // 银行列表
  List<Map<String, dynamic>> bankList = [];
  late List<int> years;
  String? selectedBank;
  DateTime selectedPayDate = DateTime.now(); // 2026-12-23 预支付入账日期
  String titleName = "的按课时预支付";
  bool _isLoading = false;
  bool _hasSchedule = false;
  String? _subjectLoadError; // 科目列表加载失败时的错误信息

  // 双向联动：课时数和金额
  // 2026-12-22 按课时预支付改善（勾选式）：课时以半节为单位，由 int 改为 double
  double lessonCount = 4;
  double amount = 0;
  final TextEditingController _lessonCountController =
      TextEditingController(text: '4');
  final TextEditingController _amountController = TextEditingController();
  String? amountError;
  String? lessonCountError; // 2026-12-22 按课时预支付改善（勾选式）：课时无效时的红字

  List<int> months = List.generate(12, (index) => index + 1);
  // 2026-12-17 按课时预支付改善（勾选式）：推算排课日期时的检索年月（「＋」取下一节课时用）
  String _searchedYearMonth = '';
  // bool _isAddingRow = false;
  // 2026-12-18 按课时预支付改善（勾选式）「＋」的规则纠正：检索时的预支付课时，和事先取好的下一节未来新课（「＋」的可用判断要用它当天的单价）
  double _searchedLessonCount = 0;
  Kn02F004AdvcLsnFeePayPerLsnBean? _nextNewBean;
  int _nextNewRequestNo = 0;
  static const double controlHeight = 40.0;

  @override
  void initState() {
    super.initState();
    selectedYear = widget.selectedYear;
    years = Constants.generateYearList();
    Future.wait([fetchBankList(), fetchSubjectList()]).catchError((e) {
      print('初期化加载错误: $e');
      return <void>[];
    });
  }

  @override
  void dispose() {
    _lessonCountController.dispose();
    _amountController.dispose();
    super.dispose();
  }

  // 获取银行列表
  Future<void> fetchBankList() async {
    final String apiGetBnkUrl =
        '${KnConfig.apiBaseUrl}${Constants.stuBankList}/${widget.stuId}';
    final response = await http.get(Uri.parse(apiGetBnkUrl));
    if (response.statusCode == 200) {
      final decodedBody = utf8.decode(response.bodyBytes);
      List<dynamic> data = json.decode(decodedBody);
      setState(() {
        bankList = data
            .map((item) => {
                  'bankId': item['bankId'],
                  'bankName': item['bankName'],
                })
            .toList();
      });
    } else {
      print('Failed to load bank list');
    }
  }

  // 获取该生的按课时交费科目列表
  Future<void> fetchSubjectList() async {
    final String apiUrl =
        '${KnConfig.apiBaseUrl}${Constants.apiAdvcLsnFeePayPerLsnSubjects}/${widget.stuId}';
    try {
      final response = await http.get(Uri.parse(apiUrl));
      if (response.statusCode == 200) {
        final decodedBody = utf8.decode(response.bodyBytes);
        List<dynamic> data = json.decode(decodedBody);
        setState(() {
          subjectList = data
              .map((json) => Kn02F004AdvcLsnFeePayPerLsnBean.fromJson(json))
              .toList();
          _subjectLoadError = null;
        });
      } else {
        setState(() {
          _subjectLoadError = '科目列表加载失败(HTTP ${response.statusCode})';
        });
      }
    } catch (e) {
      setState(() {
        _subjectLoadError = '科目列表加载失败: $e';
      });
    }
  }

  // 获取按课时交费科目的排课日期推算信息（服务器端遍历候选日期，返回N条记录）
  Future<void> fetchScheduleInfo() async {
    if (selectedSubject == null) return;

    final String yearMonth =
        '$selectedYear-${selectedMonth.toString().padLeft(2, '0')}';
    // 2026-12-17 按课时预支付改善（勾选式）：记下检索年月，「＋」取下一节课时用同一个条件
    _searchedYearMonth = yearMonth;
    _searchedLessonCount = lessonCount;
    final String apiUrl =
        '${KnConfig.apiBaseUrl}${Constants.apiAdvcLsnFeePayPerLsnInfo}/${widget.stuId}/$yearMonth'
        '?lessonCount=$lessonCount'
        '&subjectId=${selectedSubject!.subjectId}'
        '&subjectSubId=${selectedSubject!.subjectSubId}';
    final responseFeeDetails = await http.get(Uri.parse(apiUrl));
    if (responseFeeDetails.statusCode == 200) {
      final decodedBody = utf8.decode(responseFeeDetails.bodyBytes);
      List<dynamic> jsonList = json.decode(decodedBody);
      setState(() {
        serverScheduleBeans = jsonList
            .map((json) => Kn02F004AdvcLsnFeePayPerLsnBean.fromJson(json))
            .toList();
        // 直接使用服务器返回的N条记录构建预览列表
        if (serverScheduleBeans.isNotEmpty) {
          _hasSchedule = true;
          schedulePreviewList = [];
          for (var bean in serverScheduleBeans) {
            try {
              // 2026-12-20 按课时预支付改善（勾选式）：「已过期」红字按画面显示的日期判断（有调课日期时用调课日期）
              DateTime date =
                  DateFormat('yyyy-MM-dd HH:mm').parse(bean.showDate);
              // schedulePreviewList.add({
              // 2026-12-17 按课时预支付改善（勾选式）：每行的内容改由 _toPreviewItem 生成（「＋」追加的行也共用）
              schedulePreviewList.add(_toPreviewItem(bean, date));
              /*
              schedulePreviewList.add({
                'no': bean.sequenceNo ?? (schedulePreviewList.length + 1),
                'subjectName': bean.subjectName,
                'subjectSubName': bean.subjectSubName,
                'subjectPrice': bean.subjectPrice,
                // 2026-11-16 BUG-20261116 按课时预支付每节课按自己的排课日期所在的档案钢琴级别价格区间取子科目和单价：每节课的子科目、课时分钟按自己的排课日期取，执行时要原样传回
                'subjectSubId': bean.subjectSubId,
                'minutesPerLsn': bean.minutesPerLsn,
                'schedualDate': bean.schedualDate,
                'isPast': date.isBefore(DateTime.now()),
                'processingMode': bean.processingMode ?? 'A',
                'existingLessonId': bean.existingLessonId,  // B/C模式需要
                'existingFeeId': bean.existingFeeId,        // C模式需要
              });
              */
            } catch (e) {
              print('日期解析错误: ${bean.schedualDate}');
            }
          }
          if (schedulePreviewList.isEmpty) {
            _hasSchedule = false;
          }
          // 2026-12-17 按课时预支付改善（勾选式）：初始勾选
          _initChecks();
        } else {
          _hasSchedule = false;
          schedulePreviewList = [];
        }
      });
      // 2026-12-18 按课时预支付改善（勾选式）：事先取好下一节未来的新课
      if (schedulePreviewList.isNotEmpty) {
        await _loadNextNewBean();
      }
    } else {
      throw Exception('Failed to load schedule info');
    }
  }

  /* 2026-12-17 按课时预支付改善（勾选式） 新增开始 */
  // 预览列表一行的内容
  Map<String, dynamic> _toPreviewItem(
      Kn02F004AdvcLsnFeePayPerLsnBean bean, DateTime date) {
    return {
      'no': bean.sequenceNo ?? (schedulePreviewList.length + 1),
      'subjectName': bean.subjectName,
      'subjectSubName': bean.subjectSubName,
      'subjectPrice': bean.subjectPrice,
      'subjectSubId': bean.subjectSubId,
      'minutesPerLsn': bean.minutesPerLsn,
      'schedualDate': bean.schedualDate, // 执行时传回的计划排课日期（单价、课费月份按它计算）
      'showDate': bean.showDate, // 2026-12-20 按课时预支付改善（勾选式）：画面显示用的日期
      'isPast': date.isBefore(DateTime.now()),
      'processingMode': bean.processingMode ?? 'A',
      'existingLessonId': bean.existingLessonId, // B/C模式需要
      'existingFeeId': bean.existingFeeId, // C模式需要
      'lsnCount': bean.lsnCount, // 节数（零碎课按实际时长折算）
      'actualFee': bean.actualFee, // 实际金额
      'memo': bean.memo ?? '', // 课程备注
      'checked': false, // 是否本次支付对象
      'added': false, // 是否用「＋」追加的行
      'over': false, // 2026-12-18 按课时预支付改善（勾选式）：是否「超出节数没勾的既存课」
    };
  }

  // 初始勾选：从最早的行开始按日期顺序勾，勾到累计节数达到「预支付课时」为止；
  // 有备注的行不勾；勾上会超过预支付课时的行及其后的行不勾
  void _initChecks() {
    double cum = 0;
    bool stopped = false;
    for (var item in schedulePreviewList) {
      if ((item['memo'] as String).isNotEmpty) {
        item['checked'] = false;
        continue;
      }
      double cnt = item['lsnCount'] as double;
      // if (!stopped && cum + cnt <= lessonCount + 0.0001) {
      // 2026-12-18 按课时预支付改善（勾选式）：误差范围和「= 0」的判断、存储过程统一为 0.01
      if (!stopped && cum + cnt <= lessonCount + 0.01) {
        item['checked'] = true;
        cum += cnt;
      } else {
        item['checked'] = false;
        stopped = true;
        // 2026-12-18 按课时预支付改善（勾选式）：做上标记「超出节数没勾的既存课」，有这样的行时「＋」不可用
        item['over'] = true;
      }
    }
  }

  String _formatCount(double n) {
    double r = (n * 100).round() / 100;
    return r == r.roundToDouble() ? r.toStringAsFixed(0) : r.toString();
  }

  // 勾选累计金额（按「分」计算）
  int get _checkedFeeCents => schedulePreviewList
      .where((e) => e['checked'] == true)
      .fold<int>(0, (sum, e) => sum + ((e['actualFee'] as double) * 100).round());

  // 勾选累计节数
  double get _checkedCount => schedulePreviewList
      .where((e) => e['checked'] == true)
      .fold<double>(0, (sum, e) => sum + (e['lsnCount'] as double));

  // 余额（分）= 预支付金额 − 勾选累计金额
  int get _balanceCents =>
      ((double.tryParse(_amountController.text) ?? 0) * 100).round() -
      _checkedFeeCents;

  // 剩余预支付课时 = 预支付课时 − 勾选累计节数（0.01 以内的误差视为 0，例：15÷45 的小数相加不会正好等于 1）
  double get _remainCount {
    double r = lessonCount - _checkedCount;
    return r.abs() < 0.01 ? 0 : r;
  }

  bool get _hasAddedRow => schedulePreviewList.any((e) => e['added'] == true);

  // 「课费预支付」按钮：余额 = 0 并且 剩余预支付课时 = 0 时可用
  bool get _canExecute =>
      schedulePreviewList.isNotEmpty && _balanceCents == 0 && _remainCount == 0;

  // 2026-12-18 按课时预支付改善（勾选式）「＋」的规则纠正：以下三条都满足时「＋」可用
  //   ① 余额 > 0  ② 余额是课程单价（要追加的那节新课当天的单价）的整数倍  ③ 没有「超出节数没勾的既存课」
  bool get _canAddRow {
    final int nextPriceCents = ((_nextNewBean?.subjectPrice ?? 0) * 100).round();
    return _balanceCents > 0 &&
        nextPriceCents > 0 &&
        _balanceCents % nextPriceCents == 0 &&
        !schedulePreviewList.any((e) => e['over'] == true);
  }

  // 「＋」：取明细最后一行之后的下一节课，追加到明细最后（自动打勾）
  // 2026-12-18 按课时预支付改善（勾选式）「＋」的规则纠正：只追加未来的新课（模式 A）。
  // 原因：原来把「已出行数 + 1」当作预支付课时重新推算，取到的可能是已签未付等既存的课。
  Future<void> _addNextRow() async {
    final bean = _nextNewBean;
    if (bean == null) return;
    final date = DateFormat('yyyy-MM-dd HH:mm').parse(bean.schedualDate);
    setState(() {
      final item = _toPreviewItem(bean, date);
      item['checked'] = true;
      item['added'] = true;
      schedulePreviewList.add(item);
    });
    await _loadNextNewBean();
  }

  // 2026-12-18 按课时预支付改善（勾选式） 新增：取下一节未来的新课（明细里新课的行数 + 1），记到 _nextNewBean
  Future<void> _loadNextNewBean() async {
    if (selectedSubject == null) return;
    final int newCount =
        schedulePreviewList.where((e) => e['processingMode'] == 'A').length + 1;
    final int requestNo = ++_nextNewRequestNo;
    setState(() {
      _nextNewBean = null;
    });
    final String apiUrl =
        '${KnConfig.apiBaseUrl}${Constants.apiAdvcLsnFeePayPerLsnInfo}/${widget.stuId}/$_searchedYearMonth'
        '?lessonCount=$_searchedLessonCount'
        '&newCount=$newCount'
        '&subjectId=${selectedSubject!.subjectId}'
        '&subjectSubId=${selectedSubject!.subjectSubId}';
    try {
      final response = await http.get(Uri.parse(apiUrl));
      if (response.statusCode != 200) {
        throw Exception('Failed to load next lesson');
      }
      List<dynamic> jsonList = json.decode(utf8.decode(response.bodyBytes));
      // 连续点「＋」「－」时，只采用最后一次的结果
      if (!mounted || requestNo != _nextNewRequestNo) return;
      final newBeans = jsonList
          .map((json) => Kn02F004AdvcLsnFeePayPerLsnBean.fromJson(json))
          .where((b) => b.processingMode == 'A')
          .toList();
      setState(() {
        _nextNewBean = newBeans.length == newCount ? newBeans.last : null;
      });
    } catch (e) {
      if (mounted && requestNo == _nextNewRequestNo) {
        KnDialog.showInfo(context, widget.knBgColor, widget.knFontColor,
            KnMsg.i.titleError, '取得下一节课失败：$e');
      }
    }
  }

  // 「－」：删掉最后一行用「＋」追加的课
  void _removeLastAddedRow() {
    int idx = schedulePreviewList.lastIndexWhere((e) => e['added'] == true);
    if (idx >= 0) {
      setState(() {
        schedulePreviewList.removeAt(idx);
      });
      // 2026-12-18 按课时预支付改善（勾选式）：删掉一行后，下一节新课要重新取
      _loadNextNewBean();
    }
  }
  /* 2026-12-17 按课时预支付改善（勾选式） 新增结束 */

  // 科目选择变更
  void _onSubjectChanged(Kn02F004AdvcLsnFeePayPerLsnBean? subject) {
    setState(() {
      selectedSubject = subject;
      schedulePreviewList = [];
      _hasSchedule = false;
      if (subject != null) {
        // 更新金额联动
        _updateAmountFromLessonCount();
      } else {
        _amountController.text = '';
        amount = 0;
        amountError = null;
      }
    });
  }

  // 课时数变更 → 自动计算金额
  // 2026-12-22 按课时预支付改善（勾选式）：课时以半节为单位，无效时显示红字，金额不变（原来是 1～52 的整数，超出时自动按 1 或 52 计算）
  void _onLessonCountChanged(String value) {
    setState(() {
      lessonCount = double.tryParse(value) ?? 0;
      _checkLessonCount();
      _updateAmountFromLessonCount();
    });
  }

  // 2026-12-22 按课时预支付改善（勾选式） 新增：预支付课时是否有效（0.5 的整数倍，0.5～52）
  bool get _isValidLessonCount =>
      lessonCount >= 0.5 && lessonCount <= 52 && (lessonCount * 2) % 1 == 0;

  // 2026-12-22 按课时预支付改善（勾选式） 新增：检查预支付课时，无效时显示红字
  void _checkLessonCount() {
    lessonCountError = _isValidLessonCount ? null : '课时必须是0.5的整数倍（0.5～52）';
  }

  // 金额变更 → 自动计算课时数
  void _onAmountChanged(String value) {
    double amt = double.tryParse(value) ?? 0;
    if (selectedSubject == null || selectedSubject!.subjectPrice <= 0) return;
    double unitPrice = selectedSubject!.subjectPrice;
    setState(() {
      amount = amt;
      if (amt > 0) {
        // 2026-12-22 按课时预支付改善（勾选式）：课时以半节为单位，金额必须是半节金额的整数倍（原来必须是单价的整数倍）。
        // 金额换成「分」再判断，避免小数误差；「金额 × 2 能被单价整除」就是「金额能被半节金额整除」
        final int doubleCents = (amt * 100).round() * 2;
        final int priceCents = (unitPrice * 100).round();
        if (doubleCents % priceCents != 0) {
          amountError = '金额必须是半节金额(¥${_formatCount(unitPrice / 2)})的整数倍';
        } else {
          amountError = null;
          lessonCount = doubleCents / priceCents / 2;
          _lessonCountController.text = _formatCount(lessonCount);
          _checkLessonCount();
        }
      } else {
        amountError = null;
      }
    });
  }

  void _updateAmountFromLessonCount() {
    // 2026-12-22 按课时预支付改善（勾选式）：课时无效时金额不变；半节金额可能带小数，不四舍五入成整数
    if (selectedSubject != null &&
        selectedSubject!.subjectPrice > 0 &&
        _isValidLessonCount) {
      amount = lessonCount * selectedSubject!.subjectPrice;
      _amountController.text = _formatCount(amount);
      amountError = null;
    }
  }

  // 点击「推算排课日期」
  Future<void> _onSearchPressed() async {
    if (selectedSubject == null) {
      KnDialog.showInfo(context, widget.knBgColor, widget.knFontColor,
          KnMsg.i.titleError, '请选择科目。');
      return;
    }
    if (lessonCount < 0.5) {
      KnDialog.showInfo(context, widget.knBgColor, widget.knFontColor,
          KnMsg.i.titleError, '预支付课时数必须大于0。');
      return;
    }
    setState(() {
      _isLoading = true;
    });
    try {
      await fetchScheduleInfo();
    } catch (e) {
      if (mounted) {
        KnDialog.showInfo(context, widget.knBgColor, widget.knFontColor,
            KnMsg.i.titleError, '获取排课信息失败：$e');
      }
    } finally {
      setState(() {
        _isLoading = false;
      });
    }
  }

  // 显示年份选择器
  void _showYearPicker() {
    int tempSelectedIndex = years.indexOf(selectedYear);
    showModalBottomSheet(
      context: context,
      builder: (BuildContext context) {
        return StatefulBuilder(
          builder: (context, setPickerState) => Container(
            height: 250,
            decoration: BoxDecoration(
              color: Colors.blue[50],
              borderRadius: BorderRadius.circular(10),
            ),
            child: Column(
              children: [
                Container(
                  height: controlHeight,
                  decoration: BoxDecoration(
                    color: Colors.blue[100],
                    borderRadius:
                        const BorderRadius.vertical(top: Radius.circular(10)),
                  ),
                  child: const Center(
                    child: Text(
                      '选择年份',
                      style: TextStyle(
                          fontWeight: FontWeight.bold, color: Colors.blue),
                    ),
                  ),
                ),
                Expanded(
                  child: CupertinoPicker(
                    itemExtent: 32.0,
                    scrollController: FixedExtentScrollController(
                        initialItem: tempSelectedIndex),
                    onSelectedItemChanged: (int index) {
                      setPickerState(() {
                        tempSelectedIndex = index;
                      });
                      setState(() {
                        selectedYear = years[index];
                      });
                    },
                    children: years.asMap().entries
                        .map((entry) => Center(
                            child: Text(entry.value.toString(),
                                style: TextStyle(
                                    color: Colors.blue,
                                    fontWeight: entry.key == tempSelectedIndex
                                        ? FontWeight.bold
                                        : FontWeight.normal))))
                        .toList(),
                  ),
                ),
              ],
            ),
          ),
        );
      },
    );
  }

  // 显示月份选择器
  void _showMonthPicker() {
    int tempSelectedIndex = months.indexOf(selectedMonth);
    showModalBottomSheet(
      context: context,
      builder: (BuildContext context) {
        return StatefulBuilder(
          builder: (context, setPickerState) => Container(
            height: 250,
            decoration: BoxDecoration(
              color: Colors.blue[50],
              borderRadius: BorderRadius.circular(10),
            ),
            child: Column(
              children: [
                Container(
                  height: 40,
                  decoration: BoxDecoration(
                    color: Colors.blue[100],
                    borderRadius:
                        const BorderRadius.vertical(top: Radius.circular(10)),
                  ),
                  child: const Center(
                    child: Text(
                      '选择月份',
                      style: TextStyle(
                          fontWeight: FontWeight.bold, color: Colors.blue),
                    ),
                  ),
                ),
                Expanded(
                  child: CupertinoPicker(
                    itemExtent: 32.0,
                    scrollController: FixedExtentScrollController(
                        initialItem: tempSelectedIndex),
                    onSelectedItemChanged: (int index) {
                      setPickerState(() {
                        tempSelectedIndex = index;
                      });
                      setState(() {
                        selectedMonth = months[index];
                      });
                    },
                    children: months.asMap().entries
                        .map((entry) => Center(
                            child: Text(entry.value.toString().padLeft(2, '0'),
                                style: TextStyle(
                                    color: Colors.blue,
                                    fontWeight: entry.key == tempSelectedIndex
                                        ? FontWeight.bold
                                        : FontWeight.normal))))
                        .toList(),
                  ),
                ),
              ],
            ),
          ),
        );
      },
    );
  }

  // 2026-12-23 预支付入账日期 新增：选择入账日期（去年 1 月 1 日～今天）
  Future<void> _selectPayDate() async {
    final DateTime now = DateTime.now();
    final DateTime? picked = await showDatePicker(
      context: context,
      initialDate: selectedPayDate,
      firstDate: DateTime(now.year - 1, 1, 1),
      lastDate: now,
      initialEntryMode: DatePickerEntryMode.calendarOnly,
    );
    if (picked != null) {
      setState(() => selectedPayDate = picked);
    }
  }

  // 执行按课时预支付
  Future<void> executeAdvcLsnPayPerLesson() async {
    if (selectedSubject == null) {
      KnDialog.showInfo(context, widget.knBgColor, widget.knFontColor,
          KnMsg.i.titleError, '请选择科目。');
      return;
    }
    if (schedulePreviewList.isEmpty) {
      KnDialog.showInfo(context, widget.knBgColor, widget.knFontColor,
          KnMsg.i.titleError, '请先点击「推算排课日期」按钮。');
      return;
    }
    if (lessonCount < 0.5) {
      KnDialog.showInfo(context, widget.knBgColor, widget.knFontColor,
          KnMsg.i.titleError, '预支付课时数必须大于0。');
      return;
    }
    if (selectedBank == null) {
      KnDialog.showInfo(context, widget.knBgColor, widget.knFontColor,
          KnMsg.i.titleError, '请选择要存入的银行。');
      return;
    }

    // 构建请求数据：发送完整的 Preview 结果列表给 Execution SP
    // SP 直接按列表执行，不再重新计算
    var dataToSend = <Map<String, dynamic>>[];

    // 第一条记录包含基本信息（学生、科目、银行等）
    // 后续记录只包含排课信息（日期、模式、既存ID）
    // for (int i = 0; i < schedulePreviewList.length; i++) {
    //   var item = schedulePreviewList[i];
    // 2026-12-17 按课时预支付改善（勾选式）：只把打勾的行发送给后台，未打勾的行（对象外课程）不处理
    final checkedList =
        schedulePreviewList.where((e) => e['checked'] == true).toList();
    for (int i = 0; i < checkedList.length; i++) {
      var item = checkedList[i];
      var record = <String, dynamic>{
        'schedualDate': item['schedualDate'],
        'processingMode': item['processingMode'],
        'existingLessonId': item['existingLessonId'],
        'existingFeeId': item['existingFeeId'],
        // 2026-11-16 BUG-20261116 按课时预支付每节课按自己的排课日期所在的档案钢琴级别价格区间取子科目和单价：每条记录都带上这节课自己的子科目、单价、课时分钟
        // 原因：N 节课跨了档案钢琴级别价格区间时，各节课的子科目和单价不同，不能都用画面上选的那一个。
        'subjectSubId': item['subjectSubId'],
        'subjectSubName': item['subjectSubName'],
        'subjectPrice': item['subjectPrice'],
        'minutesPerLsn': item['minutesPerLsn'],
        // 2026-12-17 按课时预支付改善（勾选式）：这节课的实际金额（零碎课按实际时长折算），存储过程按它写支付记录
        'actualFee': item['actualFee'],
      };

      // 第一条记录添加基本信息
      if (i == 0) {
        record['stuId'] = widget.stuId;
        record['stuName'] = widget.stuName;
        record['subjectId'] = selectedSubject!.subjectId;
        // 2026-11-16 BUG-20261116 按课时预支付每节课按自己的排课日期所在的档案钢琴级别价格区间取子科目和单价：子科目、单价、课时分钟不再用画面上选的值覆盖第一条记录自己的值
        // （原因同上，第一条也要按自己的排课日期所在的档案钢琴级别价格区间）
        // record['subjectSubId'] = selectedSubject!.subjectSubId;
        record['subjectName'] = selectedSubject!.subjectName;
        // record['subjectSubName'] = selectedSubject!.subjectSubName;
        // record['classDuration'] = selectedSubject!.minutesPerLsn;
        record['classDuration'] = item['minutesPerLsn'];
        record['lessonType'] = 0;
        // record['subjectPrice'] = selectedSubject!.subjectPrice;
        // record['minutesPerLsn'] = selectedSubject!.minutesPerLsn;
        record['bankId'] = selectedBank!;
        record['payDate'] = DateFormat('yyyy-MM-dd').format(selectedPayDate);
        record['lessonCount'] = lessonCount;
      }

      dataToSend.add(record);
    }

    final String yearMonth =
        '$selectedYear-${selectedMonth.toString().padLeft(2, '0')}';

    // A类：显示进度对话框
    final dismiss = KnDialog.showLoading(
      context, widget.knBgColor, widget.knFontColor,
      KnMsg.i.loadingPerLessonFeePay,
    );

    final String apiUrl =
        '${KnConfig.apiBaseUrl}${Constants.apiExecuteAdvcLsnPayPerLsn}/${widget.stuId}/$yearMonth';
    try {
      final response = await http.post(
        Uri.parse(apiUrl),
        headers: {'Content-Type': 'application/json'},
        body: json.encode(dataToSend),
      );

      dismiss();
      if (response.statusCode == 200) {
        // D类：支付成功 SnackBar
        /* 2026-11-16 BUG-20261116 按课时预支付每节课按自己的排课日期所在的档案钢琴级别价格区间取子科目和单价 修正开始
           原因：N 节课跨了档案钢琴级别价格区间时，后端会附上多行的结果报告（含理由）。
                 SnackBar 几秒就消失、页面 2 秒后自动关闭，用户看不完，所以有报告时改用提示框，按「确定」后再关闭页面。
                 没有报告时（只有一行）仍按原来的方式显示。
        if (mounted) {
          KnDialog.showSnackBar(
            context,
            utf8.decode(response.bodyBytes),
            type: KnSnackType.info,
            bgColor: widget.knBgColor,
            duration: const Duration(seconds: 5),
          );
          Future.delayed(const Duration(seconds: 2), () {
            if (mounted) Navigator.of(context).pop(true);
          });
        }
        */
        final String resultMessage = utf8.decode(response.bodyBytes);
        if (mounted && resultMessage.contains('\n')) {
          KnDialog.showInfo(context, widget.knBgColor, widget.knFontColor,
              KnMsg.i.titleSubmitSuccess, resultMessage, onConfirm: () {
            if (mounted) Navigator.of(context).pop(true);
          });
        } else if (mounted) {
          KnDialog.showSnackBar(
            context,
            resultMessage,
            type: KnSnackType.info,
            bgColor: widget.knBgColor,
            duration: const Duration(seconds: 5),
          );
          Future.delayed(const Duration(seconds: 2), () {
            if (mounted) Navigator.of(context).pop(true);
          });
        }
        /* 2026-11-16 BUG-20261116 按课时预支付每节课按自己的排课日期所在的档案钢琴级别价格区间取子科目和单价 修正结束 */
      } else {
        // C类：错误提示
        if (mounted) {
          KnDialog.showInfo(context, widget.knBgColor, widget.knFontColor,
              KnMsg.i.titleError, utf8.decode(response.bodyBytes));
        }
      }
    } catch (e) {
      dismiss();
      if (mounted) {
        KnDialog.showInfo(context, widget.knBgColor, widget.knFontColor,
            KnMsg.i.titleError, '网络错误：$e');
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    return Dialog(
      insetPadding: const EdgeInsets.symmetric(horizontal: 16, vertical: 40),
      clipBehavior: Clip.antiAlias,
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(12)),
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 500),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            // 标题栏
            Container(
              padding: const EdgeInsets.symmetric(horizontal: 16.0, vertical: 12.0),
              color: widget.knBgColor,
              child: Row(
                children: [
                  Expanded(
                    child: Text(
                      widget.stuName + titleName,
                      style: const TextStyle(
                        color: Colors.white,
                        fontSize: 18.0,
                        fontWeight: FontWeight.bold,
                      ),
                    ),
                  ),
                  GestureDetector(
                    onTap: () => Navigator.of(context).pop(),
                    child: const Icon(Icons.close, color: Colors.white),
                  ),
                ],
              ),
            ),
            // 内容区
            Flexible(
              child: _isLoading
                  ? Padding(
                      padding: const EdgeInsets.all(32.0),
                      child: Center(
                          child: KnLoadingIndicator(color: widget.knBgColor)),
                    )
                  : SingleChildScrollView(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.stretch,
                        children: [
                          // 操作指导小贴士
                          Container(
                            margin: const EdgeInsets.fromLTRB(12, 10, 12, 4),
                            padding: const EdgeInsets.all(8.0),
                            decoration: BoxDecoration(
                              color: Colors.blue[50],
                              border: Border.all(color: Colors.blue),
                              borderRadius: BorderRadius.circular(8.0),
                            ),
                            child: const Column(
                              crossAxisAlignment: CrossAxisAlignment.start,
                              children: [
                                Text(
                                  '按课时预支付操作说明:',
                                  style: TextStyle(
                                    fontWeight: FontWeight.bold,
                                    fontSize: 13.0,
                                    color: Colors.blue,
                                  ),
                                ),
                                SizedBox(height: 3),
                                Text('①选择科目，系统自动显示课时单价。',
                                    style: TextStyle(fontSize: 12)),
                                Text('②输入预支付金额或课时数（两者自动联动）。',
                                    style: TextStyle(fontSize: 12)),
                                Text('③指定开始年月，点击【推算排课日期】。',
                                    style: TextStyle(fontSize: 12)),
                                Text('④确认排课预览后，选择入账日期和银行，点击【按课时预支付】。',
                                    style: TextStyle(fontSize: 12)),
                                Text('※每节课单独创建课程和费用记录，费用=课时单价。',
                                    style: TextStyle(fontSize: 12)),
                              ],
                            ),
                          ),

                          // 年月选择器
                          Padding(
                            padding: const EdgeInsets.fromLTRB(12, 6, 12, 4),
                            child: Row(
                              children: [
                                const Text('年月 ',
                                    style: TextStyle(
                                        fontWeight: FontWeight.bold,
                                        fontSize: 14,
                                        color: Colors.blue)),
                                GestureDetector(
                                  onTap: _showYearPicker,
                                  child: Container(
                                    height: controlHeight,
                                    padding: const EdgeInsets.symmetric(
                                        horizontal: 10, vertical: 5),
                                    decoration: BoxDecoration(
                                      border: Border.all(color: Colors.blue),
                                      borderRadius: BorderRadius.circular(10),
                                      color: Colors.blue[50],
                                    ),
                                    child: Row(
                                      mainAxisSize: MainAxisSize.min,
                                      children: [
                                        Text('$selectedYear年',
                                            style: const TextStyle(
                                                color: Colors.blue)),
                                        const Icon(Icons.arrow_drop_down,
                                            color: Colors.blue, size: 20),
                                      ],
                                    ),
                                  ),
                                ),
                                const SizedBox(width: 8),
                                GestureDetector(
                                  onTap: _showMonthPicker,
                                  child: Container(
                                    height: controlHeight,
                                    padding: const EdgeInsets.symmetric(
                                        horizontal: 10, vertical: 5),
                                    decoration: BoxDecoration(
                                      border: Border.all(color: Colors.blue),
                                      borderRadius: BorderRadius.circular(10),
                                      color: Colors.blue[50],
                                    ),
                                    child: Row(
                                      mainAxisSize: MainAxisSize.min,
                                      children: [
                                        Text(
                                            '${selectedMonth.toString().padLeft(2, '0')}月',
                                            style: const TextStyle(
                                                color: Colors.blue)),
                                        const Icon(Icons.arrow_drop_down,
                                            color: Colors.blue, size: 20),
                                      ],
                                    ),
                                  ),
                                ),
                              ],
                            ),
                          ),

                          // 科目选择器
                          Padding(
                            padding: const EdgeInsets.fromLTRB(12, 4, 12, 4),
                            child: Column(
                              crossAxisAlignment: CrossAxisAlignment.start,
                              children: [
                                const Text('科目',
                                    style: TextStyle(
                                        fontWeight: FontWeight.bold,
                                        fontSize: 14,
                                        color: Colors.blue)),
                                const SizedBox(height: 4),
                                if (_subjectLoadError != null)
                                  Container(
                                    height: controlHeight,
                                    padding: const EdgeInsets.symmetric(
                                        horizontal: 10),
                                    decoration: BoxDecoration(
                                      border: Border.all(color: Colors.red),
                                      borderRadius: BorderRadius.circular(10),
                                      color: Colors.red[50],
                                    ),
                                    alignment: Alignment.centerLeft,
                                    child: Text(_subjectLoadError!,
                                        style: const TextStyle(
                                            color: Colors.red, fontSize: 13)),
                                  )
                                else if (subjectList.isEmpty)
                                  Container(
                                    height: controlHeight,
                                    padding: const EdgeInsets.symmetric(
                                        horizontal: 10),
                                    decoration: BoxDecoration(
                                      border:
                                          Border.all(color: Colors.orange),
                                      borderRadius: BorderRadius.circular(10),
                                      color: Colors.orange[50],
                                    ),
                                    alignment: Alignment.centerLeft,
                                    child: const Text('该生没有按课时交费的科目',
                                        style: TextStyle(
                                            color: Colors.orange,
                                            fontSize: 13)),
                                  )
                                else
                                  Container(
                                    height: controlHeight,
                                    padding: const EdgeInsets.symmetric(
                                        horizontal: 10),
                                    decoration: BoxDecoration(
                                      border: Border.all(color: Colors.blue),
                                      borderRadius: BorderRadius.circular(10),
                                      color: Colors.blue[50],
                                    ),
                                    child: DropdownButton<String>(
                                      value: selectedSubject != null
                                          ? '${selectedSubject!.subjectId}_${selectedSubject!.subjectSubId}'
                                          : null,
                                      items: subjectList
                                          .map((subj) =>
                                              DropdownMenuItem<String>(
                                                value:
                                                    '${subj.subjectId}_${subj.subjectSubId}',
                                                child: Text(
                                                    '${subj.subjectName} - ${subj.subjectSubName}',
                                                    style: const TextStyle(
                                                        color: Colors.blue)),
                                              ))
                                          .toList(),
                                      onChanged: (value) {
                                        if (value != null) {
                                          var parts = value.split('_');
                                          var subj = subjectList.firstWhere(
                                              (s) =>
                                                  s.subjectId == parts[0] &&
                                                  s.subjectSubId == parts[1]);
                                          _onSubjectChanged(subj);
                                        } else {
                                          _onSubjectChanged(null);
                                        }
                                      },
                                      hint: const Text('请选择科目',
                                          style:
                                              TextStyle(color: Colors.blue)),
                                      isExpanded: true,
                                      underline: const SizedBox(),
                                      icon: const Icon(Icons.arrow_drop_down,
                                          color: Colors.blue),
                                    ),
                                  ),
                              ],
                            ),
                          ),

                          // 课时单价显示
                          if (selectedSubject != null)
                            Padding(
                              padding:
                                  const EdgeInsets.fromLTRB(12, 4, 12, 4),
                              child: Row(
                                children: [
                                  const Text('课时单价: ',
                                      style: TextStyle(
                                          fontWeight: FontWeight.bold,
                                          fontSize: 14,
                                          color: Colors.blue)),
                                  Container(
                                    padding: const EdgeInsets.symmetric(
                                        horizontal: 12, vertical: 6),
                                    decoration: BoxDecoration(
                                      color: Colors.blue[50],
                                      border: Border.all(color: Colors.blue),
                                      borderRadius: BorderRadius.circular(8),
                                    ),
                                    child: Text(
                                      '¥${selectedSubject!.subjectPrice.toStringAsFixed(0)}/节',
                                      style: const TextStyle(
                                        fontSize: 18,
                                        fontWeight: FontWeight.bold,
                                        color: Colors.blue,
                                      ),
                                    ),
                                  ),
                                  const SizedBox(width: 12),
                                  Text(
                                    '${selectedSubject!.minutesPerLsn}分钟/节',
                                    style: TextStyle(
                                        fontSize: 14,
                                        color: Colors.grey[600]),
                                  ),
                                ],
                              ),
                            ),

                          // 双向联动输入（金额 ↔ 课时数）
                          if (selectedSubject != null)
                            Container(
                              margin:
                                  const EdgeInsets.fromLTRB(12, 6, 12, 4),
                              padding: const EdgeInsets.all(12.0),
                              decoration: BoxDecoration(
                                color: Colors.blue[50],
                                border:
                                    Border.all(color: Colors.blue, width: 2),
                                borderRadius: BorderRadius.circular(10),
                              ),
                              child: Column(
                                crossAxisAlignment: CrossAxisAlignment.start,
                                children: [
                                  Row(
                                    children: [
                                      // 预支付金额
                                      Expanded(
                                        child: Column(
                                          crossAxisAlignment:
                                              CrossAxisAlignment.start,
                                          children: [
                                            const Text('预支付金额',
                                                style: TextStyle(
                                                    fontSize: 13,
                                                    fontWeight: FontWeight.bold,
                                                    color: Colors.blue)),
                                            const SizedBox(height: 4),
                                            Row(
                                              children: [
                                                SizedBox(
                                                  width: 100,
                                                  height: 36,
                                                  child: TextField(
                                                    controller:
                                                        _amountController,
                                                    keyboardType:
                                                        const TextInputType
                                                            .numberWithOptions(
                                                            decimal: true),
                                                    textAlign:
                                                        TextAlign.center,
                                                    style: const TextStyle(
                                                        fontWeight:
                                                            FontWeight.bold,
                                                        fontSize: 16),
                                                    decoration:
                                                        InputDecoration(
                                                      contentPadding:
                                                          const EdgeInsets
                                                              .symmetric(
                                                              horizontal: 4,
                                                              vertical: 2),
                                                      border: OutlineInputBorder(
                                                        borderRadius:
                                                            BorderRadius
                                                                .circular(6),
                                                      ),
                                                    ),
                                                    onChanged:
                                                        _onAmountChanged,
                                                  ),
                                                ),
                                                const Text(' 元',
                                                    style: TextStyle(
                                                        fontSize: 14)),
                                              ],
                                            ),
                                          ],
                                        ),
                                      ),
                                      // ↔ 箭头
                                      const Padding(
                                        padding: EdgeInsets.symmetric(
                                            horizontal: 8),
                                        child: Text('↔',
                                            style: TextStyle(
                                                fontSize: 24,
                                                fontWeight: FontWeight.bold,
                                                color: Colors.blue)),
                                      ),
                                      // 预支付课时
                                      Expanded(
                                        child: Column(
                                          crossAxisAlignment:
                                              CrossAxisAlignment.start,
                                          children: [
                                            const Text('预支付课时',
                                                style: TextStyle(
                                                    fontSize: 13,
                                                    fontWeight: FontWeight.bold,
                                                    color: Colors.blue)),
                                            const SizedBox(height: 4),
                                            Row(
                                              children: [
                                                SizedBox(
                                                  width: 70,
                                                  height: 36,
                                                  child: TextField(
                                                    controller:
                                                        _lessonCountController,
                                                    keyboardType:
                                                        const TextInputType
                                                            .numberWithOptions(
                                                            decimal: true),
                                                    textAlign:
                                                        TextAlign.center,
                                                    style: const TextStyle(
                                                        fontWeight:
                                                            FontWeight.bold,
                                                        fontSize: 16),
                                                    decoration:
                                                        InputDecoration(
                                                      contentPadding:
                                                          const EdgeInsets
                                                              .symmetric(
                                                              horizontal: 4,
                                                              vertical: 2),
                                                      border: OutlineInputBorder(
                                                        borderRadius:
                                                            BorderRadius
                                                                .circular(6),
                                                      ),
                                                    ),
                                                    onChanged:
                                                        _onLessonCountChanged,
                                                  ),
                                                ),
                                                const Text(' 节',
                                                    style: TextStyle(
                                                        fontSize: 14)),
                                              ],
                                            ),
                                          ],
                                        ),
                                      ),
                                    ],
                                  ),
                                  if (amountError != null)
                                    Padding(
                                      padding: const EdgeInsets.only(top: 4),
                                      child: Text(amountError!,
                                          style: const TextStyle(
                                              color: Colors.red,
                                              fontSize: 12)),
                                    ),
                                  if (lessonCountError != null)
                                    Padding(
                                      padding: const EdgeInsets.only(top: 4),
                                      child: Text(lessonCountError!,
                                          style: const TextStyle(
                                              color: Colors.red,
                                              fontSize: 12)),
                                    ),
                                  const Padding(
                                    padding: EdgeInsets.only(top: 4),
                                    child: Text('输入任一项，另一项自动计算。课时以半节（0.5节）为单位',
                                        style: TextStyle(
                                            fontSize: 11,
                                            color: Colors.grey)),
                                  ),
                                ],
                              ),
                            ),

                          // 推算排课日期按钮
                          Padding(
                            padding:
                                const EdgeInsets.fromLTRB(12, 4, 12, 4),
                            child: SizedBox(
                              width: double.infinity,
                              height: controlHeight,
                              child: ElevatedButton(
                                onPressed:
                                    selectedSubject != null &&
                                            _isValidLessonCount &&
                                            amountError == null
                                        ? _onSearchPressed
                                        : null,
                                style: ElevatedButton.styleFrom(
                                  backgroundColor: Colors.blue[500],
                                  disabledBackgroundColor: Colors.grey[300],
                                  shape: RoundedRectangleBorder(
                                    borderRadius: BorderRadius.circular(10),
                                  ),
                                ),
                                child: const Text(
                                  '推算排课日期',
                                  style: TextStyle(
                                      color: Colors.white, fontSize: 16),
                                ),
                              ),
                            ),
                          ),

                          // 排课日期预览列表
                          if (schedulePreviewList.isNotEmpty)
                            Container(
                              margin:
                                  const EdgeInsets.fromLTRB(12, 4, 12, 4),
                              decoration: BoxDecoration(
                                color: Colors.blue[50],
                                border: Border.all(
                                    color: Colors.blue, width: 2),
                                borderRadius: BorderRadius.circular(10),
                              ),
                              child: Column(
                                crossAxisAlignment: CrossAxisAlignment.start,
                                children: [
                                  Container(
                                    width: double.infinity,
                                    padding: const EdgeInsets.all(10),
                                    decoration: BoxDecoration(
                                      color: Colors.blue[700],
                                      borderRadius:
                                          const BorderRadius.vertical(
                                              top: Radius.circular(8)),
                                    ),
                                    child: const Text('排课日期预览',
                                        style: TextStyle(
                                            color: Colors.white,
                                            fontWeight: FontWeight.bold,
                                            fontSize: 16)),
                                  ),
                                  ListView.separated(
                                    shrinkWrap: true,
                                    physics:
                                        const NeverScrollableScrollPhysics(),
                                    itemCount: schedulePreviewList.length,
                                    separatorBuilder: (context, index) =>
                                        const Divider(height: 1),
                                    itemBuilder: (context, index) {
                                      var item = schedulePreviewList[index];
                                      bool isPast = item['isPast'] as bool;
                                      String mode =
                                          item['processingMode'] ?? 'A';
                                      String modeLabel;
                                      Color modeColor;
                                      switch (mode) {
                                        case 'A':
                                          modeLabel = '新建';
                                          modeColor = Colors.green;
                                          break;
                                        case 'B':
                                          modeLabel = '既存未签';
                                          modeColor = Colors.orange;
                                          break;
                                        case 'C':
                                          modeLabel = '已签未付';
                                          modeColor = Colors.purple;
                                          break;
                                        default:
                                          modeLabel = '新建';
                                          modeColor = Colors.green;
                                      }
                                      return ListTile(
                                        dense: true,
                                        // 2026-12-17 按课时预支付改善（勾选式）：每行加勾选框
                                        trailing: Checkbox(
                                          value: item['checked'] == true,
                                          onChanged: (v) {
                                            setState(() {
                                              item['checked'] = v == true;
                                              // 2026-12-18 按课时预支付改善（勾选式）：老师勾过的行去掉「超出节数没勾的既存课」标记
                                              if (v == true) {
                                                item['over'] = false;
                                              }
                                            });
                                          },
                                        ),
                                        leading: CircleAvatar(
                                          radius: 14,
                                          backgroundColor: Colors.blue,
                                          child: Text('${item['no']}',
                                              style: const TextStyle(
                                                  color: Colors.white,
                                                  fontSize: 12)),
                                        ),
                                        title: Row(
                                          children: [
                                            Text(
                                              '${item['subjectName']} ${item['subjectSubName']}',
                                              style: const TextStyle(
                                                  fontSize: 14),
                                            ),
                                            const SizedBox(width: 8),
                                            Container(
                                              padding:
                                                  const EdgeInsets.symmetric(
                                                      horizontal: 6,
                                                      vertical: 2),
                                              decoration: BoxDecoration(
                                                color: modeColor
                                                    .withOpacity(0.15),
                                                borderRadius:
                                                    BorderRadius.circular(4),
                                                border: Border.all(
                                                    color: modeColor,
                                                    width: 1),
                                              ),
                                              child: Text(
                                                modeLabel,
                                                style: TextStyle(
                                                  fontSize: 10,
                                                  fontWeight: FontWeight.bold,
                                                  color: modeColor,
                                                ),
                                              ),
                                            ),
                                          ],
                                        ),
                                        // 2026-12-17 按课时预支付改善（勾选式）：显示节数、实际金额、备注
                                        subtitle: Column(
                                          crossAxisAlignment:
                                              CrossAxisAlignment.start,
                                          children: [
                                            Text(
                                              '¥${(item['subjectPrice'] as double).toStringAsFixed(0)}  ${CommonMethod.getWeekday(item['showDate'])} ${item['showDate']}',
                                              style: TextStyle(
                                                color: isPast
                                                    ? Colors.red
                                                    : Colors.grey[600],
                                                fontSize: 13,
                                              ),
                                            ),
                                            Text(
                                              '${_formatCount(item['lsnCount'] as double)} 节  ¥${_formatCount(item['actualFee'] as double)}',
                                              style: TextStyle(
                                                  color: Colors.grey[700],
                                                  fontSize: 13),
                                            ),
                                            if ((item['memo'] as String)
                                                .isNotEmpty)
                                              Text(
                                                '备注：${item['memo']}',
                                                style: const TextStyle(
                                                    color: Colors.deepOrange,
                                                    fontSize: 13),
                                              ),
                                          ],
                                        ),
                                      );
                                    },
                                  ),
                                  // 合计行
                                  Container(
                                    width: double.infinity,
                                    padding: const EdgeInsets.all(10),
                                    decoration: BoxDecoration(
                                      color: Colors.blue[100],
                                      borderRadius:
                                          const BorderRadius.vertical(
                                              bottom: Radius.circular(8)),
                                    ),
                                    child: Text(
                                      // 2026-11-16 BUG-20261116 按课时预支付每节课按自己的排课日期所在的档案钢琴级别价格区间取子科目和单价：合计改为各节课单价相加（跨档案钢琴级别价格区间时单价不同）
                                      // '合计: ¥${(selectedSubject!.subjectPrice * lessonCount).toStringAsFixed(0)}  共 $lessonCount 节课',
                                      // 2026-12-17 按课时预支付改善（勾选式）：改为统计勾选的行，并显示余额、剩余预支付课时
                                      // '合计: ¥${schedulePreviewList.fold<double>(0, (sum, e) => sum + (e['subjectPrice'] as double)).toStringAsFixed(0)}  共 $lessonCount 节课',
                                      '合计: ¥${_formatCount(_checkedFeeCents / 100)}  余额: ¥${_formatCount(_balanceCents / 100)}\n'
                                      '共 ${_formatCount(_checkedCount)} 节课  剩余预支付课时: ${_formatCount(_remainCount)} 节',
                                      style: const TextStyle(
                                          fontWeight: FontWeight.bold,
                                          fontSize: 15,
                                          color: Colors.blue),
                                      textAlign: TextAlign.right,
                                    ),
                                  ),
                                  // 2026-12-17 按课时预支付改善（勾选式）：行数不够时追加下一节课（＋），删掉追加的行（－）
                                  Padding(
                                    padding: const EdgeInsets.all(8),
                                    child: Row(
                                      children: [
                                        OutlinedButton(
                                          // 「＋」：余额 > 0 时可用
                                          // 2026-12-18 按课时预支付改善（勾选式）：可用条件改为 _canAddRow
                                          onPressed:
                                              _canAddRow ? _addNextRow : null,
                                          child: const Text('＋'),
                                        ),
                                        const SizedBox(width: 8),
                                        OutlinedButton(
                                          // 「－」：有用「＋」追加的行时可用
                                          onPressed: _hasAddedRow
                                              ? _removeLastAddedRow
                                              : null,
                                          child: const Text('－'),
                                        ),
                                      ],
                                    ),
                                  ),
                                ],
                              ),
                            ),

                          // 无固定排课提示
                          if (selectedSubject != null &&
                              serverScheduleBeans.isEmpty &&
                              !_hasSchedule &&
                              schedulePreviewList.isEmpty)
                            Container(
                              margin:
                                  const EdgeInsets.fromLTRB(12, 4, 12, 4),
                              padding: const EdgeInsets.all(12.0),
                              decoration: BoxDecoration(
                                color: Colors.orange[50],
                                border: Border.all(color: Colors.orange),
                                borderRadius: BorderRadius.circular(8),
                              ),
                              child: const Text(
                                '该生该科目还没有固定的时间安排。',
                                style: TextStyle(
                                    color: Colors.orange, fontSize: 14),
                              ),
                            ),

                          // 2026-12-23 预支付入账日期：默认今天，可选去年 1 月 1 日～今天
                          Padding(
                            padding: const EdgeInsets.fromLTRB(12, 6, 12, 0),
                            child: InkWell(
                              onTap: _selectPayDate,
                              child: Container(
                                height: controlHeight,
                                padding:
                                    const EdgeInsets.symmetric(horizontal: 10),
                                decoration: BoxDecoration(
                                  border: Border.all(color: Colors.blue),
                                  borderRadius: BorderRadius.circular(10),
                                  color: Colors.blue[50],
                                ),
                                child: Row(
                                  mainAxisAlignment:
                                      MainAxisAlignment.spaceBetween,
                                  children: [
                                    Text(
                                      '入账日期: ${DateFormat('yyyy-MM-dd').format(selectedPayDate)}',
                                      style:
                                          const TextStyle(color: Colors.blue),
                                    ),
                                    const Icon(Icons.calendar_today,
                                        size: 18, color: Colors.blue),
                                  ],
                                ),
                              ),
                            ),
                          ),
                          // 银行选择 + 按课时预支付按钮
                          Padding(
                            padding:
                                const EdgeInsets.fromLTRB(12, 6, 12, 12),
                            child: Row(
                              children: [
                                Expanded(
                                  child: Container(
                                    height: controlHeight,
                                    padding: const EdgeInsets.symmetric(
                                        horizontal: 10),
                                    decoration: BoxDecoration(
                                      border: Border.all(color: Colors.blue),
                                      borderRadius:
                                          BorderRadius.circular(10),
                                      color: Colors.blue[50],
                                    ),
                                    child: DropdownButton<String>(
                                      value: selectedBank,
                                      items: bankList
                                          .map((bank) =>
                                              DropdownMenuItem<String>(
                                                value: bank['bankId'],
                                                child: Text(bank['bankName'],
                                                    style: const TextStyle(
                                                        color: Colors.blue)),
                                              ))
                                          .toList(),
                                      onChanged: (value) {
                                        setState(() {
                                          selectedBank = value;
                                        });
                                      },
                                      hint: const Text('请选择银行名称',
                                          style:
                                              TextStyle(color: Colors.blue)),
                                      isExpanded: true,
                                      underline: const SizedBox(),
                                      icon: const Icon(
                                          Icons.arrow_drop_down,
                                          color: Colors.blue),
                                    ),
                                  ),
                                ),
                                const SizedBox(width: 8.0),
                                ElevatedButton(
                                  // onPressed: executeAdvcLsnPayPerLesson,
                                  // 2026-12-17 按课时预支付改善（勾选式）：余额 = 0 并且 剩余预支付课时 = 0 时才可用
                                  onPressed: _canExecute
                                      ? executeAdvcLsnPayPerLesson
                                      : null,
                                  style: ElevatedButton.styleFrom(
                                    backgroundColor: Colors.blue[800],
                                    shape: RoundedRectangleBorder(
                                      borderRadius: BorderRadius.circular(10),
                                    ),
                                    minimumSize:
                                        const Size(120, controlHeight),
                                  ),
                                  child: const Text(
                                    '按课时预支付',
                                    style: TextStyle(color: Colors.white),
                                  ),
                                ),
                              ],
                            ),
                          ),
                        ],
                      ),
                    ),
            ),
          ],
        ),
      ),
    );
  }
}
