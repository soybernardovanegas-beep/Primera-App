import 'dart:async';

import 'package:flutter/material.dart';

import '../widgets/common.dart';
import 'actions_widgets.dart';
import 'call_session_screen.dart';
import 'followups_screen.dart';
import 'clients_screens.dart';
import 'progress_screen.dart' show GoalsStore;
import 'events_screen.dart';
import 'growth_screens.dart';
import 'insight_screens.dart';
import 'partners_screens.dart';
import 'team_screens.dart';
import 'sheet_contact_screen.dart';
import 'sheets_extras.dart';
import 'sheets_native.dart';
import 'sheets_contacts_screen.dart' show AddSheetContactScreen;
import 'sheets_api.dart';
import 'sheets_models.dart';
import 'sheets_reminders.dart';
import 'sheets_widgets.dart';

/// Hoy: seguimientos que vencen y el bloque de prospectos del día. La hoja
/// arma el bloque cada madrugada y pasa a mañana los que no se contactaron.
class TodayScreen extends StatefulWidget {
  const TodayScreen({super.key, required this.api});

  final SheetsApi api;

  @override
  State<TodayScreen> createState() => _TodayScreenState();
}

class _TodayScreenState extends State<TodayScreen> {
  TodayData? _data;
  ({Set<String> done, Set<String> skipped}) _memory = (done: const {}, skipped: const {});
  DailyGoals _goals = const DailyGoals();
  String? _error;
  bool _loading = true;

  @override
  void initState() {
    super.initState();
    _showLast();
    _load();
    SheetsNative.launchAction.addListener(_onLaunchAction);
  }

  @override
  void dispose() {
    SheetsNative.launchAction.removeListener(_onLaunchAction);
    super.dispose();
  }

