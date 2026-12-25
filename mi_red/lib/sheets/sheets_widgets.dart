import 'dart:async';

import 'package:flutter/material.dart';
import 'package:intl/intl.dart';
import 'package:url_launcher/url_launcher.dart';

import '../services/calendar_links.dart';
import '../widgets/common.dart';
import 'sheets_api.dart';
import 'sheets_models.dart';
import 'sheets_native.dart';
import 'sheets_reminders.dart';

/// Color de cada estado de la columna "Estado" de la hoja.
Color statusColor(String status) => switch (status) {
      'Contactado' => const Color(0xFF42A5F5),
      'No contesta' => const Color(0xFFFFA726),
      'Respondió' => const Color(0xFF26C6DA),
      'Interesado' => const Color(0xFF66BB6A),
      'Agendado' => const Color(0xFFAB47BC),
      'Inscrito' => const Color(0xFF26A69A),
      'No interesado' => const Color(0xFFEF5350),
      'Número equivocado' => const Color(0xFFEF5350),
      _ => const Color(0xFF90A4AE),
    };

String shortDate(DateTime d) => DateFormat('d MMM', 'es').format(d);

/// "1 llamada", "3 llamadas".
String plural(int n, String one, String many) => '$n ${n == 1 ? one : many}';

/// true si la fecha ya pasó (antes de hoy).
bool isOverdue(DateTime d) {
  final now = DateTime.now();
  return d.isBefore(DateTime(now.year, now.month, now.day));
}

/// Fecha de seguimiento: "Viernes 18 dic" o "Vencido · Viernes 18 dic".
String followUpLabel(DateTime d) =>
    '${isOverdue(d) ? 'Vencido · ' : ''}${appointmentLabel(d, withTime: false)}';

/// Resumen de intentos: "No contestó 2 veces (20/12, 21/12)".
String? attemptsLabel(SheetContact c) {
  final parts = <String>[
    if (c.calls > 0) plural(c.calls, 'llamada', 'llamadas'),
    if (c.whatsapps > 0) '${c.whatsapps} WhatsApp',
    if (c.noAnswerCount > 0)
      'no contestó ${c.noAnswerCount} ${c.noAnswerCount == 1 ? 'vez' : 'veces'}'
          '${c.noAnswerDates.isEmpty ? '' : ' (${c.noAnswerDates})'}',
    if (c.answeredOn != null) 'contestó el ${shortDate(c.answeredOn!)}',
  ];
  if (parts.isEmpty) return null;
  final text = parts.join(' · ');
  return text[0].toUpperCase() + text.substring(1);
}

/// Tarjeta de un contacto en "Hoy" y en la búsqueda.
class SheetContactCard extends StatelessWidget {
  const SheetContactCard({
    super.key,
    required this.contact,
    required this.onTap,
    required this.onCall,
    required this.onWhatsapp,
    this.done = false,
    this.showFollowUp = false,
    this.onDelete,
    this.onNotInterested,
  });

  final SheetContact contact;
  final VoidCallback onTap;
  final VoidCallback onCall;
  final VoidCallback onWhatsapp;

