import 'dart:io';
import 'dart:typed_data';

import 'package:path_provider/path_provider.dart';
import 'package:pdf/pdf.dart';
import 'package:pdf/widgets.dart' as pw;
import 'package:share_plus/share_plus.dart';

import 'sheets_extras.dart' show formatCop;
import 'sheets_models.dart';

const _months = ['enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio', 'julio', 'agosto',
  'septiembre', 'octubre', 'noviembre', 'diciembre'];

/// 'aaaa-mm' → 'diciembre de 2026'.
String monthLabel(String month) {
  final p = month.split('-');
  final m = int.tryParse(p.length > 1 ? p[1] : '') ?? 1;
  return '${_months[(m - 1).clamp(0, 11)]} de ${p.first}';
}

/// Filas del reporte: [indicador, este mes, mes anterior].
List<List<String>> reportRows(MonthReport r) {
  final a = r.current, b = r.previous;
  String n(int x) => '$x';
  return [
    ['Contactos (llamadas + WhatsApp)', n(a.contacts), n(b.contacts)],
    ['Llamadas', n(a.calls), n(b.calls)],
    ['WhatsApp', n(a.whatsapps), n(b.whatsapps)],
    ['Conversaciones', n(a.conversations), n(b.conversations)],
    ['Interesados', n(a.interested), n(b.interested)],
    ['Citas agendadas', n(a.appointments), n(b.appointments)],
    ['Presentaciones', n(a.presentations), n(b.presentations)],
    ['Inscritos', n(a.enrolled), n(b.enrolled)],
    ['Ventas (número)', n(a.salesCount), n(b.salesCount)],
    ['Ventas', formatCop(a.sales), formatCop(b.sales)],
    ['Comisiones', formatCop(a.commissions), formatCop(b.commissions)],
    ['Días trabajados', n(a.activeDays), n(b.activeDays)],
  ];
}

/// Texto corto para acompañar el PDF en WhatsApp.
String reportText(MonthReport r, String name) {
  final a = r.current;
  return 'Reporte de ${monthLabel(r.month)}${name.isEmpty ? '' : ' – $name'}\n'
      '• ${a.contacts} contactos, ${a.conversations} conversaciones\n'
      '• ${a.presentations} presentaciones, ${a.enrolled} inscritos\n'
      '• Ventas ${formatCop(a.sales)} · Comisiones ${formatCop(a.commissions)}';
}

Future<Uint8List> buildMonthReportPdf(MonthReport r, {String name = ''}) async {
  final doc = pw.Document(title: 'Reporte ${monthLabel(r.month)}', author: name);
  const gold = PdfColor.fromInt(0xFFC9A227);
  final rows = reportRows(r);
  doc.addPage(pw.Page(
    pageFormat: PdfPageFormat.letter,
    margin: const pw.EdgeInsets.all(40),
    build: (context) => pw.Column(
      crossAxisAlignment: pw.CrossAxisAlignment.start,
      children: [
        pw.Text('Reporte del mes', style: pw.TextStyle(fontSize: 26, fontWeight: pw.FontWeight.bold)),
        pw.SizedBox(height: 4),
        pw.Text(monthLabel(r.month)[0].toUpperCase() + monthLabel(r.month).substring(1),
            style: const pw.TextStyle(fontSize: 16, color: gold)),
        if (name.isNotEmpty) ...[pw.SizedBox(height: 4), pw.Text(name, style: const pw.TextStyle(fontSize: 14))],
        pw.SizedBox(height: 24),
        pw.TableHelper.fromTextArray(
          headers: ['Indicador', 'Este mes', 'Mes anterior'],
          data: rows,
          headerStyle: pw.TextStyle(fontWeight: pw.FontWeight.bold, color: PdfColors.white),
          headerDecoration: const pw.BoxDecoration(color: PdfColor.fromInt(0xFF3E2C23)),
          cellAlignments: {0: pw.Alignment.centerLeft, 1: pw.Alignment.centerRight, 2: pw.Alignment.centerRight},
          oddRowDecoration: const pw.BoxDecoration(color: PdfColor.fromInt(0xFFF6F1E7)),
          cellPadding: const pw.EdgeInsets.symmetric(horizontal: 8, vertical: 6),
        ),
        pw.SizedBox(height: 16),
        if (r.current.contacts > 0)
          pw.Text(
            'De cada 100 contactos, ${(r.current.conversations * 100 / r.current.contacts).round()} '
            'terminaron en conversación.',
            style: const pw.TextStyle(fontSize: 12),
          ),
        pw.Spacer(),
        pw.Text('Generado con Mi Red', style: const pw.TextStyle(fontSize: 10, color: PdfColors.grey600)),
      ],
    ),
  ));
  return doc.save();
}

Future<void> shareMonthReportPdf(MonthReport r, String name) async {
  final bytes = await buildMonthReportPdf(r, name: name);
  final dir = await getTemporaryDirectory();
  final file = File('${dir.path}/Reporte ${monthLabel(r.month)}.pdf');
  await file.writeAsBytes(bytes);
  await SharePlus.instance.share(ShareParams(
    files: [XFile(file.path, mimeType: 'application/pdf')],
    text: reportText(r, name),
  ));
}
