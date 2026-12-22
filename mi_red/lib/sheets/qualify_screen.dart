import 'package:flutter/material.dart';
import 'package:intl/intl.dart';

import '../widgets/common.dart';
import 'sheets_api.dart';
import 'sheets_models.dart';
import 'today_screen.dart' show sheetsErrorView;

/// Calificar: uno por uno, los contactos sin Acción (columna P), por
/// prioridad. Marcar Llamada o WhatsApp es calificarlo, igual que editar la
/// columna P a mano; los calificados entran primero a los bloques.
class QualifyScreen extends StatefulWidget {
  const QualifyScreen({super.key, required this.api});

  final SheetsApi api;

  @override
  State<QualifyScreen> createState() => _QualifyScreenState();
}

class _QualifyScreenState extends State<QualifyScreen> {
  final List<SheetContact> _queue = [];
  int _total = 0;
  int _skipped = 0; // siguen sin calificar delante en la lista de la hoja
  int _qualified = 0;
  int _discarded = 0;
  bool _loading = true;
  bool _saving = false;
  bool _exhausted = false;
  bool _addToToday = false;
  String? _grade;
  String? _error;

  @override
  void initState() {
    super.initState();
    _loadMore();
  }

  SheetContact? get _current => _queue.isEmpty ? null : _queue.first;

