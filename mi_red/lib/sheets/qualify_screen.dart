import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:intl/intl.dart';

import '../widgets/common.dart';
import 'sheets_api.dart';
import 'sheets_models.dart';
import 'today_screen.dart' show sheetsErrorView;

enum _Kind { qualified, discarded, skipped }

/// Lo que se hizo con un contacto, para volver a él o deshacerlo.
class _Step {
  _Step(this.contact, this.kind, {this.before = const {}});

  /// El contacto como quedó (o como estaba, si se saltó).
  SheetContact contact;
  _Kind kind;

  /// Valores de la hoja antes de calificar (para deshacer).
  Map<String, dynamic> before;
}

/// Calificar: uno por uno, los contactos sin Acción (columna P), por
/// prioridad. Marcar Llamada o WhatsApp es calificarlo, igual que editar la
/// columna P a mano; los calificados entran primero a los bloques. Se puede
/// volver al contacto anterior y deshacer lo último.
class QualifyScreen extends StatefulWidget {
  const QualifyScreen({super.key, required this.api});

  final SheetsApi api;

  @override
  State<QualifyScreen> createState() => _QualifyScreenState();
}

class _QualifyScreenState extends State<QualifyScreen> {
  final List<SheetContact> _queue = [];
  final List<_Step> _history = [];

  /// Pasos posteriores al que se está revisando (al volver con "Anterior").
  final List<_Step> _forward = [];
  _Step? _revisit;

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

  /// Sugerencias de Gemini ya pedidas, por SNo.
  final Map<String, QualifySuggestion> _suggestions = {};
  bool _asking = false;

  Future<void> _askGemini() async {
    final c = _current;
    if (c == null) return;
    setState(() => _asking = true);
    try {
      final s = await widget.api.suggestQualification(c);
      if (!mounted) return;
      setState(() {
        _suggestions[c.sno] = s;
        if (s.grade.isNotEmpty && _current?.sno == c.sno) _grade = s.grade;
      });
    } catch (e) {
      if (mounted) showSnack(context, '$e');
    } finally {
      if (mounted) setState(() => _asking = false);
    }
  }

  @override
  void initState() {
    super.initState();
    _loadMore();
  }

  SheetContact? get _current =>
      _revisit?.contact ?? (_queue.isEmpty ? null : _queue.first);

