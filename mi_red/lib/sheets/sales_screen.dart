import 'package:flutter/material.dart';

import '../widgets/common.dart';
import 'sheets_api.dart';
import 'sheets_extras.dart';
import 'sheets_models.dart';

const _monthNames = [
  'Ene', 'Feb', 'Mar', 'Abr', 'May', 'Jun', 'Jul', 'Ago', 'Sep', 'Oct', 'Nov', 'Dic',
];

String _monthLabel(String yyyymm) {
  final m = int.tryParse(yyyymm.split('-').last) ?? 0;
  return m >= 1 && m <= 12 ? _monthNames[m - 1] : yyyymm;
}

/// Registra una venta, inscripción o comisión. Devuelve true si se guardó.
Future<bool> showSaleForm(BuildContext context, SheetsApi api, {SheetContact? contact}) async {
  final saved = await showModalBottomSheet<bool>(
    context: context,
    isScrollControlled: true,
    builder: (_) => _SaleForm(api: api, contact: contact),
  );
  return saved == true;
}

class _SaleForm extends StatefulWidget {
  const _SaleForm({required this.api, this.contact});

  final SheetsApi api;
  final SheetContact? contact;

  @override
  State<_SaleForm> createState() => _SaleFormState();
}

class _SaleFormState extends State<_SaleForm> {
  String _type = 'Venta';
  final _value = TextEditingController();
  final _product = TextEditingController();
  final _notes = TextEditingController();
  int _units = 1;
  List<Product> _catalog = const [];
  bool _saving = false;

  @override
  void initState() {
    super.initState();
    widget.api.catalog().then((p) {
      if (mounted) setState(() => _catalog = p.where((x) => x.active).toList());
    }).catchError((_) {});
  }

  @override
  void dispose() {
    for (final c in [_value, _product, _notes]) {
      c.dispose();
    }
    super.dispose();
  }

  Future<void> _save() async {
    final value = double.tryParse(_value.text.replaceAll(RegExp(r'[^\d]'), '')) ?? 0;
    if (_type != 'Inscripción' && value <= 0) {
      showSnack(context, 'Escribe el valor');
      return;
    }
    setState(() => _saving = true);
    StockItem? stock;
    try {
      await widget.api.addSale(
        type: _type,
        value: value,
        contact: widget.contact,
        product: _product.text.trim(),
        notes: _notes.text.trim(),
        units: _units,
        onStock: (s) => stock = s,
      );
      if (!mounted) return;
      final left = stock;
      showSnack(context, switch (_type) {
        'Inscripción' => '¡Felicitaciones por la inscripción! 🎉',
        'Comisión' => 'Comisión guardada ✅',
        _ when left != null && left.low =>
          'Venta guardada ✅ Quedan ${left.quantity.round()} de ${left.product}: pide más 📦',
        _ when left != null => 'Venta guardada ✅ Quedan ${left.quantity.round()} de ${left.product}',
        _ => 'Venta guardada ✅',
      });
      Navigator.pop(context, true);
    } catch (e) {
      if (!mounted) return;
      setState(() => _saving = false);
      showSnack(context, '$e');
    }
  }

  @override
  Widget build(BuildContext context) {
    final c = widget.contact;
    return Padding(
      padding: EdgeInsets.fromLTRB(16, 16, 16, 16 + MediaQuery.of(context).viewInsets.bottom),
      child: SingleChildScrollView(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Text(c == null ? 'Registrar' : 'Registrar con ${c.name}',
                style: Theme.of(context).textTheme.titleLarge),
            const SizedBox(height: 12),
            SegmentedButton<String>(
              showSelectedIcon: false,
              segments: [for (final t in saleTypes) ButtonSegment(value: t, label: Text(t))],
              selected: {_type},
              onSelectionChanged: (v) => setState(() => _type = v.first),
            ),
            const SizedBox(height: 12),
            TextField(
              controller: _value,
              keyboardType: TextInputType.number,
              decoration: InputDecoration(
                labelText: _type == 'Inscripción' ? 'Valor (opcional)' : 'Valor en pesos',
                prefixText: '\$ ',
              ),
            ),
            if (_type != 'Comisión') ...[
              const SizedBox(height: 12),
              TextField(
                controller: _product,
                decoration: InputDecoration(
                  labelText: _type == 'Inscripción' ? 'Paquete o kit (opcional)' : 'Producto',
                ),
              ),
              if (_type == 'Venta')
                Row(children: [
                  const Text('Unidades'),
                  const Spacer(),
                  IconButton(
                    tooltip: 'Menos',
                    onPressed: _units > 1 ? () => setState(() => _units--) : null,
                    icon: const Icon(Icons.remove_circle_outline),
                  ),
                  Text('$_units', style: Theme.of(context).textTheme.titleMedium),
                  IconButton(
                    tooltip: 'Más',
                    onPressed: () => setState(() => _units++),
                    icon: const Icon(Icons.add_circle_outline),
                  ),
                ]),
              if (_catalog.isNotEmpty && _type == 'Venta') ...[
                const SizedBox(height: 8),
                Wrap(spacing: 6, runSpacing: 6, children: [
                  for (final p in _catalog)
                    ActionChip(
                      label: Text(p.name),
                      onPressed: () => setState(() {
                        _product.text = p.name;
                        if (_value.text.isEmpty && p.price > 0) _value.text = p.price.round().toString();
                      }),
                    ),
                ]),
              ],
            ],
            const SizedBox(height: 12),
            TextField(
              controller: _notes,
              textCapitalization: TextCapitalization.sentences,
              decoration: const InputDecoration(labelText: 'Notas (opcional)'),
            ),
            if (c != null && _type != 'Comisión')
              Padding(
                padding: const EdgeInsets.only(top: 8),
                child: Text(
                  _type == 'Inscripción'
                      ? '${c.name} queda como Inscrito, con el seguimiento para acompañar su arranque.'
                      : '${c.name} queda con la etiqueta "cliente" y un seguimiento en 7 días.',
                  style: Theme.of(context).textTheme.bodySmall,
                ),
              ),
            const SizedBox(height: 16),
            FilledButton(onPressed: _saving ? null : _save, child: const Text('Guardar en la hoja')),
          ],
        ),
      ),
    );
  }
}

