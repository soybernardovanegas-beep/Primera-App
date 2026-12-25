import 'package:flutter/material.dart';
import 'package:intl/intl.dart';

import '../widgets/common.dart';
import 'sheets_api.dart';
import 'sheets_models.dart';

const _green = Color(0xFF2EBD85);

/// Acciones que se usan mucho, para no escribirlas.
const quickActions = [
  'Llamar',
  'Escribirle por WhatsApp',
  'Enviarle el video',
  'Enviarle un testimonio',
  'Invitarlo a la presentación',
  'Preguntar cómo le fue',
  'Cerrar la inscripción',
];

/// "Hoy", "Mañana", "Ayer", "Atrasada: lun 21 dic" o "vie 26 dic", con la hora si la tiene.
String actionWhen(NextAction a, DateTime today) {
  final d = DateTime(a.date.year, a.date.month, a.date.day);
  final diff = d.difference(DateTime(today.year, today.month, today.day)).inDays;
  final day = switch (diff) {
    0 => 'Hoy',
    1 => 'Mañana',
    -1 => 'Ayer',
    _ => DateFormat('EEE d MMM', 'es').format(d),
  };
  final time = a.time.isEmpty ? '' : ' · ${timeLabel(a.when)}';
  return '${a.done ? '' : diff < 0 ? 'Atrasada: ' : ''}$day$time';
}

/// Crea o edita una acción de un contacto. Devuelve la acción guardada.
Future<NextAction?> showActionEditor(
  BuildContext context,
  SheetsApi api, {
  SheetContact? contact,
  NextAction? initial,
  DateTime? now,
}) =>
    showModalBottomSheet<NextAction>(
      context: context,
      isScrollControlled: true,
      builder: (_) => _ActionForm(api: api, contact: contact, initial: initial, now: now ?? DateTime.now()),
    );

class _ActionForm extends StatefulWidget {
  const _ActionForm({required this.api, required this.contact, required this.initial, required this.now});

  final SheetsApi api;
  final SheetContact? contact;
  final NextAction? initial;
  final DateTime now;

  @override
  State<_ActionForm> createState() => _ActionFormState();
}

class _ActionFormState extends State<_ActionForm> {
  late final _text = TextEditingController(text: widget.initial?.text ?? '');
  late DateTime _date = widget.initial?.date ?? _today.add(const Duration(days: 1));
  late TimeOfDay? _time = _parseTime(widget.initial?.time ?? '');
  bool _saving = false;

  DateTime get _today => DateTime(widget.now.year, widget.now.month, widget.now.day);

  static TimeOfDay? _parseTime(String t) {
    final m = RegExp(r'^(\d{1,2}):(\d{2})$').firstMatch(t);
    return m == null ? null : TimeOfDay(hour: int.parse(m.group(1)!), minute: int.parse(m.group(2)!));
  }

  @override
  void dispose() {
    _text.dispose();
    super.dispose();
  }

  bool _isDay(int days) => _date == _today.add(Duration(days: days));

  Future<void> _pickDate() async {
    final d = await showDatePicker(
      context: context,
      initialDate: _date.isBefore(_today) ? _today : _date,
      firstDate: _today.subtract(const Duration(days: 30)),
      lastDate: _today.add(const Duration(days: 730)),
    );
    if (d != null) setState(() => _date = DateTime(d.year, d.month, d.day));
  }

  Future<void> _pickTime() async {
    final t = await showTimePicker(context: context, initialTime: _time ?? const TimeOfDay(hour: 9, minute: 0));
    if (t != null) setState(() => _time = t);
  }

