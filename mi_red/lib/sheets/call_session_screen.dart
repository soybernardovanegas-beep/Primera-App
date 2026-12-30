import 'package:flutter/material.dart';
import 'package:shared_preferences/shared_preferences.dart';

import '../widgets/common.dart';
import 'sheets_api.dart';
import 'sheets_models.dart';
import 'sheets_widgets.dart';

/// Recuerda, por día, a quién ya registraste, borraste o saltaste en una
/// sesión, para que la siguiente siga desde donde quedaste.
class SessionMemory {
  static String _key(DateTime day, String kind) =>
      'sheets_sesion_${kind}_${day.year}-${day.month}-${day.day}';

  static Future<({Set<String> done, Set<String> skipped})> load(DateTime day) async {
    final prefs = await SharedPreferences.getInstance();
    // Se limpian los días anteriores para no acumular.
    for (final k in prefs.getKeys().where((k) => k.startsWith('sheets_sesion_'))) {
      if (!k.endsWith('_${day.year}-${day.month}-${day.day}')) await prefs.remove(k);
    }
    return (
      done: (prefs.getStringList(_key(day, 'hechos')) ?? const []).toSet(),
      skipped: (prefs.getStringList(_key(day, 'saltados')) ?? const []).toSet(),
    );
  }

  static Future<void> _add(DateTime day, String kind, String sno) async {
    final prefs = await SharedPreferences.getInstance();
    final list = prefs.getStringList(_key(day, kind)) ?? <String>[];
    if (!list.contains(sno)) await prefs.setStringList(_key(day, kind), [...list, sno]);
  }

  static Future<void> markDone(DateTime day, String sno) => _add(day, 'hechos', sno);
  static Future<void> markSkipped(DateTime day, String sno) => _add(day, 'saltados', sno);

  /// Quita a los ya contactados hoy (en la hoja o en esta app) y deja de
  /// últimos a los que saltaste.
  static List<SheetContact> order(
    List<SheetContact> list,
    DateTime today, {
    Set<String> done = const {},
    Set<String> skipped = const {},
  }) {
    final pending = list.where((c) => !c.contactedOn(today) && !done.contains(c.sno)).toList();
    return [
      ...pending.where((c) => !skipped.contains(c.sno)),
      ...pending.where((c) => skipped.contains(c.sno)),
    ];
  }
}

/// Sesión de llamadas: recorre la lista uno tras otro. Llamas (o escribes),
/// registras cómo te fue y pasa solo al siguiente.
class CallSessionScreen extends StatefulWidget {
  const CallSessionScreen({
    super.key,
    required this.api,
    required this.contacts,
    this.title = 'Sesión de llamadas',
    this.today,
  });

  final SheetsApi api;
  final List<SheetContact> contacts;
  final String title;

  /// Día de la sesión (para recordar a quién ya marcaste); por defecto, hoy.
  final DateTime? today;

  @override
  State<CallSessionScreen> createState() => _CallSessionScreenState();
}

class _CallSessionScreenState extends State<CallSessionScreen> {
  late final List<SheetContact> _queue = [...widget.contacts];
  int _index = 0;
  int _done = 0;
  int _answered = 0;
  bool _busy = false;

  SheetContact? get _current => _index < _queue.length ? _queue[_index] : null;

  DateTime get _day => DateUtils.dateOnly(widget.today ?? DateTime.now());

  Future<void> _contact({required bool whatsapp, bool justLog = false}) async {
    final c = _current;
    if (c == null || _busy) return;
    setState(() => _busy = true);
    final updated = justLog
        ? await showLogResultSheet(context, widget.api, c, whatsapp: whatsapp)
        : await contactAndLog(context, widget.api, c, whatsapp: whatsapp);
    if (!mounted) return;
    setState(() {
      _busy = false;
      if (updated != null) {
        SessionMemory.markDone(_day, c.sno);
        _done++;
        final answered = updated.answeredOn;
        if (answered != null && DateUtils.isSameDay(answered, DateTime.now())) _answered++;
        _index++;
      }
    });
  }

  void _skip() {
    final c = _current;
    if (c != null) SessionMemory.markSkipped(_day, c.sno);
    setState(() => _index++);
  }

