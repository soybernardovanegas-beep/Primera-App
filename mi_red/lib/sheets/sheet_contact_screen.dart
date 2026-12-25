import 'package:flutter/material.dart';

import '../widgets/common.dart';
import 'actions_widgets.dart';
import 'clients_screens.dart';
import 'growth_screens.dart';
import 'insight_screens.dart';
import 'sales_screen.dart';
import 'sheets_api.dart';
import 'team_screens.dart' show ObjectionsScreen;
import 'sheets_extras.dart';
import 'sheets_models.dart';
import 'sheets_widgets.dart';

/// Ficha de un contacto de la hoja: intentos, respuestas, siguiente paso e
/// historial de llamadas y WhatsApp.
class SheetContactScreen extends StatefulWidget {
  const SheetContactScreen({super.key, required this.api, required this.contact});

  final SheetsApi api;
  final SheetContact contact;

  @override
  State<SheetContactScreen> createState() => _SheetContactScreenState();
}

class _SheetContactScreenState extends State<SheetContactScreen> {
  late SheetContact _contact = widget.contact;
  List<ContactLogEntry>? _history;
  String? _error;
  String? _summary;
  bool _summarizing = false;

  /// Guarda un cambio pequeño (cumpleaños, etiquetas…) y refresca.
  Future<void> _update(Future<SheetContact> Function() action, [String? done]) async {
    try {
      final c = await action();
      if (!mounted) return;
      setState(() => _contact = c);
      if (done != null) showSnack(context, done);
    } catch (e) {
      if (mounted) showSnack(context, '$e');
    }
  }

  Future<void> _editBirthday() async {
    final v = await pickBirthday(context, _contact.birthday);
    if (v == null) return;
    await _update(() => widget.api.setBirthday(_contact, v),
        v.isEmpty ? 'Cumpleaños borrado' : 'Cumpleaños: ${birthdayLabel(v)} 🎂');
  }

  Future<void> _editTags() async {
    final tags = await editTags(context, widget.api, _contact.tags);
    if (tags == null) return;
    await _update(() => widget.api.setTags(_contact, tags), 'Etiquetas guardadas');
  }

  Future<void> _sawPresentation() async {
    final ok = await confirm(
      context,
      title: '¿${_contact.name} vio la presentación?',
      message: 'Empieza su seguimiento: día 1 resolver dudas, día 3 compartir un '
          'testimonio y día 7 pedir la decisión. Cada paso te aparece en Hoy con su mensaje.',
      action: 'Empezar',
    );
    if (!ok) return;
    await _update(() => widget.api.startSequence(_contact), 'Seguimiento de la presentación listo ✅');
  }

