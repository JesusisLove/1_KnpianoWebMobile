// ignore_for_file: library_private_types_in_public_api, file_names

import 'dart:convert';

import 'package:fl_chart/fl_chart.dart';
import 'package:flutter/material.dart';
import 'package:http/http.dart' as http;

import '../../ApiConfig/KnApiConfig.dart';
import '../../CommonProcess/customUI/KnAppBar.dart';
import '../../CommonProcess/customUI/KnLoadingIndicator.dart';
import '../../Constants.dart';
import 'Kn05S003SubjectEdabnBean.dart';
import 'kn05S003SubEda_add_edit.dart';

/// 子科目历史价格画面
/// 显示指定科目下各子科目每年的标准价格：折线图、价格表（每行可勾选）。
/// 当前年度和未来年度的价格可以点击修改，过去年度只能查看。
// ignore: must_be_immutable
class Kn05S003SubEdaPriceHistory extends StatefulWidget {
  final String subjectId;
  final String subjectName;
  final Color knBgColor;
  final Color knFontColor;
  late String pagePath;

  Kn05S003SubEdaPriceHistory({
    super.key,
    required this.subjectId,
    required this.subjectName,
    required this.knBgColor,
    required this.knFontColor,
    required this.pagePath,
  });

  @override
  _Kn05S003SubEdaPriceHistoryState createState() =>
      _Kn05S003SubEdaPriceHistoryState();
}

/// 一个子科目（一条线）
class _SubEdaLine {
  final String subjectSubId;
  String name; // 年度最大那条的名称
  int nameYear;
  final Map<int, double> prices = {}; // 年度 → 价格
  final Map<int, Kn05S003SubjectEdabnBean> beans = {}; // 年度 → 记录（点价格进编辑画面用）
  late Color color;

  _SubEdaLine(this.subjectSubId, this.name, this.nameYear);
}