  Future<void> _loadMore() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final page = await widget.api.toQualify(offset: _skipped);
      if (!mounted) return;
      setState(() {
        final known = {for (final c in _queue) c.sno};
        _queue.addAll(page.contacts.where((c) => !known.contains(c.sno)));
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

  /// Después de decidir: sigue con los revisados pendientes o con la fila.
  void _advance() {
    _revisit = _forward.isEmpty ? null : _forward.removeLast();
    _grade = _current?.grade;
    if (_queue.length < 5 && !_exhausted && !_loading) _loadMore();
  }

  /// Saca el contacto actual de la fila (o del modo revisión) y deja el paso.
  void _record(_Step step) {
    final revisit = _revisit;
    if (revisit != null) {
      _history.add(step);
    } else {
      _queue.removeAt(0);
      _history.add(step);
    }
  }

  void _adjustFor(_Kind? from, _Kind to) {
    if (from == to) return;
    switch (from) {
      case _Kind.qualified:
        _qualified--;
      case _Kind.discarded:
        _discarded--;
      case _Kind.skipped:
        _skipped--;
      case null:
        break;
    }
    // Saltar no lo saca de la lista de la hoja; calificar o descartar sí.
    final wasPending = from == null || from == _Kind.skipped;
    switch (to) {
      case _Kind.qualified:
        _qualified++;
        if (wasPending) _total--;
      case _Kind.discarded:
        _discarded++;
        if (wasPending) _total--;
      case _Kind.skipped:
        _skipped++;
        if (!wasPending) _total++;
    }
    if (_total < 0) _total = 0;
  }

  Future<void> _run(Future<void> Function() work) async {
    setState(() => _saving = true);
    try {
      await work();
    } catch (e) {
      if (mounted) showSnack(context, '$e');
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  Future<void> _qualify({required bool whatsapp}) => _run(() async {
        final c = _current!;
        final prev = _revisit;
        var before = <String, dynamic>{};
        if (prev?.kind == _Kind.discarded) await widget.api.restore(c);
        final grade = _grade;
        final r = await widget.api.qualify(
          c,
          whatsapp: whatsapp,
          grade: grade != null && grade.isNotEmpty && grade != c.grade ? grade : null,
          addToToday: _addToToday,
        );
        // Al recalificar se conserva lo que había antes de la primera vez.
        before = {...r.before, if (prev?.kind == _Kind.qualified) ...prev!.before};
        if (!mounted) return;
        setState(() {
          _adjustFor(prev?.kind, _Kind.qualified);
          _record(_Step(r.contact, _Kind.qualified, before: before));
          _advance();
        });
        showSnack(context,
            '${c.name}: ${whatsapp ? 'WhatsApp' : 'Llamada'}${_addToToday ? ' · en el bloque de hoy' : ''}');
      });

  Future<void> _discard() => _run(() async {
        final c = _current!;
        final prev = _revisit;
        if (prev?.kind == _Kind.discarded) {
          setState(() {
            _record(prev!);
            _advance();
          });
          return;
        }
        if (prev?.kind == _Kind.qualified) await widget.api.undoQualify(c, prev!.before);
        await widget.api.discard(c);
        if (!mounted) return;
        setState(() {
          _adjustFor(prev?.kind, _Kind.discarded);
          _record(_Step(c, _Kind.discarded));
          _advance();
        });
        showSnack(context, '${c.name}: no agregar (pestaña Descartados)');
      });

  void _skip() => setState(() {
        final prev = _revisit;
        if (prev != null) {
          _record(prev); // se queda como estaba
        } else {
          final c = _queue.first;
          _adjustFor(null, _Kind.skipped);
          _record(_Step(c, _Kind.skipped));
        }
        _advance();
      });

  /// Vuelve al contacto anterior (para revisarlo o cambiar lo que se eligió).
  void _previous() => setState(() {
        if (_history.isEmpty) return;
        final revisit = _revisit;
        if (revisit != null) _forward.add(revisit);
        _revisit = _history.removeLast();
        _grade = _revisit!.contact.grade;
      });

  /// Deshace lo último (o lo que se está revisando) en la hoja.
  Future<void> _undo() => _run(() async {
        final step = _revisit ?? (_history.isEmpty ? null : _history.last);
        if (step == null) return;
        var contact = step.contact;
        switch (step.kind) {
          case _Kind.qualified:
            contact = await widget.api.undoQualify(contact, step.before);
          case _Kind.discarded:
            await widget.api.restore(contact);
          case _Kind.skipped:
            break;
        }
        if (!mounted) return;
        setState(() {
          if (_revisit == null) _history.removeLast();
          _revisit = null;
          // Los pasos que venían después vuelven al historial, en orden.
          _history.addAll(_forward.reversed);
          _forward.clear();
          switch (step.kind) {
            case _Kind.qualified:
              _qualified--;
              _total++;
            case _Kind.discarded:
              _discarded--;
              _total++;
            case _Kind.skipped:
              _skipped--;
          }
          _queue.insert(0, contact);
          _grade = contact.grade;
        });
        showSnack(context, 'Deshecho: ${contact.name}');
      });

  String? _revisitLabel(_Step s) => switch (s.kind) {
        _Kind.qualified => 'Ya calificado: ${s.contact.action}. Puedes cambiarlo.',
        _Kind.discarded => 'Lo marcaste "No agregar". Puedes cambiarlo.',
        _Kind.skipped => 'Lo saltaste.',
      };

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final c = _current;
    final revisit = _revisit;
    final pending = NumberFormat.decimalPattern('es').format(_total);
    final canUndo = !_saving && (revisit != null || _history.isNotEmpty);
    final suggestion = c == null ? null : _suggestions[c.sno];
    return ListView(
      // Sin rebote: si todo cabe en pantalla, deslizar hacia arriba salta.
      physics: const ClampingScrollPhysics(),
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
        const SizedBox(height: 4),
        Row(children: [
          TextButton.icon(
            onPressed: !_saving && _history.isNotEmpty ? _previous : null,
            icon: const Icon(Icons.arrow_back),
            label: const Text('Anterior'),
          ),
          const Spacer(),
          TextButton.icon(
            onPressed: canUndo ? _undo : null,
            icon: const Icon(Icons.undo),
            label: const Text('Deshacer'),
          ),
        ]),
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
          if (revisit != null)
            Card(
              color: theme.colorScheme.secondaryContainer,
              child: ListTile(
                leading: const Icon(Icons.history),
                title: Text(_revisitLabel(revisit) ?? ''),
              ),
            ),
          _SwipeCard(
            key: ValueKey('swipe-${c.sno}'),
            enabled: !_saving,
            onRight: () => _qualify(whatsapp: false),
            onLeft: () => _qualify(whatsapp: true),
            onUp: _skip,
            child: Card(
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
                  const SizedBox(height: 12),
                  if (suggestion == null)
                    OutlinedButton.icon(
                      onPressed: _asking || _saving ? null : _askGemini,
                      icon: _asking
                          ? const SizedBox(
                              width: 16, height: 16, child: CircularProgressIndicator(strokeWidth: 2))
                          : const Icon(Icons.auto_awesome, color: gold),
                      label: Text(_asking ? 'Gemini está pensando…' : 'Sugerencia de Gemini'),
                    )
                  else
                    _SuggestionBox(
                      suggestion: suggestion,
                      onUse: _saving
                          ? null
                          : () {
                              if (suggestion.grade.isNotEmpty) setState(() => _grade = suggestion.grade);
                              _qualify(whatsapp: suggestion.whatsapp);
                            },
                    ),
                ],
              ),
            ),
          ),
          ),
          Padding(
            padding: const EdgeInsets.only(top: 4),
            child: Text('Desliza la tarjeta: → Llamada · ← WhatsApp · ↑ Saltar',
                textAlign: TextAlign.center,
                style: theme.textTheme.bodySmall?.copyWith(color: theme.colorScheme.outline)),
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
                        label: Text(revisit == null ? 'Saltar' : 'Siguiente'),
                      ),
                    ],
                  ),
          ),
        ],
      ],
    );
  }
}