  /// "Empezar sesión" desde el widget de la pantalla de inicio.
  void _onLaunchAction() {
    final data = _data;
    if (SheetsNative.launchAction.value != 'sesion' || data == null || _loading) return;
    SheetsNative.launchAction.value = null;
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (mounted) _startSession(data);
    });
  }

  /// Prospectos del bloque que faltan: sin los que ya marcaste hoy y con
  /// los que saltaste al final.
  List<SheetContact> _sessionList(TodayData data) =>
      SessionMemory.order(data.block, data.today, done: _memory.done, skipped: _memory.skipped);

  /// Seguimientos que faltan hoy (van en su propio panel).
  List<SheetContact> _pendingFollowUps(TodayData data) =>
      SessionMemory.order(data.followUps, data.today, done: _memory.done, skipped: _memory.skipped);

  /// Sesión de llamadas con los prospectos nuevos del bloque; sigue desde
  /// donde quedaste. Los seguimientos van aparte.
  Future<void> _startSession(TodayData data) async {
    await Navigator.of(context).push(MaterialPageRoute(
        builder: (_) => CallSessionScreen(api: widget.api, contacts: _sessionList(data), today: data.today)));
    _load();
  }

  Future<void> _openFollowUps(TodayData data) async {
    await Navigator.of(context)
        .push(MaterialPageRoute(builder: (_) => FollowUpsScreen(api: widget.api, initial: data)));
    _load();
  }

  /// Muestra al instante lo último guardado mientras responde la hoja.
  Future<void> _showLast() async {
    final last = await widget.api.lastToday();
    if (mounted && last != null && _data == null) setState(() => _data = last);
  }

  Future<void> _load() async {
    setState(() => _loading = true);
    try {
      final data = await widget.api.today();
      final goals = await GoalsStore.load();
      final memory = await SessionMemory.load(data.today);
      unawaited(SheetsReminders.sync(data));
      if (!mounted) return;
      setState(() {
        _memory = memory;
        _goals = goals;
        _data = data;
        _error = null;
        _loading = false;
      });
      _onLaunchAction();
    } catch (e) {
      if (!mounted) return;
      setState(() {
        _error = '$e';
        _loading = false;
      });
    }
  }

  Future<void> _open(SheetContact c) async {
    await Navigator.of(context).push(MaterialPageRoute(
        builder: (_) => SheetContactScreen(api: widget.api, contact: c)));
    _load();
  }

  Future<void> _contact(SheetContact c, {required bool whatsapp}) async {
    final updated = await contactAndLog(context, widget.api, c, whatsapp: whatsapp);
    if (updated != null) _load();
  }

  Future<void> _delete(SheetContact c) async {
    final ok = await confirm(
      context,
      title: '¿Borrar a ${c.name}?',
      message: 'Se quita de "Contactos calificados". La fila completa queda '
          'copiada en la pestaña "Borrados" de la hoja, por si la necesitas.',
      action: 'Borrar',
    );
    if (!ok || !mounted) return;
    try {
      await widget.api.delete(c);
      if (!mounted) return;
      showSnack(context, '${c.name} borrado');
      _load();
    } catch (e) {
      if (mounted) showSnack(context, '$e');
    }
  }

  Future<void> _notInterested(SheetContact c) async {
    final ok = await confirm(
      context,
      title: '¿${c.name} no está interesado?',
      message: 'Queda con estado "No interesado", sin seguimiento, y ya no '
          'sale en Hoy ni en los bloques.',
      action: 'No está interesado',
    );
    if (!ok || !mounted) return;
    try {
      await widget.api.notInterested(c);
      if (!mounted) return;
      showSnack(context, '${c.name}: no interesado');
      _load();
    } catch (e) {
      if (mounted) showSnack(context, '$e');
    }
  }

  Widget _card(SheetContact c, {bool followUp = false}) => SheetContactCard(
        contact: c,
        done: !followUp && _data != null && c.contactedOn(_data!.today),
        showFollowUp: followUp,
        onTap: () => _open(c),
        onCall: () => _contact(c, whatsapp: false),
        onWhatsapp: () => _contact(c, whatsapp: true),
        onDelete: () => _delete(c),
        onNotInterested: () => _notInterested(c),
      );

  @override
  Widget build(BuildContext context) {
    final data = _data;
    final theme = Theme.of(context);
    if (data == null) {
      return _loading
          ? const Center(child: CircularProgressIndicator())
          : _ErrorView(message: _error ?? 'Sin datos', onRetry: _load);
    }
    final s = data.stats;
    final done = data.doneInBlock;
    final total = data.block.length;
    final sessionCount = _sessionList(data).length;
    final followUps = _pendingFollowUps(data);
    final answeredFollowUps = followUps.where(hasAnswered).length;
    final best = data.bestHours;
    final contactsToday = s.calls + s.whatsapps;
    return RefreshIndicator(
      onRefresh: _load,
      child: ListView(
        padding: const EdgeInsets.fromLTRB(16, 8, 16, 32),
        children: [
          if (_loading)
            const Padding(
              padding: EdgeInsets.only(bottom: 8),
              child: LinearProgressIndicator(minHeight: 2),
            ),
          Text(appointmentLabel(data.today, withTime: false),
              style: theme.textTheme.titleLarge?.copyWith(fontWeight: FontWeight.bold)),
          if (_error != null)
            Padding(
              padding: const EdgeInsets.only(top: 8),
              child: Text(_error!, style: TextStyle(color: theme.colorScheme.error)),
            ),
          if (best != null)
            Padding(
              padding: const EdgeInsets.only(top: 4),
              child: Text('⏰ Tus mejores horas son de ${best.label}',
                  style: const TextStyle(color: Color(0xFF42A5F5))),
            ),
          const SizedBox(height: 12),
          FilledButton.icon(
            style: FilledButton.styleFrom(minimumSize: const Size.fromHeight(52)),
            onPressed: sessionCount == 0 ? null : () => _startSession(data),
            icon: const Icon(Icons.play_arrow),
            label: Text(sessionCount == 0
                ? 'No hay prospectos pendientes'
                : 'Empezar sesión de llamadas ($sessionCount)'),
          ),
          const SizedBox(height: 8),
          OutlinedButton.icon(
            style: OutlinedButton.styleFrom(minimumSize: const Size.fromHeight(48)),
            onPressed: () => _openFollowUps(data),
            icon: const Icon(Icons.forum_outlined),
            label: Text(followUps.isEmpty
                ? 'Seguimientos: al día ✅'
                : 'Seguimientos (${followUps.length})'
                    '${answeredFollowUps > 0 ? ' · $answeredFollowUps contestaron' : ''}'),
          ),
          ValueListenableBuilder<int>(
            valueListenable: SheetsApi.pendingCount,
            builder: (context, n, _) => n == 0
                ? const SizedBox.shrink()
                : Card(
                    color: const Color(0x33FFA726),
                    margin: const EdgeInsets.only(top: 8),
                    child: ListTile(
                      leading: const Icon(Icons.cloud_upload_outlined, color: Color(0xFFFFA726)),
                      title: Text('$n sin enviar a la hoja'),
                      subtitle: const Text('Se guardaron sin internet. Se envían solos.'),
                      trailing: TextButton(
                        onPressed: () async {
                          final sent = await widget.api.sendPending();
                          if (!context.mounted) return;
                          showSnack(context, sent == 0
                              ? 'Todavía sin conexión con la hoja'
                              : '$sent enviados a la hoja ✅');
                          if (sent > 0) _load();
                        },
                        child: const Text('Enviar'),
                      ),
                    ),
                  ),
          ),
          Wrap(
            alignment: WrapAlignment.end,
            children: [
              TextButton.icon(
                onPressed: () => Navigator.of(context)
                    .push(MaterialPageRoute(builder: (_) => AskSheetScreen(api: widget.api))),
                icon: const Icon(Icons.manage_search),
                label: const Text('Pregúntale'),
              ),
              TextButton.icon(
                onPressed: () => Navigator.of(context)
                    .push(MaterialPageRoute(builder: (_) => ObjectionsScreen(api: widget.api))),
                icon: const Icon(Icons.record_voice_over_outlined),
                label: const Text('Me dijo…'),
              ),
              TextButton.icon(
                onPressed: () async {
                  await Navigator.of(context)
                      .push(MaterialPageRoute(builder: (_) => PartnersScreen(api: widget.api)));
                  _load();
                },
                icon: const Icon(Icons.handshake_outlined),
                label: const Text('Socios'),
              ),
              TextButton.icon(
                onPressed: () => Navigator.of(context)
                    .push(MaterialPageRoute(builder: (_) => ThermometerScreen(api: widget.api))),
                icon: const Icon(Icons.thermostat),
                label: const Text('Termómetro'),
              ),
              TextButton.icon(
                onPressed: () => Navigator.of(context).push(
                    MaterialPageRoute(builder: (_) => EventsScreen(api: widget.api))),
                icon: const Icon(Icons.groups_outlined),
                label: const Text('Eventos'),
              ),
              TextButton.icon(
                onPressed: () async {
                  final created = await Navigator.of(context).push<SheetContact>(
                      MaterialPageRoute(builder: (_) => AddSheetContactScreen(api: widget.api)));
                  if (created != null) _load();
                },
                icon: const Icon(Icons.person_add_alt),
                label: const Text('Nuevo contacto'),
              ),
            ],
          ),
          Card(
            child: Padding(
              padding: const EdgeInsets.fromLTRB(16, 12, 16, 12),
              child: Row(children: [
                Expanded(
                  child: _GoalBar(
                      label: 'Contactos', value: contactsToday, goal: _goals.contacts, color: gold),
                ),
                const SizedBox(width: 16),
                Expanded(
                  child: _GoalBar(
                      label: 'Conversaciones',
                      value: s.answered,
                      goal: _goals.conversations,
                      color: const Color(0xFF2EBD85)),
                ),
              ]),
            ),
          ),
          if (data.birthdays.isNotEmpty)
            SectionCard(
              title: 'Cumpleaños',
              icon: Icons.cake_outlined,
              child: Column(
                children: [
                  for (final c in data.birthdays)
                    ListTile(
                      dense: true,
                      contentPadding: EdgeInsets.zero,
                      leading: Text(c.daysToBirthday == 0 ? '🎂' : '🎈',
                          style: const TextStyle(fontSize: 22)),
                      title: Text(c.name),
                      subtitle: Text(switch (c.daysToBirthday) {
                        0 => '¡Hoy!',
                        1 => 'Mañana',
                        final d => 'En $d días (${birthdayLabel(c.birthday)})',
                      }),
                      trailing: c.daysToBirthday == 0 && c.phone.isNotEmpty
                          ? FilledButton.tonal(
                              onPressed: () => whatsappPhone(context, c.phone,
                                  text: fillMessage(
                                      data.situations['Cumpleaños'] ??
                                          '¡Feliz cumpleaños, {nombre}! 🎉 Un abrazo.',
                                      c)),
                              child: const Text('Felicitar'),
                            )
                          : null,
                      onTap: () => _open(c),
                    ),
                ],
              ),
            ),
          if (data.rescueCount > 0)
            Card(
              color: const Color(0xFFFFA726).withValues(alpha: 0.12),
              child: ListTile(
                leading: const Text('🚑', style: TextStyle(fontSize: 24)),
                title: Text('${data.rescueCount} ${data.rescueCount == 1 ? 'interesado' : 'interesados'} por rescatar'),
                subtitle: const Text('Llevan 14 días o más sin que les escribas'),
                trailing: const Icon(Icons.chevron_right),
                onTap: () async {
                  await Navigator.of(context).push(MaterialPageRoute(
                      builder: (_) => RescueScreen(api: widget.api, situations: data.situations)));
                  _load();
                },
              ),
            ),
          if (data.videosOpened.isNotEmpty)
            SectionCard(
              title: 'Abrieron tu video',
              icon: Icons.ondemand_video_outlined,
              child: Column(children: [
                for (final v in data.videosOpened)
                  ListTile(
                    dense: true,
                    contentPadding: EdgeInsets.zero,
                    leading: const Text('🎬', style: TextStyle(fontSize: 22)),
                    title: Text(v.name),
                    subtitle: Text([
                      if (v.when != null) appointmentLabel(v.when!),
                      if (v.times > 1) '${v.times} veces',
                      'llámalo ahora que lo tiene fresco',
                    ].join(' · ')),
                    trailing: const Icon(Icons.chevron_right),
                    onTap: () async {
                      try {
                        final c = (await widget.api.contact(SheetContact.fromJson({'sno': v.sno, 'nombre': v.name}))).$1;
                        if (!context.mounted) return;
                        await _open(c);
                      } catch (e) {
                        if (context.mounted) showSnack(context, '$e');
                      }
                    },
                  ),
              ]),
            ),
          TodayActionsCard(
            api: widget.api,
            actions: data.actions,
            today: data.today,
            onChanged: _load,
            onOpenContact: (a) async {
              try {
                final c = (await widget.api.contact(SheetContact.fromJson({'sno': a.sno, 'fila': a.row, 'nombre': a.contactName}))).$1;
                if (!mounted) return;
                await _open(c);
              } catch (e) {
                if (mounted) showSnack(this.context, '$e');
              }
            },
          ),
          ConfirmAppointmentsCard(api: widget.api, data: data, onChanged: _load),
          RepurchaseCard(api: widget.api, items: data.repurchases, onChanged: _load),
          ClientNoticesCard(api: widget.api, data: data, onChanged: _load),
          LowStockCard(api: widget.api, items: data.lowStock, onChanged: _load),
          if (data.quietPartners > 0)
            Card(
              child: ListTile(
                leading: const Text('😴', style: TextStyle(fontSize: 24)),
                title: Text(data.quietPartners == 1
                    ? '1 socio lleva tiempo quieto'
                    : '${data.quietPartners} socios llevan tiempo quietos'),
                subtitle: const Text('Escríbeles para que vuelvan a moverse'),
                trailing: const Icon(Icons.chevron_right),
                onTap: () async {
                  await Navigator.of(context)
                      .push(MaterialPageRoute(builder: (_) => PartnersScreen(api: widget.api)));
                  _load();
                },
              ),
            ),
          if (data.partnerFollowUpsDue > 0)
            Card(
              child: ListTile(
                leading: const Text('🤝', style: TextStyle(fontSize: 24)),
                title: Text(data.partnerFollowUpsDue == 1
                    ? '1 seguimiento de tus socios para hoy'
                    : '${data.partnerFollowUpsDue} seguimientos de tus socios para hoy'),
                subtitle: const Text('Recuérdales a quién deben escribir'),
                trailing: const Icon(Icons.chevron_right),
                onTap: () async {
                  await Navigator.of(context)
                      .push(MaterialPageRoute(builder: (_) => PartnersScreen(api: widget.api)));
                  _load();
                },
              ),
            ),
          if (data.secondChanceCount > 0)
            Card(
              child: ListTile(
                leading: const Text('🔄', style: TextStyle(fontSize: 24)),
                title: Text('${data.secondChanceCount} para una segunda oportunidad'),
                subtitle: const Text('Dijeron que no hace 3 meses o más'),
                trailing: const Icon(Icons.chevron_right),
                onTap: () async {
                  await Navigator.of(context).push(MaterialPageRoute(
                      builder: (_) => RescueScreen(api: widget.api, situations: data.situations, secondChance: true)));
                  _load();
                },
              ),
            ),
          if (data.startupDue.isNotEmpty)
            SectionCard(
              title: 'Arranque de tu equipo',
              icon: Icons.rocket_launch_outlined,
              child: Column(children: [
                for (final x in data.startupDue)
                  ListTile(
                    dense: true,
                    contentPadding: EdgeInsets.zero,
                    title: Text(x.name),
                    subtitle: Text(x.delay > 0 ? '${x.step} · atrasado ${x.delay} ${x.delay == 1 ? 'día' : 'días'}' : '${x.step} · hoy'),
                    trailing: const Icon(Icons.chevron_right),
                    onTap: () async {
                      await Navigator.of(context)
                          .push(MaterialPageRoute(builder: (_) => StartupScreen(api: widget.api)));
                      _load();
                    },
                  ),
              ]),
            ),
          StatusIdeaCard(api: widget.api),
          if (data.appointments.isNotEmpty) ...[
            _Header('Próximas citas', data.appointments.length, null),
            for (final c in data.appointments) _card(c, followUp: true),
          ],
          const SizedBox(height: 4),
          SectionCard(
            title: 'Bloque del día',
            icon: Icons.view_agenda_outlined,
            trailing: Text('$done de $total',
                style: theme.textTheme.titleMedium?.copyWith(color: gold)),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                ClipRRect(
                  borderRadius: BorderRadius.circular(4),
                  child: LinearProgressIndicator(
                    value: total == 0 ? 0 : done / total,
                    minHeight: 10,
                    color: gold,
                    backgroundColor: theme.colorScheme.outlineVariant,
                  ),
                ),
                const SizedBox(height: 12),
                Wrap(
                  spacing: 6,
                  runSpacing: 6,
                  children: [
                    Pill(label: '📞 ${plural(s.calls, 'llamada', 'llamadas')}', dense: false),
                    Pill(label: '💬 ${s.whatsapps} WhatsApp', dense: false),
                    Pill(
                        label: '✅ ${s.answered} contestaron',
                        color: const Color(0xFF2EBD85),
                        dense: false),
                    Pill(
                        label: '🔕 ${s.noAnswer} no contestaron',
                        color: const Color(0xFFFFA726),
                        dense: false),
                    if (s.interested > 0)
                      Pill(
                          label: '⭐ ${s.interested} interesados',
                          color: const Color(0xFF66BB6A),
                          dense: false),
                  ],
                ),
                const SizedBox(height: 8),
                Text(
                  'Los que no contactes hoy pasan solos al bloque de mañana. '
                  'Tamaño del bloque: ${data.blockSize} (se cambia en la pestaña '
                  '"App Mi Red" de la hoja).',
                  style: theme.textTheme.bodySmall
                      ?.copyWith(color: theme.colorScheme.outline),
                ),
              ],
            ),
          ),
          _Header('Seguimientos para hoy', followUps.length,
              'Lo que quedó pendiente: confirmar respuestas, volver a llamar, citas.'),
          if (followUps.isEmpty)
            const _Empty('No tienes seguimientos pendientes para hoy. ✅')
          else ...[
            for (final c in followUps.take(5)) _card(c, followUp: true),
            if (followUps.length > 5)
              TextButton(
                onPressed: () => _openFollowUps(data),
                child: Text('Ver los ${followUps.length} seguimientos'),
              ),
          ],
          _Header('Prospectos del bloque', total, null),
          if (data.block.isEmpty)
            const _Empty('No hay prospectos disponibles para el bloque. '
                'Agrega contactos o revisa que tengan estado Pendiente.')
          else
            for (final c in data.block) _card(c),
        ],
      ),
    );
  }
}