  /// Si se dan, el menú ⋮ de la tarjeta ofrece "No está interesado" y
  /// "Borrar contacto".
  final VoidCallback? onDelete;
  final VoidCallback? onNotInterested;
  final bool done;
  final bool showFollowUp;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final c = contact;
    final attempts = attemptsLabel(c);
    final followUp = c.nextFollowUp;
    const green = Color(0xFF2EBD85);
    return Opacity(
      opacity: done ? 0.55 : 1,
      child: Card(
        clipBehavior: Clip.antiAlias,
        child: InkWell(
          onTap: onTap,
          child: Padding(
            padding: const EdgeInsets.fromLTRB(16, 12, 8, 10),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  children: [
                    if (done) ...[
                      const Icon(Icons.check_circle, color: green, size: 20),
                      const SizedBox(width: 6),
                    ],
                    Expanded(
                      child: Text(
                        c.name,
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                        style: theme.textTheme.titleMedium
                            ?.copyWith(fontWeight: FontWeight.w600),
                      ),
                    ),
                    if (c.grade.isNotEmpty)
                      Pill(label: c.grade, color: gold),
                  ],
                ),
                const SizedBox(height: 2),
                Text(
                  [c.segment, c.city].where((s) => s.isNotEmpty).join(' · '),
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: TextStyle(color: theme.colorScheme.outline),
                ),
                const SizedBox(height: 8),
                Wrap(
                  spacing: 6,
                  runSpacing: 6,
                  children: [
                    Pill(
                      label: c.status.isEmpty ? 'Pendiente' : c.status,
                      color: statusColor(c.status),
                    ),
                    if (c.answersAtThisHour)
                      const Pill(label: '⏰ Suele contestar a esta hora', color: Color(0xFF42A5F5)),
                    if (c.appointment != null)
                      Pill(label: '📅 ${appointmentLabel(c.appointment!)}', color: const Color(0xFFAB47BC)),
                    if (c.lastChannel.isNotEmpty && c.lastContact != null)
                      Pill(
                        label: '${c.lastChannel == 'WhatsApp' ? '💬' : '📞'} '
                            '${shortDate(c.lastContact!)}',
                        color: theme.colorScheme.outline,
                      ),
                  ],
                ),
                if (attempts != null)
                  Padding(
                    padding: const EdgeInsets.only(top: 6),
                    child: Text(attempts, style: theme.textTheme.bodySmall),
                  ),
                if (c.suggestion.isNotEmpty)
                  Padding(
                    padding: const EdgeInsets.only(top: 6),
                    child: Text('💡 ${c.suggestion}',
                        style: theme.textTheme.bodySmall?.copyWith(color: const Color(0xFF42A5F5))),
                  ),
                if (c.nextStep.isNotEmpty || (showFollowUp && followUp != null))
                  Padding(
                    padding: const EdgeInsets.only(top: 6),
                    child: Text(
                      '➡️ ${[
                        if (c.nextStep.isNotEmpty) c.nextStep,
                        if (showFollowUp && followUp != null) followUpLabel(followUp),
                      ].join(' · ')}',
                      style: TextStyle(
                        color: showFollowUp && followUp != null && isOverdue(followUp)
                            ? theme.colorScheme.error
                            : gold,
                      ),
                    ),
                  ),
                Row(
                  children: [
                    TextButton.icon(
                      onPressed: c.phone.isEmpty ? null : onCall,
                      icon: const Icon(Icons.call_outlined, color: green, size: 20),
                      label: const Text('Llamar', style: TextStyle(color: green)),
                    ),
                    TextButton.icon(
                      onPressed: c.phone.isEmpty ? null : onWhatsapp,
                      icon: const Icon(Icons.chat_outlined, color: green, size: 20),
                      label: const Text('WhatsApp', style: TextStyle(color: green)),
                    ),
                    const Spacer(),
                    if (onDelete != null || onNotInterested != null)
                      PopupMenuButton<String>(
                        tooltip: 'Más opciones',
                        onSelected: (v) =>
                            v == 'borrar' ? onDelete?.call() : onNotInterested?.call(),
                        itemBuilder: (_) => [
                          if (onNotInterested != null)
                            const PopupMenuItem(
                              value: 'no_interesado',
                              child: ListTile(
                                contentPadding: EdgeInsets.zero,
                                leading: Icon(Icons.thumb_down_alt_outlined),
                                title: Text('No está interesado'),
                              ),
                            ),
                          if (onDelete != null)
                            const PopupMenuItem(
                            value: 'borrar',
                            child: ListTile(
                              contentPadding: EdgeInsets.zero,
                              leading: Icon(Icons.delete_outline),
                              title: Text('Borrar contacto'),
                            ),
                          ),
                        ],
                      )
                    else
                      const Icon(Icons.chevron_right),
                  ],
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}

/// Pide el resultado de una llamada o un WhatsApp y lo guarda en la hoja.
/// Devuelve el contacto actualizado, o null si se canceló.
Future<SheetContact?> showLogResultSheet(
  BuildContext context,
  SheetsApi api,
  SheetContact contact, {
  required bool whatsapp,
  bool trackCall = false,
}) {
  return showModalBottomSheet<SheetContact>(
    context: context,
    isScrollControlled: true,
    builder: (_) => _LogResultSheet(api: api, contact: contact, whatsapp: whatsapp, trackCall: trackCall),
  );
}

/// Sugerencia a partir del tiempo fuera de la app durante una llamada:
/// 45 segundos o más se toma como que contestó.
({bool answered, String note}) callSuggestion(Duration away) {
  final answered = away.inSeconds >= 45;
  final minutes = (away.inSeconds / 60).round();
  return (
    answered: answered,
    note: answered ? 'Llamada de ${minutes < 1 ? 1 : minutes} min' : '',
  );
}

class _LogResultSheet extends StatefulWidget {
  const _LogResultSheet({
    required this.api,
    required this.contact,
    required this.whatsapp,
    this.trackCall = false,
  });

  final SheetsApi api;
  final SheetContact contact;
  final bool whatsapp;

  /// Se acaba de abrir la llamada: medir el tiempo fuera de la app.
  final bool trackCall;

  @override
  State<_LogResultSheet> createState() => _LogResultSheetState();
}

class _LogResultSheetState extends State<_LogResultSheet> with WidgetsBindingObserver {
  DateTime? _leftAt;
  Duration? _away;

  @override
  void initState() {
    super.initState();
    if (widget.trackCall) WidgetsBinding.instance.addObserver(this);
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    if (state == AppLifecycleState.paused || state == AppLifecycleState.hidden) {
      _leftAt ??= DateTime.now();
    } else if (state == AppLifecycleState.resumed && _leftAt != null && _away == null) {
      final away = DateTime.now().difference(_leftAt!);
      WidgetsBinding.instance.removeObserver(this);
      if (away.inSeconds < 3 || !mounted) return;
      final s = callSuggestion(away);
      setState(() {
        _away = away;
        if (_result == null && !_whatsapp) {
          _result = s.answered ? ContactResult.answered : ContactResult.noAnswer;
        }
        if (s.note.isNotEmpty && _noteController.text.trim().isEmpty) _noteController.text = s.note;
      });
    }
  }

  final _noteController = TextEditingController();
  final _stepController = TextEditingController();
  late bool _whatsapp = widget.whatsapp;
  ContactResult? _result;
  String _status = 'Respondió';
  DateTime? _nextDate;
  DateTime? _appointment;
  bool _saving = false;
  bool _thinking = false;

  /// Dicta lo que pasó y le pide a Gemini que llene el resultado.
  Future<void> _dictate() async {
    String? text;
    try {
      final who = widget.contact.firstName.isEmpty ? widget.contact.name : widget.contact.firstName;
      text = await SheetsNative.dictate(prompt: '¿Cómo te fue con $who?');
    } catch (_) {
      if (mounted) {
        showSnack(context, 'No se pudo abrir el dictado. Usa el micrófono del teclado en la nota.');
      }
      return;
    }
    if (text == null || !mounted) return;
    setState(() => _noteController.text = text!);
    await _organize(text);
  }

  Future<void> _organize(String text) async {
    if (text.trim().isEmpty) return;
    setState(() => _thinking = true);
    try {
      final s = await widget.api.interpretNote(widget.contact, text, whatsapp: _whatsapp);
      if (!mounted) return;
      setState(() {
        if (s.result != null) _result = s.result;
        if (s.status.isNotEmpty) _status = s.status;
        if (s.note.isNotEmpty) _noteController.text = s.note;
        if (s.nextDate != null) _nextDate = s.nextDate;
        if (s.nextStep.isNotEmpty) _stepController.text = s.nextStep;
        if (s.appointment != null) {
          _appointment = s.appointment;
          _status = 'Agendado';
        }
      });
      showSnack(context, s.appointment != null
          ? 'Gemini entendió la cita 📅 Revísala y guarda: queda en tu calendario.'
          : s.result == null
              ? 'Gemini ordenó la nota. Elige cómo te fue y guarda.'
              : 'Gemini llenó el resultado ✨ Revísalo y guarda.');
    } catch (e) {
      if (mounted) showSnack(context, '$e Tu texto quedó en la nota.');
    } finally {
      if (mounted) setState(() => _thinking = false);
    }
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    _noteController.dispose();
    _stepController.dispose();
    super.dispose();
  }

  bool get _answered =>
      _result == ContactResult.answered || _result == ContactResult.replied;

  List<(ContactResult, String, IconData)> get _options => _whatsapp
      ? const [
          (ContactResult.sent, 'Mensaje enviado', Icons.send_outlined),
          (ContactResult.replied, 'Respondió', Icons.mark_chat_read_outlined),
          (ContactResult.noAnswer, 'No respondió', Icons.schedule_outlined),
          (ContactResult.wrongNumber, 'Número equivocado', Icons.phonelink_erase_outlined),
        ]
      : const [
          (ContactResult.noAnswer, 'No contestó', Icons.phone_missed_outlined),
          (ContactResult.answered, 'Contestó', Icons.phone_in_talk_outlined),
          (ContactResult.wrongNumber, 'Número equivocado', Icons.phonelink_erase_outlined),
        ];

  /// Qué pasará después, para que se vea antes de guardar.
  String get _preview {
    if (_nextDate != null || _stepController.text.trim().isNotEmpty) {
      return [
        if (_stepController.text.trim().isNotEmpty) _stepController.text.trim(),
        if (_nextDate != null) appointmentLabel(_nextDate!, withTime: false),
      ].join(' · ');
    }
    return switch (_result) {
      ContactResult.noAnswer => _whatsapp
          ? 'Mañana: llamar'
          : 'Mañana: volver a llamar o escribir por WhatsApp',
      ContactResult.sent => 'Mañana: confirmar si respondió; si no, llamar',
      ContactResult.wrongNumber => 'Sale de los bloques: buscar el número correcto',
      ContactResult.answered || ContactResult.replied => switch (_status) {
          'Interesado' => 'En 2 días: enviar información y agendar',
          'Agendado' => 'Mañana: confirmar la cita',
          'No interesado' => 'Sin seguimiento',
          'Inscrito' => 'Acompañar el arranque',
          _ => 'En 3 días: hacer seguimiento',
        },
      null => '',
    };
  }

  Future<void> _pickDate() async {
    final now = DateTime.now();
    final picked = await showDatePicker(
      context: context,
      initialDate: _nextDate ?? now.add(const Duration(days: 1)),
      firstDate: DateTime(now.year, now.month, now.day),
      lastDate: DateTime(now.year + 2),
      helpText: 'Próximo seguimiento',
    );
    if (picked != null) setState(() => _nextDate = picked);
  }

  Future<void> _save() async {
    final result = _result;
    if (result == null) return;
    setState(() => _saving = true);
    try {
      final updated = await widget.api.log(
        widget.contact,
        whatsapp: _whatsapp,
        result: result,
        status: _answered ? _status : null,
        note: _noteController.text,
        nextDate: _nextDate,
        nextStep: _stepController.text,
      );
      final at = _appointment;
      if (at != null && _answered && at.isAfter(DateTime.now()) && mounted) {
        final scheduled = await scheduleAppointmentAt(context, widget.api, updated, at);
        if (mounted) Navigator.of(context).pop(scheduled ?? updated);
        return;
      }
      if (mounted) Navigator.of(context).pop(updated);
    } on QueuedOffline {
      if (mounted) Navigator.of(context).pop(widget.contact.pendingSync(DateTime.now()));
    } catch (e) {
      if (!mounted) return;
      setState(() => _saving = false);
      showSnack(context, '$e');
    }
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Padding(
      padding: EdgeInsets.fromLTRB(
          16, 16, 16, 16 + MediaQuery.of(context).viewInsets.bottom),
      child: SingleChildScrollView(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Text('¿Cómo te fue con ${widget.contact.name}?',
                style: theme.textTheme.titleLarge),
            if (_away != null)
              Padding(
                padding: const EdgeInsets.only(top: 4),
                child: Text(
                  _away!.inSeconds >= 45
                      ? '⏱ Estuviste ${(_away!.inSeconds / 60).round() < 1 ? 1 : (_away!.inSeconds / 60).round()} min en la llamada: marqué "Contestó". Cámbialo si no fue así.'
                      : '⏱ La llamada duró menos de 45 segundos: marqué "No contestó". Cámbialo si no fue así.',
                  style: TextStyle(color: theme.colorScheme.outline),
                ),
              ),
            const SizedBox(height: 12),
            SegmentedButton<bool>(
              showSelectedIcon: false,
              segments: const [
                ButtonSegment(value: false, label: Text('📞 Llamada')),
                ButtonSegment(value: true, label: Text('💬 WhatsApp')),
              ],
              selected: {_whatsapp},
              onSelectionChanged: (v) => setState(() {
                _whatsapp = v.first;
                _result = null;
              }),
            ),
            const SizedBox(height: 12),
            Row(
              children: [
                Expanded(
                  child: OutlinedButton.icon(
                    onPressed: _thinking ? null : _dictate,
                    icon: const Icon(Icons.mic_none),
                    label: const Text('Dictar cómo te fue'),
                  ),
                ),
                if (_noteController.text.trim().isNotEmpty) ...[
                  const SizedBox(width: 8),
                  TextButton.icon(
                    onPressed: _thinking ? null : () => _organize(_noteController.text),
                    icon: _thinking
                        ? const SizedBox(
                            width: 16, height: 16, child: CircularProgressIndicator(strokeWidth: 2))
                        : const Icon(Icons.auto_awesome, color: gold, size: 18),
                    label: const Text('Ordenar'),
                  ),
                ],
              ],
            ),
            if (_thinking)
              const Padding(
                padding: EdgeInsets.only(top: 8),
                child: Text('Gemini está leyendo tu nota…', style: TextStyle(color: gold)),
              ),
            const SizedBox(height: 12),
            Wrap(
              spacing: 8,
              runSpacing: 8,
              children: [
                for (final (result, label, icon) in _options)
                  ChoiceChip(
                    avatar: Icon(icon, size: 18),
                    label: Text(label),
                    selected: _result == result,
                    onSelected: (_) => setState(() => _result = result),
                  ),
              ],
            ),
            if (_answered) ...[
              const SizedBox(height: 16),
              Text('¿Cómo quedó?', style: theme.textTheme.labelLarge),
              const SizedBox(height: 8),
              Wrap(
                spacing: 8,
                runSpacing: 8,
                children: [
                  for (final s in answeredStatuses)
                    ChoiceChip(
                      label: Text(s),
                      selected: _status == s,
                      selectedColor: statusColor(s).withValues(alpha: 0.3),
                      onSelected: (_) => setState(() => _status = s),
                    ),
                ],
              ),
              if (_appointment != null) ...[
                const SizedBox(height: 12),
                InputChip(
                  avatar: const Icon(Icons.event_available, color: gold),
                  label: Text('Cita: ${appointmentLabel(_appointment!)}'),
                  onPressed: () async {
                    final a = _appointment!;
                    final date = await showDatePicker(
                      context: this.context,
                      initialDate: a,
                      firstDate: DateTime.now(),
                      lastDate: DateTime.now().add(const Duration(days: 365)),
                    );
                    if (date == null || !mounted) return;
                    final time = await showTimePicker(context: this.context, initialTime: TimeOfDay.fromDateTime(a));
                    if (time == null) return;
                    setState(() => _appointment = DateTime(date.year, date.month, date.day, time.hour, time.minute));
                  },
                  onDeleted: () => setState(() => _appointment = null),
                ),
              ],
            ],
            if (_result != null || _noteController.text.trim().isNotEmpty) ...[
              const SizedBox(height: 16),
              TextField(
                controller: _noteController,
                onChanged: (_) => setState(() {}),
                minLines: 2,
                maxLines: 5,
                textCapitalization: TextCapitalization.sentences,
                decoration: const InputDecoration(
                  hintText: 'Nota (opcional): qué dijo, qué quedó pendiente...',
                ),
              ),
              const SizedBox(height: 12),
              ExpansionTile(
                tilePadding: EdgeInsets.zero,
                title: const Text('Cambiar el siguiente paso'),
                subtitle: Text(_preview, style: const TextStyle(color: gold)),
                children: [
                  TextField(
                    controller: _stepController,
                    textCapitalization: TextCapitalization.sentences,
                    onChanged: (_) => setState(() {}),
                    decoration: const InputDecoration(
                      hintText: 'Ej: Llamarlo después de las 6 p. m.',
                    ),
                  ),
                  const SizedBox(height: 8),
                  Align(
                    alignment: Alignment.centerLeft,
                    child: OutlinedButton.icon(
                      onPressed: _pickDate,
                      icon: const Icon(Icons.event_outlined),
                      label: Text(_nextDate == null
                          ? 'Elegir fecha del seguimiento'
                          : appointmentLabel(_nextDate!, withTime: false)),
                    ),
                  ),
                  const SizedBox(height: 8),
                ],
              ),
              const SizedBox(height: 12),
              FilledButton(
                onPressed: _saving || _result == null ? null : _save,
                child: _saving
                    ? const SizedBox(
                        width: 22,
                        height: 22,
                        child: CircularProgressIndicator(strokeWidth: 2),
                      )
                    : Text(_result == null ? 'Elige cómo te fue' : 'Guardar en la hoja'),
              ),
            ],
          ],
        ),
      ),
    );
  }
}

