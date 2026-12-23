import 'package:flutter/material.dart';
import 'package:intl/intl.dart';

import '../widgets/common.dart';
import 'sheets_api.dart';
import 'sheets_models.dart';

/// Pesos colombianos: $ 1.250.000.
String formatCop(num v) => '\$ ${NumberFormat('#,##0', 'es').format(v.round()).replaceAll(',', '.')}';

const _months = [
  'enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio', 'julio', 'agosto',
  'septiembre', 'octubre', 'noviembre', 'diciembre',
];

/// '05/03' → '5 de marzo'.
String birthdayLabel(String ddmm) {
  final p = ddmm.split('/');
  if (p.length != 2) return ddmm;
  final m = int.tryParse(p[1]) ?? 0;
  return m < 1 || m > 12 ? ddmm : '${int.tryParse(p[0]) ?? p[0]} de ${_months[m - 1]}';
}

/// Pide el cumpleaños (día y mes). Devuelve 'dd/mm', '' para borrarlo o null.
Future<String?> pickBirthday(BuildContext context, String current) {
  final p = current.split('/');
  var day = p.length == 2 ? int.tryParse(p[0]) ?? 1 : 1;
  var month = p.length == 2 ? int.tryParse(p[1]) ?? 1 : 1;
  return showDialog<String>(
    context: context,
    builder: (context) => StatefulBuilder(
      builder: (context, setState) => AlertDialog(
        title: const Text('Cumpleaños'),
        content: Row(
          children: [
            Expanded(
              child: DropdownButtonFormField<int>(
                initialValue: day,
                decoration: const InputDecoration(labelText: 'Día'),
                items: [for (var d = 1; d <= 31; d++) DropdownMenuItem(value: d, child: Text('$d'))],
                onChanged: (v) => setState(() => day = v ?? day),
              ),
            ),
            const SizedBox(width: 12),
            Expanded(
              flex: 2,
              child: DropdownButtonFormField<int>(
                initialValue: month,
                isExpanded: true,
                decoration: const InputDecoration(labelText: 'Mes'),
                items: [
                  for (var m = 1; m <= 12; m++) DropdownMenuItem(value: m, child: Text(_months[m - 1])),
                ],
                onChanged: (v) => setState(() => month = v ?? month),
              ),
            ),
          ],
        ),
        actions: [
          if (current.isNotEmpty)
            TextButton(onPressed: () => Navigator.pop(context, ''), child: const Text('Borrar')),
          TextButton(onPressed: () => Navigator.pop(context), child: const Text('Cancelar')),
          FilledButton(
            onPressed: () => Navigator.pop(context,
                '${day.toString().padLeft(2, '0')}/${month.toString().padLeft(2, '0')}'),
            child: const Text('Guardar'),
          ),
        ],
      ),
    ),
  );
}

/// Edita las etiquetas; sugiere las que ya se usan en la hoja.
Future<List<String>?> editTags(BuildContext context, SheetsApi api, List<String> current) {
  return showModalBottomSheet<List<String>>(
    context: context,
    isScrollControlled: true,
    builder: (_) => _TagsEditor(api: api, initial: current),
  );
}

class _TagsEditor extends StatefulWidget {
  const _TagsEditor({required this.api, required this.initial});

  final SheetsApi api;
  final List<String> initial;

  @override
  State<_TagsEditor> createState() => _TagsEditorState();
}

class _TagsEditorState extends State<_TagsEditor> {
  late final List<String> _tags = [...widget.initial];
  final _input = TextEditingController();
  List<String> _known = const [];

  static const _ideas = ['café', 'salud', 'quiere ingresos', 'cliente', 'emprendedor', 'mamá emprendedora'];

  @override
  void initState() {
    super.initState();
    widget.api.tags().then((t) {
      if (mounted) setState(() => _known = [for (final x in t) x.tag]);
    }).catchError((_) {});
  }

  @override
  void dispose() {
    _input.dispose();
    super.dispose();
  }

  bool _has(String t) => _tags.any((x) => x.toLowerCase() == t.toLowerCase());