class _GoalBar extends StatelessWidget {
  const _GoalBar({required this.label, required this.value, required this.goal, required this.color});

  final String label;
  final int value;
  final int goal;
  final Color color;

  @override
  Widget build(BuildContext context) => Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Text('$label: $value/$goal${value >= goal ? ' ✅' : ''}',
              style: Theme.of(context).textTheme.bodySmall),
          const SizedBox(height: 4),
          ClipRRect(
            borderRadius: BorderRadius.circular(4),
            child: LinearProgressIndicator(
              value: goal == 0 ? 1 : (value / goal).clamp(0, 1).toDouble(),
              minHeight: 8,
              color: color,
              backgroundColor: Theme.of(context).colorScheme.outlineVariant,
            ),
          ),
        ],
      );
}

class _Header extends StatelessWidget {
  const _Header(this.title, this.count, this.subtitle);

  final String title;
  final int count;
  final String? subtitle;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Padding(
      padding: const EdgeInsets.fromLTRB(4, 16, 4, 8),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              Text(title, style: theme.textTheme.titleMedium),
              const SizedBox(width: 8),
              Badge(label: Text('$count'), backgroundColor: gold, textColor: Colors.black),
            ],
          ),
          if (subtitle != null)
            Text(subtitle!,
                style: theme.textTheme.bodySmall
                    ?.copyWith(color: theme.colorScheme.outline)),
        ],
      ),
    );
  }
}

class _Empty extends StatelessWidget {
  const _Empty(this.text);

  final String text;

  @override
  Widget build(BuildContext context) => Card(
        child: Padding(padding: const EdgeInsets.all(16), child: Text(text)),
      );
}

class _ErrorView extends StatelessWidget {
  const _ErrorView({required this.message, required this.onRetry});

  final String message;
  final VoidCallback onRetry;

  @override
  Widget build(BuildContext context) => Center(
        child: Padding(
          padding: const EdgeInsets.all(24),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              Icon(Icons.cloud_off_outlined,
                  size: 56, color: Theme.of(context).colorScheme.outline),
              const SizedBox(height: 12),
              Text(message, textAlign: TextAlign.center),
              const SizedBox(height: 16),
              FilledButton(onPressed: onRetry, child: const Text('Reintentar')),
            ],
          ),
        ),
      );
}

/// Vista de error reutilizable por las demás pantallas de Sheets.
Widget sheetsErrorView(String message, VoidCallback onRetry) =>
    _ErrorView(message: message, onRetry: onRetry);