/// Abre la llamada o el WhatsApp y enseguida pide el resultado, para que
/// al volver a la app solo haya que tocar cómo fue.
Future<SheetContact?> contactAndLog(
  BuildContext context,
  SheetsApi api,
  SheetContact contact, {
  required bool whatsapp,
}) async {
  if (whatsapp) {
    final text = await pickWhatsappMessage(context, contact);
    if (text == null || !context.mounted) return null;
    await whatsappPhone(context, contact.phone, text: text.isEmpty ? null : text);
  } else {
    await callPhone(context, contact.phone);
  }
  if (!context.mounted) return null;
  var updated = await showLogResultSheet(context, api, contact, whatsapp: whatsapp, trackCall: !whatsapp);
  if (updated != null && context.mounted) {
    final next = [
      if (updated.nextStep.isNotEmpty) updated.nextStep,
      if (updated.nextFollowUp != null)
        appointmentLabel(updated.nextFollowUp!, withTime: false),
    ].join(' · ');
    if (updated.nextStep.startsWith('Pendiente de enviar')) {
      showSnack(context, const QueuedOffline().message);
      return updated;
    }
    showSnack(context, next.isEmpty ? 'Guardado ✅' : 'Guardado ✅ Siguiente: $next');
    // Quedó agendado: ofrece poner la cita con fecha y hora.
    final appointment = updated.appointment;
    if (updated.status == 'Agendado' &&
        (appointment == null || appointment.isBefore(DateTime.now()))) {
      final ok = await confirm(
        context,
        title: '¿Agendar la cita?',
        message: 'Elige día y hora: queda en la hoja y en tu Google Calendar.',
        action: 'Elegir fecha',
      );
      if (ok && context.mounted) {
        updated = await scheduleAppointment(context, api, updated) ?? updated;
      }
    }
  }
  return updated;
}