  Future<void> _loadMore() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final page = await widget.api.toQualify(offset: _skipped);
      if (!mounted) return;
      setState(() {
        _queue.addAll(page.contacts);
        _total = page.total;
        _exhausted = page.contacts.isEmpty;
        _loading = false;
        _grade = _current?.grade;
      });
    } catch (e) {
      if (!mounted) return;
      setState(() {
        _error = '$e';
        _loading = false;
      });
    }
  }

  void _next() {
    _queue.removeAt(0);
    _grade = _current?.grade;
    if (_queue.length < 5 && !_exhausted && !_loading) _loadMore();
  }

  void _skip() => setState(() {
        _skipped++;
        _next();
      });

  Future<void> _qualify({required bool whatsapp}) async {
    final c = _current;
    if (c == null) return;
    setState(() => _saving = true);
    try {
      final grade = _grade;
      await widget.api.qualify(
        c,
        whatsapp: whatsapp,
        grade: grade != null && grade.isNotEmpty && grade != c.grade ? grade : null,
        addToToday: _addToToday,
      );
      if (!mounted) return;
      setState(() {
        _saving = false;
        _qualified++;
        _total = (_total - 1).clamp(0, 1 << 31);
        _next();
      });
      showSnack(context,
          '${c.name}: ${whatsapp ? 'WhatsApp' : 'Llamada'}${_addToToday ? ' · en el bloque de hoy' : ''}');
    } catch (e) {
      if (!mounted) return;
      setState(() => _saving = false);
      showSnack(context, '$e');
    }
  }

  Future<void> _discard() async {
    final c = _current;
    if (c == null) return;
    setState(() => _saving = true);
    try {
      await widget.api.discard(c);
      if (!mounted) return;
      setState(() {
        _saving = false;
        _discarded++;
        _total = (_total - 1).clamp(0, 1 << 31);
        _next();
      });
      final messenger = ScaffoldMessenger.of(context);
      messenger.hideCurrentSnackBar();
      messenger.showSnackBar(SnackBar(
        content: Text('${c.name}: no agregar (pestaña Descartados)'),
        action: SnackBarAction(label: 'Deshacer', onPressed: () => _undoDiscard(c)),
      ));
    } catch (e) {
      if (!mounted) return;
      setState(() => _saving = false);
      showSnack(context, '$e');
    }
  }

  Future<void> _undoDiscard(SheetContact c) async {
    try {
      await widget.api.restore(c);
      if (!mounted) return;
      setState(() {
        _queue.insert(0, c);
        _grade = c.grade;
        _discarded--;
        _total++;
      });
    } catch (e) {
      if (mounted) showSnack(context, '$e');
    }
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final c = _current;
    final pending = NumberFormat.decimalPattern('es').format(_total);
    return ListView(
      padding: const EdgeInsets.fromLTRB(16, 8, 16, 32),
      children: [
        const ScreenHeader(title: 'Calificar'),
        Text(
          'Marca Llamada o WhatsApp para calificar a cada prospecto; los '
          'calificados entran primero a los bloques. "No agregar" lo pasa a '
          'la pestaña Descartados. No salen quienes ya están en el negocio.',
          style: TextStyle(color: theme.colorScheme.outline),
        ),
        const SizedBox(height: 8),
        Wrap(spacing: 8, runSpacing: 8, children: [
          Pill(label: '📋 Faltan $pending', dense: false),
          if (_qualified > 0) Pill(label: '✅ Calificaste $_qualified', dense: false),
          if (_discarded > 0) Pill(label: '🚫 Descartaste $_discarded', dense: false),
        ]),
        const SizedBox(height: 12),
        if (c == null)
          _loading
              ? const Padding(
                  padding: EdgeInsets.all(48),
                  child: Center(child: CircularProgressIndicator()),
                )
              : _error != null
                  ? SizedBox(height: 300, child: sheetsErrorView(_error!, _loadMore))
                  : const EmptyState(
                      icon: Icons.verified_outlined,
                      message: '¡No quedan contactos por calificar!',
                    )
        else ...[
          Card(
            child: Padding(
              padding: const EdgeInsets.all(16),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(c.name,
                      style: theme.textTheme.titleLarge
                          ?.copyWith(fontWeight: FontWeight.bold)),
                  const SizedBox(height: 4),
                  Text(
                    [c.segment, c.city].where((s) => s.isNotEmpty).join(' · '),
                    style: TextStyle(color: theme.colorScheme.outline),
                  ),
                  const SizedBox(height: 4),
                  Text(c.phone),
                  if (c.signals.isNotEmpty) ...[
                    const SizedBox(height: 12),
                    Text('Señales', style: theme.textTheme.labelLarge?.copyWith(color: gold)),
                    Text(c.signals),
                  ],
                  if (c.suggestedAction.isNotEmpty) ...[
                    const SizedBox(height: 8),
                    Text('Sugerido',
                        style: theme.textTheme.labelLarge?.copyWith(color: gold)),
                    Text(c.suggestedAction),
                  ],
                  const SizedBox(height: 16),
                  Text('Calificación', style: theme.textTheme.labelLarge),
                  const SizedBox(height: 6),
                  Wrap(spacing: 8, children: [
                    for (final g in const ['A', 'B', 'C', 'D'])
                      ChoiceChip(
                        label: Text(g),
                        selected: _grade == g,
                        onSelected: _saving ? null : (_) => setState(() => _grade = g),
                      ),
                  ]),
                ],
              ),
            ),
          ),
          SwitchListTile(
            contentPadding: EdgeInsets.zero,
            title: const Text('Agregar también al bloque de hoy'),
            value: _addToToday,
            onChanged: _saving ? null : (v) => setState(() => _addToToday = v),
          ),
          const SizedBox(height: 4),
          Row(children: [
            Expanded(
              child: FilledButton.icon(
                onPressed: _saving ? null : () => _qualify(whatsapp: false),
                icon: const Icon(Icons.call),
                label: const Text('Llamada'),
              ),
            ),
            const SizedBox(width: 12),
            Expanded(
              child: FilledButton.tonalIcon(
                onPressed: _saving ? null : () => _qualify(whatsapp: true),
                icon: const Icon(Icons.chat),
                label: const Text('WhatsApp'),
              ),
            ),
          ]),
          const SizedBox(height: 8),
          Center(
            child: _saving
                ? const Padding(
                    padding: EdgeInsets.all(8),
                    child: SizedBox(
                        width: 20, height: 20, child: CircularProgressIndicator(strokeWidth: 2)),
                  )
                : Row(
                    mainAxisAlignment: MainAxisAlignment.center,
                    children: [
                      TextButton.icon(
                        onPressed: _discard,
                        style: TextButton.styleFrom(
                            foregroundColor: theme.colorScheme.error),
                        icon: const Icon(Icons.block),
                        label: const Text('No agregar'),
                      ),
                      const SizedBox(width: 16),
                      TextButton.icon(
                        onPressed: _skip,
                        icon: const Icon(Icons.skip_next),
                        label: const Text('Saltar'),
                      ),
                    ],
                  ),
          ),
        ],
      ],
    );
  }
}
