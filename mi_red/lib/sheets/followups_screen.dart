import 'package:flutter/material.dart';

import '../widgets/common.dart';
import 'call_session_screen.dart';
import 'sheet_contact_screen.dart';
import 'sheets_api.dart';
import 'sheets_models.dart';
import 'sheets_widgets.dart';

const _answeredStatuses = ['Respondió', 'Interesado', 'Agendado'];

/// Si el contacto ya contestó alguna vez (o quedó con un estado de respuesta).
bool hasAnswered(SheetContact c) => c.answeredOn != null || _answeredStatuses.contains(c.status);

/// La última línea de las notas: "qué pasó" la última vez.
String lastNote(SheetContact c) {
  final lines = c.notes.split('\n').map((l) => l.trim()).where((l) => l.isNotEmpty).toList();
  return lines.isEmpty ? '' : lines.last;
}

/// Seguimientos pendientes, aparte de la sesión de llamadas: primero los que
/// contestaron (con qué pasó y el próximo paso), luego los que aún no responden.
class FollowUpsScreen extends StatefulWidget {
  const FollowUpsScreen({super.key, required this.api, required this.initial});

  final SheetsApi api;
  final TodayData initial;

  @override
  State<FollowUpsScreen> createState() => _FollowUpsScreenState();
}

class _FollowUpsScreenState extends State<FollowUpsScreen> {
  late TodayData _data = widget.initial;
  Set<String> _done = const {};
  Set<String> _skipped = const {};
  bool _loading = false;

  @override
  void initState() {
    super.initState();
    _loadMemory();
  }

  Future<void> _loadMemory() async {
    final m = await SessionMemory.load(_data.today);
    if (mounted) {
      setState(() {
        _done = m.done;
        _skipped = m.skipped;
      });
    }
  }

  Future<void> _reload() async {
    setState(() => _loading = true);
    try {
      final d = await widget.api.today();
      if (mounted) setState(() => _data = d);
    } catch (e) {
      if (mounted) showSnack(context, '$e');
    } finally {
      await _loadMemory();
      if (mounted) setState(() => _loading = false);
    }
  }

  List<SheetContact> get _pending =>
      SessionMemory.order(_data.followUps, _data.today, done: _done, skipped: _skipped);

  Future<void> _session(List<SheetContact> list, String title) async {
    await Navigator.of(context).push(MaterialPageRoute(
        builder: (_) => CallSessionScreen(api: widget.api, contacts: list, title: title, today: _data.today)));
    _reload();
  }

  Future<void> _open(SheetContact c) async {
    await Navigator.of(context)
        .push(MaterialPageRoute(builder: (_) => SheetContactScreen(api: widget.api, contact: c)));
    _reload();
  }

  Future<void> _contact(SheetContact c, {required bool whatsapp}) async {
    final updated = await contactAndLog(context, widget.api, c, whatsapp: whatsapp);
    if (updated != null) {
      await SessionMemory.markDone(_data.today, c.sno);
      _reload();
    }
  }

  Widget _card(SheetContact c) {
    final theme = Theme.of(context);
    final note = lastNote(c);
    final due = c.nextFollowUp;
    return Card(
      child: InkWell(
        onTap: () => _open(c),
        child: Padding(
          padding: const EdgeInsets.fromLTRB(16, 12, 8, 8),
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Row(children: [
              Expanded(child: Text(c.name, style: theme.textTheme.titleMedium)),
              Pill(label: c.status.isEmpty ? 'Pendiente' : c.status, color: statusColor(c.status)),
            ]),
            if (c.nextStep.isNotEmpty || due != null)
              Padding(
                padding: const EdgeInsets.only(top: 4),
                child: Text(
                  [if (c.nextStep.isNotEmpty) '➡️ ${c.nextStep}', if (due != null) followUpLabel(due)].join(' · '),
                  style: TextStyle(color: due != null && isOverdue(due) ? theme.colorScheme.error : gold),
                ),
              ),
            if (note.isNotEmpty)
              Padding(
                padding: const EdgeInsets.only(top: 4),
                child: Text(note, maxLines: 3, overflow: TextOverflow.ellipsis),
              ),
            if (_skipped.contains(c.sno))
              Padding(
                padding: const EdgeInsets.only(top: 4),
                child: Text('Lo saltaste hoy', style: TextStyle(color: theme.colorScheme.outline)),
              ),
            Row(mainAxisAlignment: MainAxisAlignment.end, children: [
              if (c.phone.isNotEmpty) ...[
                IconButton(
                  tooltip: 'Llamar',
                  icon: const Icon(Icons.call_outlined),
                  onPressed: () => _contact(c, whatsapp: false),
                ),
                IconButton(
                  tooltip: 'WhatsApp',
                  icon: const Icon(Icons.chat_outlined),
                  onPressed: () => _contact(c, whatsapp: true),
                ),
              ],
            ]),
          ]),
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final pending = _pending;
    final answered = pending.where(hasAnswered).toList();
    final waiting = pending.where((c) => !hasAnswered(c)).toList();
    final muted = TextStyle(color: Theme.of(context).colorScheme.outline);
    return Scaffold(
      appBar: AppBar(title: const Text('Seguimientos')),
      body: RefreshIndicator(
        onRefresh: _reload,
        child: ListView(padding: const EdgeInsets.fromLTRB(16, 8, 16, 32), children: [
          if (_loading) const LinearProgressIndicator(minHeight: 2),
          if (pending.isEmpty)
            const EmptyState(icon: Icons.task_alt, message: 'No te quedan seguimientos para hoy. ✅')
          else
            FilledButton.icon(
              style: FilledButton.styleFrom(minimumSize: const Size.fromHeight(52)),
              onPressed: () => _session(pending, 'Seguimientos'),
              icon: const Icon(Icons.play_arrow),
              label: Text('Llamar seguimientos (${pending.length})'),
            ),
          if (answered.isNotEmpty) ...[
            const SizedBox(height: 16),
            Row(children: [
              Expanded(child: Text('Contestaron (${answered.length})', style: Theme.of(context).textTheme.titleMedium)),
              TextButton(onPressed: () => _session(answered, 'Los que contestaron'), child: const Text('Llamar solo estos')),
            ]),
            Text('Qué pasó la última vez y qué sigue.', style: muted),
            for (final c in answered) _card(c),
          ],
          if (waiting.isNotEmpty) ...[
            const SizedBox(height: 16),
            Text('Aún sin respuesta (${waiting.length})', style: Theme.of(context).textTheme.titleMedium),
            Text('Volver a intentar.', style: muted),
            for (final c in waiting) _card(c),
          ],
        ]),
      ),
    );
  }
}