/// Rellena {nombre} y {cita} de una plantilla de mensaje.
String fillMessage(String template, SheetContact c) {
  final first = c.firstName.isNotEmpty ? c.firstName : c.name.split(' ').first;
  final at = c.appointment;
  return template
      .replaceAll('{nombre}', first)
      .replaceAll('{cita}', at == null ? 'la fecha que acordamos' : appointmentLabel(at));
}

/// Elige el mensaje de WhatsApp según la situación (pestaña Mensajes de la
/// hoja). Devuelve el texto, '' para abrir sin mensaje, o null si se cancela.
Future<String?> pickWhatsappMessage(BuildContext context, SheetContact c) async {
  final situations = SheetsApi.situations;
  if (situations.isEmpty) return c.message;
  // Primero el que toca: el paso de la secuencia, el cumpleaños o la cita.
  final step = c.nextStep.toLowerCase();
  bool fits(String key) =>
      (key == 'Cumpleaños' && c.isBirthdayOn(DateTime.now())) ||
      (key.startsWith('Presentación día') && step.startsWith(key.toLowerCase())) ||
      (key == 'Confirmar cita' && step.startsWith('cita '));
  final suggested = [for (final e in situations.entries) if (fits(e.key)) e];
  final options = <(String, String)>[
    for (final e in suggested) ('⭐ ${e.key}', fillMessage(e.value, c)),
    ('Primer contacto', c.message),
    for (final e in situations.entries)
      if (!suggested.contains(e)) (e.key, fillMessage(e.value, c)),
  ];
  return showModalBottomSheet<String>(
    context: context,
    isScrollControlled: true,
    builder: (context) => SafeArea(
      child: ListView(
        shrinkWrap: true,
        padding: const EdgeInsets.fromLTRB(8, 16, 8, 8),
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 0, 16, 8),
            child: Text('¿Qué mensaje le envías a ${c.firstName.isEmpty ? c.name : c.firstName}?',
                style: Theme.of(context).textTheme.titleMedium),
          ),
          for (final (label, text) in options)
            ListTile(
              leading: const Icon(Icons.chat_outlined, color: gold),
              title: Text(label),
              subtitle: Text(text, maxLines: 3, overflow: TextOverflow.ellipsis),
              onTap: () => Navigator.of(context).pop(text),
            ),
          ListTile(
            leading: const Icon(Icons.edit_outlined),
            title: const Text('Sin mensaje (lo escribo yo)'),
            onTap: () => Navigator.of(context).pop(''),
          ),
          const Padding(
            padding: EdgeInsets.fromLTRB(16, 4, 16, 8),
            child: Text('Los textos se cambian en la pestaña Mensajes de la hoja '
                '(filas que empiezan por "Situación:").',
                style: TextStyle(fontSize: 12)),
          ),
        ],
      ),
    ),
  );
}