  Future<void> _save() async {
    final text = _text.text.trim();
    if (text.isEmpty) {
      showSnack(context, 'Escribe la acción');
      return;
    }
    setState(() => _saving = true);
    try {
      final t = _time;
      final a = await widget.api.saveAction(
        id: widget.initial?.id ?? '',
        contact: widget.contact,
        text: text,
        date: _date,
        time: t == null ? '' : '${t.hour.toString().padLeft(2, '0')}:${t.minute.toString().padLeft(2, '0')}',
      );
      if (mounted) Navigator.pop(context, a);
    } catch (e) {
      if (mounted) {
        setState(() => _saving = false);
        showSnack(context, '$e');
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final c = widget.contact;
    final t = _time;
    return Padding(
      padding: EdgeInsets.fromLTRB(16, 16, 16, 16 + MediaQuery.of(context).viewInsets.bottom),
      child: SingleChildScrollView(
        child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          Text(
            widget.initial != null
                ? 'Editar acción'
                : c == null
                    ? 'Nueva acción'
                    : 'Próxima acción con ${c.firstName.isNotEmpty ? c.firstName : c.name}',
            style: Theme.of(context).textTheme.titleLarge,
          ),
          const SizedBox(height: 12),
          TextField(
            controller: _text,
            autofocus: widget.initial == null,
            textCapitalization: TextCapitalization.sentences,
            decoration: const InputDecoration(labelText: '¿Qué vas a hacer?'),
            onChanged: (_) => setState(() {}),
          ),
          const SizedBox(height: 8),
          Wrap(spacing: 6, runSpacing: 6, children: [
            for (final q in quickActions)
              ChoiceChip(
                label: Text(q),
                selected: _text.text.trim() == q,
                onSelected: (_) => setState(() => _text.text = q),
              ),
          ]),
          const SizedBox(height: 16),
          Text('¿Cuándo?', style: Theme.of(context).textTheme.titleSmall),
          const SizedBox(height: 6),
          Wrap(spacing: 6, runSpacing: 6, children: [
            for (final (label, days) in const [('Hoy', 0), ('Mañana', 1), ('En 3 días', 3), ('En 1 semana', 7)])
              ChoiceChip(
                label: Text(label),
                selected: _isDay(days),
                onSelected: (_) => setState(() => _date = _today.add(Duration(days: days))),
              ),
            ActionChip(
              avatar: const Icon(Icons.event_outlined, size: 18),
              label: Text(DateFormat("EEE d 'de' MMM", 'es').format(_date)),
              onPressed: _pickDate,
            ),
          ]),
          const SizedBox(height: 6),
          Row(children: [
            const Icon(Icons.schedule, size: 20),
            const SizedBox(width: 8),
            Expanded(child: Text(t == null ? 'Sin hora' : t.format(context))),
            if (t != null) TextButton(onPressed: () => setState(() => _time = null), child: const Text('Quitar')),
            TextButton(onPressed: _pickTime, child: Text(t == null ? 'Poner hora' : 'Cambiar')),
          ]),
          const SizedBox(height: 12),
          FilledButton(onPressed: _saving ? null : _save, child: const Text('Guardar')),
        ]),
      ),
    );
  }
}

/// Fila de una acción: casilla de hecha, cuándo, y menú para posponer, editar o borrar.
class ActionTile extends StatelessWidget {
  const ActionTile({
    super.key,
    required this.api,
    required this.action,
    required this.onChanged,
    required this.today,
    this.contact,
    this.showContact = false,
    this.onOpenContact,
  });

  final SheetsApi api;
  final NextAction action;
  final VoidCallback onChanged;
  final DateTime today;
  final SheetContact? contact;
  final bool showContact;
  final VoidCallback? onOpenContact;

  Future<void> _run(BuildContext context, Future<void> Function() f, String msg) async {
    try {
      await f();
      if (context.mounted) showSnack(context, msg);
      onChanged();
    } catch (e) {
      if (context.mounted) showSnack(context, '$e');
    }
  }

  Future<void> _postpone(BuildContext context, int days) {
    final base = action.overdue(today) ? DateTime(today.year, today.month, today.day) : action.date;
    return _run(
      context,
      () => api.saveAction(id: action.id, text: action.text, date: base.add(Duration(days: days)), time: action.time),
      days == 1 ? 'Pasada a mañana' : 'Pasada $days días',
    );
  }

  @override
  Widget build(BuildContext context) {
    final a = action;
    final overdue = a.overdue(today);
    final outline = Theme.of(context).colorScheme.outline;
    return ListTile(
      contentPadding: EdgeInsets.zero,
      leading: Checkbox(
        value: a.done,
        activeColor: _green,
        onChanged: (v) => _run(
          context,
          () => api.completeAction(a, done: v == true),
          v == true ? 'Hecho ✅' : 'Vuelve a estar pendiente',
        ),
      ),
      title: Text(
        showContact && a.contactName.isNotEmpty ? '${a.contactName}: ${a.text}' : a.text,
        style: a.done ? TextStyle(decoration: TextDecoration.lineThrough, color: outline) : null,
      ),
      subtitle: Text(
        a.done && a.doneAt != null ? 'Hecha ${DateFormat('d MMM', 'es').format(a.doneAt!)}' : actionWhen(a, today),
        style: TextStyle(color: overdue ? Theme.of(context).colorScheme.error : null),
      ),
      onTap: onOpenContact,
      trailing: a.done
          ? null
          : Wrap(children: [
              if (showContact && a.phone.isNotEmpty)
                IconButton(
                  tooltip: 'WhatsApp',
                  icon: const Icon(Icons.chat_outlined, color: _green),
                  onPressed: () => whatsappPhone(context, a.phone),
                ),
              PopupMenuButton<String>(
                tooltip: 'Opciones de la acción',
                onSelected: (v) async {
                  switch (v) {
                    case 'manana':
                      await _postpone(context, 1);
                    case 'semana':
                      await _postpone(context, 7);
                    case 'editar':
                      final saved = await showActionEditor(context, api, contact: contact, initial: a, now: today);
                      if (saved != null) onChanged();
                    case 'borrar':
                      if (!await confirm(context, title: '¿Borrar esta acción?')) return;
                      if (context.mounted) await _run(context, () => api.deleteAction(a), 'Borrada');
                  }
                },
                itemBuilder: (_) => const [
                  PopupMenuItem(value: 'manana', child: Text('Pasar a mañana')),
                  PopupMenuItem(value: 'semana', child: Text('Pasar 1 semana')),
                  PopupMenuItem(value: 'editar', child: Text('Editar')),
                  PopupMenuItem(value: 'borrar', child: Text('Borrar')),
                ],
              ),
            ]),
    );
  }
}