class _Kn05S003SubEdaPriceHistoryState
    extends State<Kn05S003SubEdaPriceHistory> {
  final String titleName = "子科目历史价格";
  late String subtitle;

  // 线的颜色（按子科目的顺序循环使用）：选肉眼容易分开、白底上看得清的颜色（与 Web 相同）
  static const List<Color> _lineColors = [
    Color(0xFFE6194B),
    Color(0xFF4363D8),
    Color(0xFF3CB44B),
    Color(0xFFF58231),
    Color(0xFF911EB4),
    Color(0xFF0AA1C4),
    Color(0xFFF032E6),
    Color(0xFF9A6324),
    Color(0xFF000075),
    Color(0xFF808000),
    Color(0xFF469990),
    Color(0xFF800000),
    Color(0xFF808080),
    Color(0xFFFF7F7F),
  ];

  bool _isLoading = true;
  String? _errorMessage;
  List<int> _years = []; // 全部年度（升序）
  List<_SubEdaLine> _lines = []; // 按 API 返回的顺序
  final Set<String> _selected = {}; // 勾选中的子科目（画面刚打开时全部不勾）
  double _maxY = 20; // 纵轴最高值：全部价格的最高价往上取整到 10，不跟着勾选变
  // 当前年度：当前年度和未来年度的价格可以点，点了进入子科目编辑画面；过去年度只能查看
  final int _currentYear = DateTime.now().year;

  @override
  void initState() {
    super.initState();
    _fetchPriceHistory();
  }

  // 取得指定科目的所有年度子科目记录
  Future<void> _fetchPriceHistory() async {
    try {
      final String apiUrl =
          '${KnConfig.apiBaseUrl}${Constants.subjectEdaPriceHistory}/${widget.subjectId}';
      final response = await http.get(Uri.parse(apiUrl));

      if (response.statusCode == 200) {
        final decodedBody = utf8.decode(response.bodyBytes);
        List<dynamic> listJson = json.decode(decodedBody);
        List<Kn05S003SubjectEdabnBean> list = listJson
            .map((json) => Kn05S003SubjectEdabnBean.fromJson(json))
            .toList();
        _buildData(list);
        setState(() {
          _isLoading = false;
        });
      } else {
        throw Exception('Failed to load price history');
      }
    } catch (e) {
      setState(() {
        _isLoading = false;
        _errorMessage = '子科目历史价格取得失败：$e';
      });
    }
  }

  // 画面端加工：全部年度、按子科目编号分组、线名取年度最大那条的名称
  void _buildData(List<Kn05S003SubjectEdabnBean> list) {
    final Set<int> yearSet = {};
    final Map<String, _SubEdaLine> index = {};
    final List<_SubEdaLine> lines = [];

    for (final r in list) {
      final int? year = r.subjectYear;
      if (year == null) continue;
      yearSet.add(year);

      _SubEdaLine? line = index[r.subjectSubId];
      if (line == null) {
        line = _SubEdaLine(r.subjectSubId, r.subjectSubName, year);
        index[r.subjectSubId] = line;
        lines.add(line);
      }
      line.prices[year] = r.subjectPrice;
      line.beans[year] = r;
      if (year >= line.nameYear) {
        line.name = r.subjectSubName;
        line.nameYear = year;
      }
    }

    for (int i = 0; i < lines.length; i++) {
      lines[i].color = _lineColors[i % _lineColors.length];
    }

    double maxPrice = 20;
    for (final r in list) {
      if (r.subjectPrice > maxPrice) maxPrice = r.subjectPrice;
    }

    _years = yearSet.toList()..sort();
    _lines = lines;
    _maxY = (maxPrice / 10).ceil() * 10.0;
    // 编辑保存后重新读取时，保留用户勾过的子科目（已不存在的去掉）
    _selected.removeWhere((id) => !index.containsKey(id));
  }

  @override
  Widget build(BuildContext context) {
    subtitle = "${widget.pagePath} >> $titleName（${widget.subjectName}）";
    return Scaffold(
      appBar: KnAppBar(
        title: titleName,
        subtitle: subtitle,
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
        titleFontSize: 20.0,
        subtitleFontSize: 12.0,
        addInvisibleRightButton: false,
        currentNavIndex: 2,
      ),
      body: _buildBody(),
    );
  }

  Widget _buildBody() {
    if (_isLoading) {
      return Center(child: KnLoadingIndicator(color: widget.knBgColor));
    }
    if (_errorMessage != null) {
      return Center(
        child: Padding(
          padding: const EdgeInsets.all(20),
          child:
              Text(_errorMessage!, style: const TextStyle(color: Colors.red)),
        ),
      );
    }
    if (_lines.isEmpty) {
      return const Center(
        child: Text('该科目还没有子科目价格记录',
            style: TextStyle(fontSize: 16, fontWeight: FontWeight.bold)),
      );
    }

    return SingleChildScrollView(
      padding: const EdgeInsets.all(12),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          _buildSectionTitle('年度价格变化'),
          SizedBox(height: 300, child: _buildChart()),
          const SizedBox(height: 16),
          _buildSectionTitle('价格表'),
          _buildPriceTable(),
        ],
      ),
    );
  }

  Widget _buildSectionTitle(String text) {
    return Padding(
      padding: const EdgeInsets.only(bottom: 8),
      child: Text(text,
          style: TextStyle(
              fontSize: 16,
              fontWeight: FontWeight.bold,
              color: widget.knBgColor)),
    );
  }

  // 点全选：现在全部勾着就全部取消，否则全部勾上
  void _toggleAll() {
    setState(() {
      if (_selected.length == _lines.length) {
        _selected.clear();
      } else {
        _selected.addAll(_lines.map((l) => l.subjectSubId));
      }
    });
  }

  void _toggleLine(String subjectSubId) {
    setState(() {
      if (_selected.contains(subjectSubId)) {
        _selected.remove(subjectSubId);
      } else {
        _selected.add(subjectSubId);
      }
    });
  }

  // 点当前年度、未来年度的价格：进入子科目编辑画面；保存回来后重新读取（勾选状态保留）
  void _openEdit(Kn05S003SubjectEdabnBean bean) {
    Navigator.push<bool>(
      context,
      MaterialPageRoute(
        builder: (context) => SubjectEdaAddEdit(
          subjectEda: bean,
          showMode: '編集',
          knBgColor: widget.knBgColor,
          knFontColor: widget.knFontColor,
          pagePath: subtitle,
          fromPriceHistory: true,
        ),
      ),
    ).then((value) {
      if (value == true) {
        _fetchPriceHistory();
      }
    });
  }

  // 折线图：只画勾选中的子科目；中间没有记录的年度断开线（与 Web 相同）。全部不勾时只剩坐标轴和表格线
  Widget _buildChart() {
    final List<_SubEdaLine> shown =
        _lines.where((l) => _selected.contains(l.subjectSubId)).toList();

    final List<LineChartBarData> bars = shown.map((line) {
      // 从该线第一个有记录的年度到最后一个，中间缺的年度放 nullSpot，线在那里断开
      final List<int> ys =
          _years.where((y) => line.prices.containsKey(y)).toList();
      final List<FlSpot> spots = _years
          .where((y) => y >= ys.first && y <= ys.last)
          .map((y) => line.prices.containsKey(y)
              ? FlSpot(y.toDouble(), line.prices[y]!)
              : FlSpot.nullSpot)
          .toList();
      return LineChartBarData(
        spots: spots,
        color: line.color,
        barWidth: 3,
        isCurved: false,
        dotData: const FlDotData(show: true),
      );
    }).toList();

    // fl_chart 在一条线都没有时整张图（含网格）都不画。
    // 全部不勾时放一条看不见的占位线，让坐标轴和网格照样显示。
    if (bars.isEmpty) {
      bars.add(LineChartBarData(
        spots: [
          FlSpot(_years.first.toDouble(), 20),
          FlSpot(_years.last.toDouble(), 20),
        ],
        color: Colors.transparent,
        barWidth: 0,
        dotData: const FlDotData(show: false),
      ));
    }

    // 横轴照 Web：从最早年度到最新年度，竖线落在年度上。
    // 只有一个年度时左右相同画不出来，两边各留半年。
    final bool oneYear = _years.length == 1;
    final double minX = oneYear ? _years.first - 0.5 : _years.first.toDouble();
    final double maxX = oneYear ? _years.last + 0.5 : _years.last.toDouble();

    final Widget chart = LineChart(
      LineChartData(
        lineBarsData: bars,
        minX: minX,
        maxX: maxX,
        minY: 20, // 纵轴从 20 起
        maxY: _maxY,
        gridData: const FlGridData(verticalInterval: 1, horizontalInterval: 10),
        titlesData: FlTitlesData(
          show: true,
          bottomTitles: AxisTitles(
            sideTitles: SideTitles(
              showTitles: true,
              interval: 1,
              reservedSize: _bottomReserved,
              getTitlesWidget: (double value, TitleMeta meta) {
                // 只显示整数年度
                if (value != value.roundToDouble()) {
                  return const SizedBox.shrink();
                }
                return Padding(
                  padding: const EdgeInsets.only(top: 8.0),
                  child: Text('${value.toInt()}'),
                );
              },
            ),
          ),
          leftTitles: const AxisTitles(
            sideTitles: SideTitles(
                showTitles: true, reservedSize: _leftReserved, interval: 10),
          ),
          topTitles: const AxisTitles(
            sideTitles: SideTitles(showTitles: false),
          ),
          // 右侧不显示刻度，只留出位置给线尾的价格
          rightTitles: AxisTitles(
            sideTitles: SideTitles(
              showTitles: true,
              reservedSize: _rightReserved,
              getTitlesWidget: (double value, TitleMeta meta) =>
                  const SizedBox.shrink(),
            ),
          ),
        ),
        lineTouchData: LineTouchData(
          enabled: shown.isNotEmpty, // 占位线不显示触摸提示
          touchTooltipData: LineTouchTooltipData(
            getTooltipItems: (List<LineBarSpot> touchedSpots) {
              return touchedSpots.map((spot) {
                final _SubEdaLine line = shown[spot.barIndex];
                return LineTooltipItem(
                  '${line.name} ${spot.x.toInt()}：¥${spot.y.toStringAsFixed(2)}',
                  TextStyle(color: line.color, fontWeight: FontWeight.bold),
                );
              }).toList();
            },
          ),
        ),
      ),
    );

    // 线尾标最新价格：每条勾选的线，在最后一个点的右边写上价格（与线同色）。
    // 按坐标换算出点的位置；几个价格挨得太近时，按上下顺序错开，避免字叠在一起。
    return Padding(
      padding: const EdgeInsets.only(right: 16, top: 8),
      child: LayoutBuilder(builder: (context, constraints) {
        final double plotW =
            constraints.maxWidth - _leftReserved - _rightReserved;
        final double plotH = constraints.maxHeight - _bottomReserved;

        final List<({double y, String text, Color color})> labels = [];
        double labelX = 0;
        for (final line in shown) {
          final List<int> ys =
              _years.where((y) => line.prices.containsKey(y)).toList();
          if (ys.isEmpty) continue;
          final double price = line.prices[ys.last]!;
          labelX = _leftReserved + (ys.last - minX) / (maxX - minX) * plotW;
          labels.add((
            y: (_maxY - price) / (_maxY - 20) * plotH,
            text: '¥${price % 1 == 0 ? price.toInt() : price}',
            color: line.color,
          ));
        }
        labels.sort((a, b) => a.y.compareTo(b.y));
        final List<double> tops = [];
        for (final l in labels) {
          double y = l.y;
          if (tops.isNotEmpty && y - tops.last < _labelGap) {
            y = tops.last + _labelGap;
          }
          tops.add(y);
        }

        return Stack(
          clipBehavior: Clip.none,
          children: [
            Positioned.fill(child: chart),
            for (int i = 0; i < labels.length; i++)
              Positioned(
                left: labelX + 8,
                top: tops[i] - 8,
                child: Text(
                  labels[i].text,
                  style: TextStyle(
                    color: labels[i].color,
                    fontSize: 12,
                    fontWeight: FontWeight.bold,
                    height: 16 / 12,
                  ),
                ),
              ),
          ],
        );
      }),
    );
  }

  // 价格表：全部子科目；每行前面有勾选，表头有全选；没有记录的年度显示「－」
  // 勾上的行：整行文字变成圆点的颜色；取消：恢复原来的颜色
  // 子科目列固定在左边，只滑动年度列：DataTable 不能固定列，所以拆成左右两张表，
  // 左边只有子科目列（不滑动），右边只有年度列（横向滑动）。
  // 两张表的表头高度、行高设成一样，左右的行对齐；斑马纹、文字颜色左右都照做。
  // 折线图四周给刻度和线尾价格留的宽度
  static const double _leftReserved = 48;
  static const double _bottomReserved = 32;
  static const double _rightReserved = 48;
  static const double _labelGap = 14; // 线尾价格上下最少隔开的距离
  static const double _headingHeight = 56;
  static const double _rowHeight = 48;

  // 行与行颜色相间：单数行浅灰，双数行白色（与 Web 的 table-striped 一致）
  WidgetStateProperty<Color?> _rowColor(int index) => WidgetStateProperty.all(
      index.isEven ? Colors.grey.shade100 : Colors.white);

  // 勾上时整行文字用圆点的颜色；没勾时用 null（恢复原来的颜色）
  TextStyle? _rowStyle(_SubEdaLine line) =>
      _selected.contains(line.subjectSubId)
          ? TextStyle(color: line.color, fontWeight: FontWeight.bold)
          : null;

  Widget _buildPriceTable() {
    final bool? allState = _selected.length == _lines.length
        ? true
        : (_selected.isEmpty ? false : null);
    final WidgetStateProperty<Color?> headingColor =
        WidgetStateProperty.all(Colors.grey.shade300);

    // 左边：子科目列（固定）
    final Widget leftTable = DataTable(
      headingRowColor: headingColor,
      headingRowHeight: _headingHeight,
      dataRowMinHeight: _rowHeight,
      dataRowMaxHeight: _rowHeight,
      horizontalMargin: 12,
      columns: [
        DataColumn(
            label: Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            Checkbox(
              value: allState,
              tristate: true,
              activeColor: widget.knBgColor,
              onChanged: (_) => _toggleAll(),
            ),
            const Text('子科目'),
          ],
        )),
      ],
      rows: _lines.asMap().entries.map((entry) {
        final _SubEdaLine line = entry.value;
        return DataRow(color: _rowColor(entry.key), cells: [
          DataCell(Row(
            mainAxisSize: MainAxisSize.min,
            children: [
              Checkbox(
                value: _selected.contains(line.subjectSubId),
                activeColor: line.color,
                onChanged: (_) => _toggleLine(line.subjectSubId),
              ),
              CircleAvatar(backgroundColor: line.color, radius: 5),
              const SizedBox(width: 6),
              Text(line.name, style: _rowStyle(line)),
            ],
          )),
        ]);
      }).toList(),
    );

    // 右边：年度列（横向滑动）
    // 价格表的年度列从新到旧排（最新年度紧挨子科目列）；图表仍按从旧到新
    final List<int> tableYears = _years.reversed.toList();
    final Widget rightTable = DataTable(
      headingRowColor: headingColor,
      headingRowHeight: _headingHeight,
      dataRowMinHeight: _rowHeight,
      dataRowMaxHeight: _rowHeight,
      columns: tableYears.map((y) => DataColumn(label: Text('$y年'))).toList(),
      rows: _lines.asMap().entries.map((entry) {
        final _SubEdaLine line = entry.value;
        return DataRow(
          color: _rowColor(entry.key),
          cells: tableYears.map((y) {
            final String text = line.prices.containsKey(y)
                ? '¥${line.prices[y]!.toStringAsFixed(2)}'
                : '－';
            // 当前年度、未来年度的价格：加下划线，点了进入编辑画面
            if (y >= _currentYear && line.beans.containsKey(y)) {
              return DataCell(
                Text(text,
                    style: (_rowStyle(line) ?? const TextStyle())
                        .copyWith(decoration: TextDecoration.underline)),
                onTap: () => _openEdit(line.beans[y]!),
              );
            }
            return DataCell(Text(text, style: _rowStyle(line)));
          }).toList(),
        );
      }).toList(),
    );

    return Row(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        // 右边一道分隔线，滑动时分得清
        DecoratedBox(
          decoration: BoxDecoration(
            border: Border(
                right: BorderSide(color: Colors.grey.shade400, width: 1.5)),
          ),
          child: leftTable,
        ),
        Expanded(
          child: SingleChildScrollView(
            scrollDirection: Axis.horizontal,
            child: rightTable,
          ),
        ),
      ],
    );
  }
}