/// Pide fecha y hora y agenda la cita (hoja + Google Calendar + aviso).
Future<SheetContact?> scheduleAppointment(
  BuildContext context,
  SheetsApi api,
  SheetContact c,
) async {
  final now = DateTime.now();
  final current = c.appointment;
  final date = await showDatePicker(
    context: context,
    initialDate: current != null && current.isAfter(now) ? current : now.add(const Duration(days: 1)),
    firstDate: DateTime(now.year, now.month, now.day),
    lastDate: DateTime(now.year + 1, now.month, now.day),
    helpText: 'Día de la cita con ${c.firstName.isEmpty ? c.name : c.firstName}',
  );
  if (date == null || !context.mounted) return null;
  final time = await showTimePicker(
    context: context,
    initialTime: current != null ? TimeOfDay.fromDateTime(current) : const TimeOfDay(hour: 19, minute: 0),
    helpText: 'Hora de la cita',
  );
  if (time == null || !context.mounted) return null;
  final at = DateTime(date.year, date.month, date.day, time.hour, time.minute);
  return scheduleAppointmentAt(context, api, c, at);
}

/// Agenda la cita en una fecha y hora ya elegidas (hoja + Google Calendar).
Future<SheetContact?> scheduleAppointmentAt(
  BuildContext context,
  SheetsApi api,
  SheetContact c,
  DateTime at,
) async {
  showSnack(context, 'Agendando…');
  try {
    final r = await api.schedule(c, at);
    unawaited(SheetsReminders.appointmentAdded(r.contact));
    if (!context.mounted) return r.contact;
    if (r.inCalendar) {
      showSnack(context, 'Cita guardada en la hoja y en tu Google Calendar ✅');
    } else {
      final open = await confirm(
        context,
        title: 'Falta Google Calendar',
        message: 'La cita quedó en la hoja, pero no se pudo crear en tu Google '
            'Calendar. Para que se cree sola, en la hoja usa una vez el menú '
            '"Mi Red App → 1. Configurar la hoja" y acepta el permiso del '
            'calendario.\n\n¿La abro ahora en Google Calendar para guardarla?',
        action: 'Abrir Calendar',
      );
      if (open) {
        await launchUrl(
          googleCalendarUrl(
            title: 'Cita: ${c.name}',
            details: 'Teléfono: ${c.phone}\n(Agendada desde Mi Red)',
            start: at,
            duration: const Duration(hours: 1),
          ),
          mode: LaunchMode.externalApplication,
        );
      }
    }
    return r.contact;
  } catch (e) {
    if (context.mounted) showSnack(context, '$e');
    return null;
  }
}