/// Sección "Próximas acciones" de la ficha de un contacto.
class ContactActionsCard extends StatefulWidget {
  const ContactActionsCard({super.key, required this.api, required this.contact, this.now, this.onChanged});

  final SheetsApi api;
  final SheetContact contact;
  final DateTime? now;

  /// Se llama cuando algo cambia (por ejemplo, para recargar la ficha y ver la nota de "Hecho").
  final VoidCallback? onChanged;

  @override
  State<ContactActionsCard> createState() => _ContactActionsCardState();
}

class _ContactActionsCardState extends State<ContactActionsCard> {
  ({List<NextAction> pending, List<NextAction> done})? _data;
  String? _error;
  bool _showDone = false;

  DateTime get _today => widget.now ?? DateTime.now();

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final d = await widget.api.actions(contact: widget.contact);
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

  void _changed() {
    _load();
    widget.onChanged?.call();
  }

  Future<void> _add() async {
    final a = await showActionEditor(context, widget.api, contact: widget.contact, now: _today);
    if (a == null) return;
    if (mounted) showSnack(context, 'Acción guardada para ${actionWhen(a, _today).toLowerCase()}');
    _load();
  }

  @override
  Widget build(BuildContext context) {
    final d = _data;
    return SectionCard(
      title: 'Próximas acciones',
      icon: Icons.checklist,
      child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
        if (d == null)
          Padding(
            padding: const EdgeInsets.all(8),
            child: Center(
              child: _error == null
                  ? const SizedBox(width: 20, height: 20, child: CircularProgressIndicator(strokeWidth: 2))
                  : Text(_error!),
            ),
          )
        else ...[
          if (d.pending.isEmpty)
            Text('Sin acciones pendientes. Agrega qué vas a hacer con esta persona y cuándo.',
                style: TextStyle(color: Theme.of(context).colorScheme.outline)),
          for (final a in d.pending)
            ActionTile(api: widget.api, action: a, contact: widget.contact, today: _today, onChanged: _changed),
          if (d.done.isNotEmpty)
            Align(
              alignment: Alignment.centerLeft,
              child: TextButton(
                onPressed: () => setState(() => _showDone = !_showDone),
                child: Text(_showDone ? 'Ocultar las hechas' : 'Ver las hechas (${d.done.length})'),
              ),
            ),
          if (_showDone)
            for (final a in d.done)
              ActionTile(api: widget.api, action: a, contact: widget.contact, today: _today, onChanged: _changed),
        ],
        const SizedBox(height: 4),
        OutlinedButton.icon(onPressed: _add, icon: const Icon(Icons.add_task), label: const Text('Agregar acción')),
      ]),
    );
  }
}

/// Tarjeta de Hoy con las acciones que tocan hoy y las atrasadas.
class TodayActionsCard extends StatelessWidget {
  const TodayActionsCard({
    super.key,
    required this.api,
    required this.actions,
    required this.today,
    required this.onChanged,
    required this.onOpenContact,
  });

  final SheetsApi api;
  final List<NextAction> actions;
  final DateTime today;
  final VoidCallback onChanged;
  final void Function(NextAction a) onOpenContact;

  @override
  Widget build(BuildContext context) {
    if (actions.isEmpty) return const SizedBox.shrink();
    final late = actions.where((a) => a.overdue(today)).length;
    return SectionCard(
      title: 'Tus acciones de hoy',
      icon: Icons.checklist,
      subtitle: late == 0 ? null : late == 1 ? '1 atrasada' : '$late atrasadas',
      child: Column(children: [
        for (final a in actions.take(12))
          ActionTile(
            api: api,
            action: a,
            today: today,
            showContact: true,
            onChanged: onChanged,
            onOpenContact: a.sno.isEmpty ? null : () => onOpenContact(a),
          ),
        if (actions.length > 12)
          Text('Y ${actions.length - 12} más.', style: TextStyle(color: Theme.of(context).colorScheme.outline)),
      ]),
    );
  }
}