/// Lo que sugiere Gemini, con el mensaje listo para copiar.
class _SuggestionBox extends StatelessWidget {
  const _SuggestionBox({required this.suggestion, required this.onUse});

  final QualifySuggestion suggestion;
  final VoidCallback? onUse;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final s = suggestion;
    return Container(
      padding: const EdgeInsets.all(12),
      decoration: BoxDecoration(
        color: gold.withValues(alpha: 0.12),
        borderRadius: BorderRadius.circular(12),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            '✨ Gemini sugiere: ${s.grade.isEmpty ? '' : '${s.grade} · '}${s.whatsapp ? 'WhatsApp' : 'Llamada'}',
            style: theme.textTheme.titleSmall,
          ),
          if (s.reason.isNotEmpty) ...[
            const SizedBox(height: 4),
            Text(s.reason, style: theme.textTheme.bodySmall),
          ],
          if (s.message.isNotEmpty) ...[
            const SizedBox(height: 8),
            Text('"${s.message}"', style: const TextStyle(fontStyle: FontStyle.italic)),
          ],
          const SizedBox(height: 4),
          Wrap(spacing: 8, children: [
            if (s.message.isNotEmpty)
              TextButton.icon(
                onPressed: () async {
                  await Clipboard.setData(ClipboardData(text: s.message));
                  if (context.mounted) showSnack(context, 'Mensaje copiado');
                },
                icon: const Icon(Icons.copy, size: 18),
                label: const Text('Copiar mensaje'),
              ),
            FilledButton.tonal(onPressed: onUse, child: const Text('Usar sugerencia')),
          ]),
        ],
      ),
    );
  }
}

/// Tarjeta que se desliza: derecha, izquierda o arriba.
class _SwipeCard extends StatefulWidget {
  const _SwipeCard({
    super.key,
    required this.child,
    required this.enabled,
    required this.onRight,
    required this.onLeft,
    required this.onUp,
  });

  final Widget child;
  final bool enabled;
  final VoidCallback onRight;
  final VoidCallback onLeft;
  final VoidCallback onUp;

  @override
  State<_SwipeCard> createState() => _SwipeCardState();
}

class _SwipeCardState extends State<_SwipeCard> {
  static const _threshold = 110.0;
  Offset _offset = Offset.zero;

  String? get _hint {
    if (_offset.dy < -_threshold / 2 && _offset.dy.abs() > _offset.dx.abs()) return '⏭ Saltar';
    if (_offset.dx > _threshold / 2) return '📞 Llamada';
    if (_offset.dx < -_threshold / 2) return '💬 WhatsApp';
    return null;
  }

  void _end(DragEndDetails _) {
    final o = _offset;
    setState(() => _offset = Offset.zero);
    if (o.dy < -_threshold && o.dy.abs() > o.dx.abs()) {
      widget.onUp();
    } else if (o.dx > _threshold) {
      widget.onRight();
    } else if (o.dx < -_threshold) {
      widget.onLeft();
    }
  }

  @override
  Widget build(BuildContext context) {
    final hint = _hint;
    return GestureDetector(
      onPanUpdate: widget.enabled
          ? (d) => setState(() => _offset += d.delta)
          : null,
      onPanEnd: widget.enabled ? _end : null,
      child: Stack(
        children: [
          Transform.translate(
            offset: _offset,
            child: Transform.rotate(angle: _offset.dx / 1500, child: widget.child),
          ),
          if (hint != null)
            Positioned.fill(
              child: IgnorePointer(
                child: Center(
                  child: Container(
                    padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 10),
                    decoration: BoxDecoration(
                      color: Colors.black.withValues(alpha: 0.7),
                      borderRadius: BorderRadius.circular(24),
                    ),
                    child: Text(hint,
                        style: const TextStyle(color: Colors.white, fontSize: 20, fontWeight: FontWeight.bold)),
                  ),
                ),
              ),
            ),
        ],
      ),
    );
  }
}