/// Ingresos del mes: ventas, comisiones, inscripciones, meta y siguiente rango.
class SalesScreen extends StatefulWidget {
  const SalesScreen({super.key, required this.api});

  final SheetsApi api;

  @override
  State<SalesScreen> createState() => _SalesScreenState();
}

class _SalesScreenState extends State<SalesScreen> {
  SalesData? _data;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final d = await widget.api.sales();
      if (mounted) {
        setState(() {
          _data = d;
          _error = null;
        });
      }
    } catch (e) {
      if (mounted) setState(() => _error = '$e');
    }
  }

  Future<String?> _ask(String title, String initial, {bool number = true, String hint = ''}) {
    final controller = TextEditingController(text: initial);
    return showDialog<String>(
      context: context,
      builder: (context) => AlertDialog(
        title: Text(title),
        content: TextField(
          controller: controller,
          autofocus: true,
          keyboardType: number ? TextInputType.number : TextInputType.text,
          decoration: InputDecoration(hintText: hint, prefixText: number ? '\$ ' : null),
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context), child: const Text('Cancelar')),
          FilledButton(
              onPressed: () => Navigator.pop(context, controller.text.trim()),
              child: const Text('Guardar')),
        ],
      ),
    ).whenComplete(controller.dispose);
  }

  Future<void> _editGoal(SalesData d) async {
    final v = await _ask('Meta de ingresos del mes', d.goal > 0 ? d.goal.round().toString() : '',
        hint: 'Ej: 2000000');
    if (v == null) return;
    await _saveSetting('Meta de ingresos del mes', double.tryParse(v.replaceAll(RegExp(r'[^\d]'), '')) ?? 0);
  }

  Future<void> _editRank(SalesData d) async {
    final name = await _ask('¿Cuál es tu siguiente rango?', d.nextRank, number: false, hint: 'Ej: Platino');
    if (name == null || !mounted) return;
    final vol = await _ask('Ventas del mes que necesitas para $name',
        d.rankVolume > 0 ? d.rankVolume.round().toString() : '');
    if (vol == null) return;
    await _saveSetting('Siguiente rango', name);
    await _saveSetting(
        'Volumen para el siguiente rango', double.tryParse(vol.replaceAll(RegExp(r'[^\d]'), '')) ?? 0);
  }

  Future<void> _saveSetting(String name, Object value) async {
    try {
      await widget.api.saveSetting(name, value);
      await _load();
    } catch (e) {
      if (mounted) showSnack(context, '$e');
    }
  }

  Widget _bar(double value, double goal, Color color) => ClipRRect(
        borderRadius: BorderRadius.circular(6),
        child: LinearProgressIndicator(
          value: goal <= 0 ? 0 : (value / goal).clamp(0, 1).toDouble(),
          minHeight: 10,
          color: color,
          backgroundColor: color.withValues(alpha: 0.15),
        ),
      );

  @override
  Widget build(BuildContext context) {
    final d = _data;
    final theme = Theme.of(context);
    return Scaffold(
      appBar: AppBar(title: const Text('Ingresos y comisiones')),
      floatingActionButton: FloatingActionButton.extended(
        onPressed: () async {
          if (await showSaleForm(context, widget.api)) _load();
        },
        backgroundColor: gold,
        foregroundColor: Colors.black87,
        icon: const Icon(Icons.add),
        label: const Text('Registrar'),
      ),
      body: d == null
          ? Center(
              child: _error == null
                  ? const CircularProgressIndicator()
                  : Padding(padding: const EdgeInsets.all(24), child: Text(_error!)))
          : RefreshIndicator(
              onRefresh: _load,
              child: ListView(
                padding: const EdgeInsets.fromLTRB(16, 8, 16, 96),
                children: [
                  SectionCard(
                    title: 'Ingresos de ${_monthLabel(d.current.month).toLowerCase()}',
                    icon: Icons.payments_outlined,
                    trailing: IconButton(
                      tooltip: 'Cambiar meta',
                      icon: const Icon(Icons.edit_outlined),
                      onPressed: () => _editGoal(d),
                    ),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(formatCop(d.current.income),
                            style: theme.textTheme.headlineMedium
                                ?.copyWith(color: gold, fontWeight: FontWeight.bold)),
                        const Text('Ventas + comisiones'),
                        const SizedBox(height: 8),
                        if (d.goal > 0) ...[
                          _bar(d.current.income, d.goal, gold),
                          const SizedBox(height: 4),
                          Text(d.current.income >= d.goal
                              ? '¡Cumpliste la meta de ${formatCop(d.goal)}! 🎉'
                              : 'Meta ${formatCop(d.goal)} · te faltan ${formatCop(d.goal - d.current.income)}'),
                        ] else
                          TextButton(onPressed: () => _editGoal(d), child: const Text('Ponerme una meta del mes')),
                        const Divider(height: 24),
                        Wrap(spacing: 24, runSpacing: 8, children: [
                          _Stat('Ventas', '${formatCop(d.current.sales)} (${d.current.salesCount})'),
                          _Stat('Comisiones', formatCop(d.current.commissions)),
                          _Stat('Inscritos', '${d.current.signups}'),
                        ]),
                      ],
                    ),
                  ),
                  SectionCard(
                    title: 'Siguiente rango',
                    icon: Icons.military_tech_outlined,
                    trailing: IconButton(
                      tooltip: 'Cambiar',
                      icon: const Icon(Icons.edit_outlined),
                      onPressed: () => _editRank(d),
                    ),
                    child: d.nextRank.isEmpty || d.rankVolume <= 0
                        ? TextButton(
                            onPressed: () => _editRank(d),
                            child: const Text('Escribe tu siguiente rango y las ventas que necesitas'))
                        : Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Text(d.nextRank, style: theme.textTheme.titleMedium),
                              const SizedBox(height: 8),
                              _bar(d.current.sales, d.rankVolume, const Color(0xFF2EBD85)),
                              const SizedBox(height: 4),
                              Text(d.current.sales >= d.rankVolume
                                  ? 'Este mes ya tienes las ventas para ${d.nextRank} 🏆'
                                  : 'Te faltan ${formatCop(d.rankVolume - d.current.sales)} en ventas este mes'),
                              const SizedBox(height: 4),
                              Text('Revisa las condiciones exactas del rango en tu oficina virtual de Gano Excel.',
                                  style: theme.textTheme.bodySmall),
                            ],
                          ),
                  ),
                  SectionCard(
                    title: 'Últimos 6 meses',
                    icon: Icons.bar_chart,
                    child: Builder(builder: (context) {
                      final max = d.months.fold<double>(0, (m, x) => x.income > m ? x.income : m);
                      return Column(
                        children: [
                          for (final m in d.months)
                            Padding(
                              padding: const EdgeInsets.symmetric(vertical: 3),
                              child: Row(children: [
                                SizedBox(width: 36, child: Text(_monthLabel(m.month))),
                                Expanded(child: _bar(m.income, max, gold)),
                                const SizedBox(width: 8),
                                SizedBox(
                                  width: 110,
                                  child: Text(formatCop(m.income), textAlign: TextAlign.right),
                                ),
                              ]),
                            ),
                        ],
                      );
                    }),
                  ),
                  if (d.recent.isNotEmpty)
                    SectionCard(
                      title: 'Movimientos',
                      icon: Icons.receipt_long_outlined,
                      child: Column(
                        children: [
                          for (final s in d.recent)
                            ListTile(
                              dense: true,
                              contentPadding: EdgeInsets.zero,
                              leading: Icon(switch (s.type) {
                                'Inscripción' => Icons.how_to_reg_outlined,
                                'Comisión' => Icons.account_balance_wallet_outlined,
                                _ => Icons.shopping_bag_outlined,
                              }, color: gold),
                              title: Text([s.type, if (s.name.isNotEmpty) s.name].join(' · ')),
                              subtitle: Text([
                                if (s.date != null) appointmentLabel(s.date!, withTime: false),
                                if (s.product.isNotEmpty) s.product,
                                if (s.notes.isNotEmpty) s.notes,
                              ].join(' · ')),
                              trailing: s.value > 0 ? Text(formatCop(s.value)) : null,
                            ),
                        ],
                      ),
                    ),
                ],
              ),
            ),
    );
  }
}

class _Stat extends StatelessWidget {
  const _Stat(this.label, this.value);

  final String label;
  final String value;

  @override
  Widget build(BuildContext context) => Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(label, style: Theme.of(context).textTheme.bodySmall),
          Text(value, style: const TextStyle(fontWeight: FontWeight.w600)),
        ],
      );
}