  Future<void> _delete() async {
    final c = _current;
    if (c == null || _busy) return;
    final ok = await confirm(
      context,
      title: '¿Borrar a ${c.name}?',
      message: 'Se quita de "Contactos calificados". La fila completa queda '
          'copiada en la pestaña "Borrados" de la hoja, por si la necesitas.',
      action: 'Borrar',
    );
    if (!ok || !mounted) return;
    setState(() => _busy = true);
    try {
      await widget.api.delete(c);
      SessionMemory.markDone(_day, c.sno);
      if (!mounted) return;
      setState(() {
        _busy = false;
        // El siguiente pasa a ocupar su lugar.
        _queue.removeAt(_index);
      });
      showSnack(context, '${c.name} borrado');
    } catch (e) {
      if (!mounted) return;
      setState(() => _busy = false);
      showSnack(context, '$e');
    }
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final c = _current;
    final total = _queue.length;
    return Scaffold(
      appBar: AppBar(
        title: Text(widget.title),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(context).pop(_done),
            child: const Text('Terminar'),
          ),
        ],
      ),
      body: SafeArea(
        child: Padding(
          padding: const EdgeInsets.fromLTRB(16, 8, 16, 16),
          child: c == null
              ? _Finished(done: _done, answered: _answered, onClose: () => Navigator.of(context).pop(_done))
              : Column(
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: [
                    Text('${_index + 1} de $total', style: theme.textTheme.titleMedium?.copyWith(color: gold)),
                    const SizedBox(height: 6),
                    ClipRRect(
                      borderRadius: BorderRadius.circular(4),
                      child: LinearProgressIndicator(
                        value: total == 0 ? 0 : _index / total,
                        minHeight: 8,
                        color: gold,
                        backgroundColor: theme.colorScheme.outlineVariant,
                      ),
                    ),
                    const SizedBox(height: 8),
                    Wrap(spacing: 8, children: [
                      Pill(label: '✅ Registrados $_done', dense: false),
                      Pill(label: '🗣️ Conversaciones $_answered', dense: false),
                    ]),
                    const SizedBox(height: 12),
                    Expanded(
                      child: Card(
                        child: Padding(
                          padding: const EdgeInsets.all(20),
                          child: ListView(
                            children: [
                              Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
                                Expanded(
                                  child: Text(c.name,
                                      style: theme.textTheme.headlineSmall
                                          ?.copyWith(fontWeight: FontWeight.bold)),
                                ),
                                IconButton(
                                  tooltip: 'Borrar contacto',
                                  onPressed: _busy ? null : _delete,
                                  icon: Icon(Icons.delete_outline, color: theme.colorScheme.error),
                                ),
                              ]),
                              const SizedBox(height: 4),
                              Text(
                                [c.segment, c.city, if (c.grade.isNotEmpty) 'Calificación ${c.grade}']
                                    .where((s) => s.isNotEmpty)
                                    .join(' · '),
                                style: TextStyle(color: theme.colorScheme.outline),
                              ),
                              const SizedBox(height: 8),
                              Text(c.phone, style: theme.textTheme.titleMedium),
                              const SizedBox(height: 12),
                              Wrap(spacing: 6, runSpacing: 6, children: [
                                Pill(
                                  label: c.status.isEmpty ? 'Pendiente' : c.status,
                                  color: statusColor(c.status),
                                  dense: false,
                                ),
                                if (c.answersAtThisHour)
                                  const Pill(
                                      label: '⏰ Suele contestar a esta hora',
                                      color: Color(0xFF42A5F5),
                                      dense: false),
                              ]),
                              if (attemptsLabel(c) case final a?) ...[
                                const SizedBox(height: 10),
                                Text(a),
                              ],
                              if (c.suggestion.isNotEmpty) ...[
                                const SizedBox(height: 10),
                                Text('💡 ${c.suggestion}',
                                    style: const TextStyle(color: Color(0xFF42A5F5))),
                              ],
                              if (c.nextStep.isNotEmpty) ...[
                                const SizedBox(height: 10),
                                Text('➡️ ${c.nextStep}', style: const TextStyle(color: gold)),
                              ],
                              if (c.notes.isNotEmpty) ...[
                                const SizedBox(height: 16),
                                Text('Notas', style: theme.textTheme.labelLarge),
                                const SizedBox(height: 4),
                                Text(c.notes.length > 600 ? '…${c.notes.substring(c.notes.length - 600)}' : c.notes),
                              ],
                            ],
                          ),
                        ),
                      ),
                    ),
                    const SizedBox(height: 12),
                    Row(children: [
                      Expanded(
                        child: FilledButton.icon(
                          style: FilledButton.styleFrom(minimumSize: const Size.fromHeight(56)),
                          onPressed: _busy || c.phone.isEmpty ? null : () => _contact(whatsapp: false),
                          icon: const Icon(Icons.call),
                          label: const Text('Llamar'),
                        ),
                      ),
                      const SizedBox(width: 12),
                      Expanded(
                        child: FilledButton.tonalIcon(
                          style: FilledButton.styleFrom(minimumSize: const Size.fromHeight(56)),
                          onPressed: _busy || c.phone.isEmpty ? null : () => _contact(whatsapp: true),
                          icon: const Icon(Icons.chat),
                          label: const Text('WhatsApp'),
                        ),
                      ),
                    ]),
                    const SizedBox(height: 4),
                    Row(
                      mainAxisAlignment: MainAxisAlignment.spaceBetween,
                      children: [
                        TextButton.icon(
                          onPressed: _busy ? null : () => _contact(whatsapp: false, justLog: true),
                          icon: const Icon(Icons.edit_note),
                          label: const Text('Solo registrar'),
                        ),
                        TextButton.icon(
                          onPressed: _busy ? null : _skip,
                          icon: const Icon(Icons.skip_next),
                          label: const Text('Saltar'),
                        ),
                      ],
                    ),
                  ],
                ),
        ),
      ),
    );
  }
}

class _Finished extends StatelessWidget {
  const _Finished({required this.done, required this.answered, required this.onClose});

  final int done;
  final int answered;
  final VoidCallback onClose;

  @override
  Widget build(BuildContext context) => Center(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            const Icon(Icons.emoji_events_outlined, size: 64, color: gold),
            const SizedBox(height: 12),
            Text('¡Sesión terminada!', style: Theme.of(context).textTheme.headlineSmall),
            const SizedBox(height: 8),
            Text('Registraste $done y tuviste $answered '
                '${answered == 1 ? 'conversación' : 'conversaciones'}.'),
            const SizedBox(height: 20),
            FilledButton(onPressed: onClose, child: const Text('Volver a Hoy')),
          ],
        ),
      );
}