  Future<void> _summarize() async {
    setState(() => _summarizing = true);
    try {
      final t = await widget.api.personSummary(_contact);
      if (mounted) setState(() => _summary = t);
    } catch (e) {
      if (mounted) showSnack(context, '$e');
    } finally {
      if (mounted) setState(() => _summarizing = false);
    }
  }

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final (contact, history) = await widget.api.contact(_contact);
      if (!mounted) return;
      setState(() {
        _contact = contact;
        _history = history;
        _error = null;
      });
    } catch (e) {
      if (mounted) setState(() => _error = '$e');
    }
  }

  Future<void> _act({required bool whatsapp, bool justLog = false}) async {
    final updated = justLog
        ? await showLogResultSheet(context, widget.api, _contact, whatsapp: whatsapp)
        : await contactAndLog(context, widget.api, _contact, whatsapp: whatsapp);
    if (updated != null) {
      setState(() => _contact = updated);
      _load();
    }
  }

  Widget _fact(IconData icon, String label, String value, {Color? color}) => ListTile(
        dense: true,
        contentPadding: EdgeInsets.zero,
        leading: Icon(icon, color: color ?? gold),
        title: Text(label),
        trailing: Text(value,
            style: TextStyle(fontWeight: FontWeight.w600, color: color)),
      );

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final c = _contact;
    final history = _history;
    return Scaffold(
      appBar: AppBar(),
      body: RefreshIndicator(
        onRefresh: _load,
        child: ListView(
          padding: const EdgeInsets.fromLTRB(16, 0, 16, 40),
          children: [
            Text(c.name,
                style: theme.textTheme.headlineSmall
                    ?.copyWith(fontWeight: FontWeight.bold)),
            const SizedBox(height: 4),
            Text(
              [c.segment, c.city, if (c.grade.isNotEmpty) 'Calificación ${c.grade}']
                  .where((s) => s.isNotEmpty)
                  .join(' · '),
              style: TextStyle(color: theme.colorScheme.outline),
            ),
            const SizedBox(height: 12),
            Wrap(spacing: 6, runSpacing: 6, children: [
              Pill(
                label: c.status.isEmpty ? 'Pendiente' : c.status,
                color: statusColor(c.status),
                dense: false,
              ),
              if (c.wrongNumber)
                const Pill(label: '⚠️ Número equivocado', color: Color(0xFFEF5350), dense: false),
              if (c.isBirthdayOn(DateTime.now()))
                const Pill(label: '🎂 Cumple hoy', color: Color(0xFFEC407A), dense: false),
              if (c.temperature != null) TemperaturePill(c.temperature!),
              for (final t in c.tags) Pill(label: '#$t', color: const Color(0xFF26A69A), dense: false),
            ]),
            const SizedBox(height: 16),
            Row(
              children: [
                Expanded(
                  child: FilledButton.icon(
                    onPressed: c.phone.isEmpty ? null : () => _act(whatsapp: false),
                    icon: const Icon(Icons.call),
                    label: const Text('Llamar'),
                  ),
                ),
                const SizedBox(width: 8),
                Expanded(
                  child: FilledButton.tonalIcon(
                    onPressed: c.phone.isEmpty ? null : () => _act(whatsapp: true),
                    icon: const Icon(Icons.chat_outlined),
                    label: const Text('WhatsApp'),
                  ),
                ),
              ],
            ),
            Wrap(spacing: 4, children: [
              TextButton.icon(
                onPressed: () => _act(whatsapp: false, justLog: true),
                icon: const Icon(Icons.edit_note),
                label: const Text('Solo registrar un resultado'),
              ),
              TextButton.icon(
                onPressed: () async {
                  final updated = await scheduleAppointment(context, widget.api, _contact);
                  if (updated != null && mounted) {
                    setState(() => _contact = updated);
                    _load();
                  }
                },
                icon: const Icon(Icons.event_available_outlined),
                label: Text(c.appointment == null ? 'Agendar cita' : 'Cambiar cita'),
              ),
              TextButton.icon(
                onPressed: _sawPresentation,
                icon: const Icon(Icons.slideshow_outlined),
                label: const Text('Vio la presentación'),
              ),
              TextButton.icon(
                onPressed: c.phone.isEmpty ? null : () => sendTrackedVideo(context, widget.api, c),
                icon: const Icon(Icons.ondemand_video_outlined),
                label: const Text('Enviar video'),
              ),
              TextButton.icon(
                onPressed: c.phone.isEmpty ? null : () => shareProduct(context, widget.api, c),
                icon: const Icon(Icons.local_cafe_outlined),
                label: const Text('Enviar producto'),
              ),
              TextButton.icon(
                onPressed: () async {
                  final ok = c.status == 'Inscrito' ||
                      await confirm(
                        context,
                        title: '¿Empezar el plan de arranque de ${c.name}?',
                        message: 'Queda como Inscrito y se arma su plan de 30 días: bienvenida, primer pedido, '
                            'lista de 100, primera presentación y primera venta.',
                        action: 'Empezar',
                      );
                  if (!ok || !context.mounted) return;
                  try {
                    final plans = await widget.api.startStartup(_contact);
                    if (!context.mounted) return;
                    await Navigator.of(context).push(MaterialPageRoute(
                        builder: (_) => StartupScreen(api: widget.api, initial: plans)));
                    _load();
                  } catch (e) {
                    if (context.mounted) showSnack(context, '$e');
                  }
                },
                icon: const Icon(Icons.rocket_launch_outlined),
                label: const Text('Plan de arranque'),
              ),
              TextButton.icon(
                onPressed: () => Navigator.of(context).push(MaterialPageRoute(
                    builder: (_) => ObjectionsScreen(api: widget.api, contact: _contact))),
                icon: const Icon(Icons.record_voice_over_outlined),
                label: const Text('Me dijo…'),
              ),
              TextButton.icon(
                onPressed: () => Navigator.of(context).push(MaterialPageRoute(
                    builder: (_) => TestimonialsScreen(api: widget.api, contact: _contact))),
                icon: const Icon(Icons.format_quote),
                label: const Text('Testimonio'),
              ),
              TextButton.icon(
                onPressed: () async {
                  final n = await showAddReferrals(context, widget.api,
                      sno: _contact.sno, row: _contact.row, name: _contact.name);
                  if (n > 0) _load();
                },
                icon: const Icon(Icons.diversity_3_outlined),
                label: const Text('Referidos'),
              ),
              TextButton.icon(
                onPressed: () async {
                  if (await showSaleForm(context, widget.api, contact: _contact)) _load();
                },
                icon: const Icon(Icons.point_of_sale_outlined),
                label: const Text('Registrar venta'),
              ),
            ]),
            Card(
              child: Padding(
                padding: const EdgeInsets.fromLTRB(16, 8, 8, 8),
                child: _summary == null
                    ? Row(children: [
                        const Icon(Icons.auto_awesome, color: gold),
                        const SizedBox(width: 12),
                        const Expanded(child: Text('¿Quién es y qué hacer ahora?')),
                        TextButton(
                          onPressed: _summarizing ? null : _summarize,
                          child: _summarizing
                              ? const SizedBox(
                                  width: 18, height: 18, child: CircularProgressIndicator(strokeWidth: 2))
                              : const Text('Resumen con Gemini'),
                        ),
                      ])
                    : Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          const Row(children: [
                            Icon(Icons.auto_awesome, color: gold, size: 18),
                            SizedBox(width: 8),
                            Text('Resumen de Gemini', style: TextStyle(color: gold)),
                          ]),
                          const SizedBox(height: 6),
                          SelectableText(_summary!),
                          Align(
                            alignment: Alignment.centerRight,
                            child: TextButton(
                                onPressed: _summarizing ? null : _summarize,
                                child: const Text('Actualizar')),
                          ),
                        ],
                      ),
              ),
            ),
            if (c.sequenceStart != null)
              Card(
                color: const Color(0xFF26C6DA).withValues(alpha: 0.12),
                child: ListTile(
                  leading: const Icon(Icons.slideshow, color: Color(0xFF26C6DA)),
                  title: const Text('Seguimiento de la presentación'),
                  subtitle: Text('Vio la presentación el '
                      '${appointmentLabel(c.sequenceStart!, withTime: false)} · días 1, 3 y 7'),
                ),
              ),
            if (c.appointment != null)
              Card(
                color: const Color(0xFFAB47BC).withValues(alpha: 0.15),
                child: ListTile(
                  leading: const Icon(Icons.event, color: Color(0xFFAB47BC)),
                  title: Text('Cita: ${appointmentLabel(c.appointment!)}'),
                ),
              ),
            if (c.suggestion.isNotEmpty)
              Card(
                child: ListTile(
                  leading: const Icon(Icons.lightbulb_outline, color: Color(0xFF42A5F5)),
                  title: Text(c.suggestion),
                ),
              ),
            if (_error != null)
              Text(_error!, style: TextStyle(color: theme.colorScheme.error)),
            if (c.nextStep.isNotEmpty || c.nextFollowUp != null)
              Card(
                color: c.nextFollowUp != null && isOverdue(c.nextFollowUp!)
                    ? theme.colorScheme.error.withValues(alpha: 0.15)
                    : gold.withValues(alpha: 0.12),
                child: ListTile(
                  leading: const Icon(Icons.flag_outlined, color: gold),
                  title: Text(c.nextStep.isEmpty ? 'Seguimiento' : c.nextStep),
                  subtitle: c.nextFollowUp == null
                      ? null
                      : Text(followUpLabel(c.nextFollowUp!)),
                ),
              ),
            ContactActionsCard(key: ValueKey('acciones-${c.sno}'), api: widget.api, contact: c, onChanged: _load),
            SectionCard(
              title: 'Contacto',
              icon: Icons.history_toggle_off,
              child: Column(
                children: [
                  _fact(Icons.phone_outlined, 'Teléfono', c.phone.isEmpty ? '—' : c.phone),
                  InkWell(
                    onTap: _editBirthday,
                    child: _fact(Icons.cake_outlined, 'Cumpleaños',
                        c.birthday.isEmpty ? 'Agregar' : birthdayLabel(c.birthday)),
                  ),
                  InkWell(
                    onTap: _editTags,
                    child: _fact(Icons.sell_outlined, 'Etiquetas',
                        c.tags.isEmpty
                            ? 'Agregar'
                            : c.tags.length <= 2
                                ? c.tags.join(', ')
                                : '${c.tags.take(2).join(', ')} +${c.tags.length - 2}'),
                  ),
                  _fact(Icons.call_outlined, 'Llamadas', '${c.calls}'),
                  _fact(Icons.chat_outlined, 'WhatsApp enviados', '${c.whatsapps}'),
                  _fact(Icons.phone_missed_outlined, 'Veces que no contestó',
                      '${c.noAnswerCount}',
                      color: c.noAnswerCount > 0 ? const Color(0xFFFFA726) : null),
                  if (c.noAnswerDates.isNotEmpty)
                    _fact(Icons.event_busy_outlined, 'Fechas sin respuesta', c.noAnswerDates),
                  _fact(Icons.phone_in_talk_outlined, 'Contestó el',
                      c.answeredOn == null ? '—' : appointmentLabel(c.answeredOn!, withTime: false),
                      color: c.answeredOn == null ? null : const Color(0xFF2EBD85)),
                  if (c.lastContact != null)
                    _fact(Icons.schedule_outlined, 'Último contacto',
                        '${c.lastChannel.isEmpty ? '' : '${c.lastChannel} · '}'
                        '${appointmentLabel(c.lastContact!, withTime: false)}'),
                ],
              ),
            ),
            if (c.notes.isNotEmpty)
              SectionCard(
                title: 'Notas',
                icon: Icons.sticky_note_2_outlined,
                child: Text(c.notes),
              ),
            SectionCard(
              title: 'Historial',
              icon: Icons.list_alt,
              child: history == null
                  ? const Center(child: CircularProgressIndicator())
                  : history.isEmpty
                      ? const Text('Aún no hay llamadas ni WhatsApp registrados desde la app.')
                      : Column(
                          children: [
                            for (final e in history)
                              ListTile(
                                contentPadding: EdgeInsets.zero,
                                leading: Icon(e.channel == 'WhatsApp'
                                    ? Icons.chat_outlined
                                    : Icons.call_outlined),
                                title: Text('${e.result} · ${e.status}'),
                                subtitle: Text([
                                  if (e.date != null)
                                    '${appointmentLabel(e.date!, withTime: false)} ${e.time}',
                                  if (e.note.isNotEmpty) e.note,
                                ].join('\n')),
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