  void _add(String t) {
    final clean = t.replaceAll(RegExp(r'[,#]'), ' ').trim();
    if (clean.isEmpty || _has(clean) || _tags.length >= 10) return;
    setState(() => _tags.add(clean));
    _input.clear();
  }

  @override
  Widget build(BuildContext context) {
    final suggestions = {..._known, ..._ideas}.where((t) => !_has(t)).take(16).toList();
    return Padding(
      padding: EdgeInsets.fromLTRB(16, 16, 16, 16 + MediaQuery.of(context).viewInsets.bottom),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Text('Etiquetas', style: Theme.of(context).textTheme.titleLarge),
          const SizedBox(height: 8),
          Wrap(spacing: 6, runSpacing: 6, children: [
            for (final t in _tags)
              InputChip(label: Text(t), onDeleted: () => setState(() => _tags.remove(t))),
            if (_tags.isEmpty) const Text('Sin etiquetas todavía'),
          ]),
          const SizedBox(height: 12),
          TextField(
            controller: _input,
            textCapitalization: TextCapitalization.none,
            onSubmitted: _add,
            decoration: InputDecoration(
              hintText: 'Nueva etiqueta',
              suffixIcon: IconButton(icon: const Icon(Icons.add), onPressed: () => _add(_input.text)),
            ),
          ),
          if (suggestions.isNotEmpty) ...[
            const SizedBox(height: 12),
            Wrap(spacing: 6, runSpacing: 6, children: [
              for (final t in suggestions) ActionChip(label: Text('+ $t'), onPressed: () => _add(t)),
            ]),
          ],
          const SizedBox(height: 16),
          FilledButton(
            onPressed: () {
              if (_input.text.trim().isNotEmpty) _add(_input.text);
              Navigator.pop(context, _tags);
            },
            child: const Text('Guardar'),
          ),
        ],
      ),
    );
  }
}

/// Mensaje de WhatsApp con la ficha de un producto.
String productMessage(Product p, String firstName) => [
      'Hola ${firstName.isEmpty ? '' : firstName}, te comparto *${p.name}*'
          '${p.price > 0 ? ' (${formatCop(p.price)})' : ''}.'.replaceAll('Hola ,', 'Hola,'),
      if (p.benefits.trim().isNotEmpty) p.benefits.trim(),
      if (p.photo.isNotEmpty) p.photo,
      '¿Te gustaría probarlo?',
    ].join('\n\n');

/// Elige un producto del catálogo y lo manda por WhatsApp al contacto.
Future<void> shareProduct(BuildContext context, SheetsApi api, SheetContact c) async {
  List<Product> products;
  try {
    products = (await api.catalog()).where((p) => p.active).toList();
  } catch (e) {
    if (context.mounted) showSnack(context, '$e');
    return;
  }
  if (!context.mounted) return;
  if (products.isEmpty) {
    showSnack(context, 'Tu catálogo está vacío: agrega productos en Avance → Catálogo.');
    return;
  }
  final first = c.firstName.isNotEmpty ? c.firstName : c.name.split(' ').first;
  final picked = await showModalBottomSheet<Product>(
    context: context,
    isScrollControlled: true,
    builder: (context) => SafeArea(
      child: ListView(
        shrinkWrap: true,
        padding: const EdgeInsets.symmetric(vertical: 12),
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 0, 16, 8),
            child: Text('¿Qué producto le envías a $first?',
                style: Theme.of(context).textTheme.titleMedium),
          ),
          for (final p in products)
            ListTile(
              leading: const Icon(Icons.local_cafe_outlined, color: gold),
              title: Text(p.name),
              subtitle: Text([
                if (p.price > 0) formatCop(p.price),
                if (p.benefits.isNotEmpty) p.benefits,
              ].join(' · '), maxLines: 2, overflow: TextOverflow.ellipsis),
              onTap: () => Navigator.pop(context, p),
            ),
        ],
      ),
    ),
  );
  if (picked == null || !context.mounted) return;
  await whatsappPhone(context, c.phone, text: productMessage(picked, first));
}
