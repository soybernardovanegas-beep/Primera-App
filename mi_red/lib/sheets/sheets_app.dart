import 'dart:async';

import 'package:flutter/material.dart';

import '../theme.dart';
import '../widgets/common.dart';
import 'cleanup_screen.dart';
import 'events_screen.dart';
import 'progress_screen.dart';
import 'qualify_screen.dart';
import 'sheets_api.dart';
import 'sheets_contacts_screen.dart';
import 'sheets_models.dart';
import 'sheets_native.dart';
import 'sheets_offline.dart';
import 'sheets_onboarding.dart';
import 'sheets_reminders.dart';
import 'today_screen.dart';

/// Mi Red Sheets: la versión de Mi Red conectada a la hoja de Google Sheets.
class MiRedSheetsApp extends StatelessWidget {
  const MiRedSheetsApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'Mi Red Sheets',
      debugShowCheckedModeBanner: false,
      theme: buildMiRedTheme(),
      home: const _SheetsGate(),
    );
  }
}

/// Muestra la conexión con la hoja si aún no está configurada.
class _SheetsGate extends StatefulWidget {
  const _SheetsGate();

  @override
  State<_SheetsGate> createState() => _SheetsGateState();
}

class _SheetsGateState extends State<_SheetsGate> {
  SheetsConnection? _connection;
  bool _loading = true;

  @override
  void initState() {
    super.initState();
    SheetsConnection.load().then((c) {
      if (mounted) {
        setState(() {
          _connection = c;
          _loading = false;
        });
      }
    });
  }

  @override
  Widget build(BuildContext context) {
    if (_loading) {
      return const Scaffold(body: Center(child: CircularProgressIndicator()));
    }
    final connection = _connection;
    if (connection == null) {
      return SheetsSetupScreen(
        onConnected: (c) => setState(() => _connection = c),
      );
    }
    return SheetsShell(
      api: SheetsApi(connection),
      onDisconnect: () async {
        await SheetsConnection.clear();
        if (mounted) setState(() => _connection = null);
      },
    );
  }
}

/// Pegar la dirección de la aplicación web y el token de la hoja.
class SheetsSetupScreen extends StatefulWidget {
  const SheetsSetupScreen({super.key, required this.onConnected});

  final ValueChanged<SheetsConnection> onConnected;

  @override
  State<SheetsSetupScreen> createState() => _SheetsSetupScreenState();
}

class _SheetsSetupScreenState extends State<SheetsSetupScreen> {
  final _formKey = GlobalKey<FormState>();
  final _url = TextEditingController();
  final _token = TextEditingController();
  bool _testing = false;
  String? _error;

  @override
  void dispose() {
    _url.dispose();
    _token.dispose();
    super.dispose();
  }

  Future<void> _connect() async {
    if (!_formKey.currentState!.validate()) return;
    setState(() {
      _testing = true;
      _error = null;
    });
    final connection =
        SheetsConnection(url: _url.text.trim(), token: _token.text.trim());
    try {
      final info = await SheetsApi(connection).ping();
      await connection.save();
      if (!mounted) return;
      showSnack(context, 'Conectado a "${info.name}" ✅');
      final saved = await PhoneContactsStore.load();
      if (saved.isNotEmpty && mounted) {
        final upload = await confirm(
          context,
          title: 'Tienes ${saved.length} contactos guardados del celular',
          message: '¿Los subimos ahora a tu hoja "${info.name}"? Los que ya estén no se repiten.',
          action: 'Subir',
        );
        if (upload && mounted) {
          await Navigator.of(context).push(MaterialPageRoute(
              builder: (_) => ImportPhoneContactsScreen(api: SheetsApi(connection))));
        }
      }
      widget.onConnected(connection);
    } catch (e) {
      if (mounted) {
        setState(() {
          _testing = false;
          _error = '$e';
        });
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Scaffold(
      body: SafeArea(
        child: Form(
          key: _formKey,
          child: ListView(
            padding: const EdgeInsets.all(24),
            children: [
              const SizedBox(height: 24),
              Text.rich(
                TextSpan(children: [
                  const TextSpan(text: 'Mi'),
                  TextSpan(text: 'Red', style: TextStyle(color: theme.colorScheme.primary)),
                  const TextSpan(text: ' Sheets 📊'),
                ]),
                textAlign: TextAlign.center,
                style: theme.textTheme.headlineMedium
                    ?.copyWith(fontWeight: FontWeight.bold),
              ),
              const SizedBox(height: 12),
              const Text(
                'Conecta la app con tu hoja de Google Sheets. En la hoja abre el '
                'menú "Mi Red App → Ver datos de conexión para la app" y copia '
                'los dos datos aquí.',
                textAlign: TextAlign.center,
              ),
              const SizedBox(height: 16),
              Card(
                child: Padding(
                  padding: const EdgeInsets.all(12),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.stretch,
                    children: [
                      const Text('¿Primera vez? ¿Aún no tienes la hoja?',
                          style: TextStyle(fontWeight: FontWeight.w600)),
                      const SizedBox(height: 4),
                      const Text('Trae los contactos de tu celular y crea tu hoja de Google paso a paso. '
                          'Si no tienes cuenta de Google, ahí mismo la creas.'),
                      const SizedBox(height: 8),
                      FilledButton.tonalIcon(
                        onPressed: () => Navigator.of(context)
                            .push(MaterialPageRoute(builder: (_) => const GoogleSheetGuideScreen())),
                        icon: const Icon(Icons.rocket_launch_outlined),
                        label: const Text('Empezar paso a paso'),
                      ),
                    ],
                  ),
                ),
              ),
              const SizedBox(height: 16),
              TextFormField(
                controller: _url,
                keyboardType: TextInputType.url,
                decoration: const InputDecoration(
                  labelText: 'Dirección de la aplicación web',
                  hintText: 'https://script.google.com/macros/s/.../exec',
                ),
                validator: (v) => SheetsConnection.validateUrl(v ?? ''),
              ),
              const SizedBox(height: 12),
              TextFormField(
                controller: _token,
                decoration: const InputDecoration(labelText: 'Token'),
                validator: (v) =>
                    (v ?? '').trim().length < 16 ? 'Pega el token completo' : null,
              ),
              if (_error != null)
                Padding(
                  padding: const EdgeInsets.only(top: 16),
                  child: Text(_error!,
                      textAlign: TextAlign.center,
                      style: TextStyle(color: theme.colorScheme.error)),
                ),
              const SizedBox(height: 24),
              FilledButton(
                onPressed: _testing ? null : _connect,
                child: _testing
                    ? const SizedBox(
                        width: 22, height: 22, child: CircularProgressIndicator(strokeWidth: 2))
                    : const Text('Conectar'),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

/// Navegación: Hoy · Contactos · Registro · Ajustes.
class SheetsShell extends StatefulWidget {
  const SheetsShell({super.key, required this.api, required this.onDisconnect});

  final SheetsApi api;
  final VoidCallback onDisconnect;

  @override
  State<SheetsShell> createState() => _SheetsShellState();
}

class _SheetsShellState extends State<SheetsShell> {
  int _index = 0;
  Timer? _retry;

  @override
  void initState() {
    super.initState();
    SheetsNative.init();
    SheetsNative.launchAction.addListener(_toToday);
    _toToday();
    // Lo guardado sin internet se reintenta cada 2 minutos con la app abierta.
    unawaited(widget.api.sendPending());
    _retry = Timer.periodic(const Duration(minutes: 2), (_) => widget.api.sendPending());
  }

  @override
  void dispose() {
    _retry?.cancel();
    SheetsNative.launchAction.removeListener(_toToday);
    super.dispose();
  }

  void _toToday() {
    if (SheetsNative.launchAction.value == 'sesion' && _index != 0) setState(() => _index = 0);
  }

  @override
  Widget build(BuildContext context) {
    final api = widget.api;
    final body = switch (_index) {
      0 => TodayScreen(key: const ValueKey('hoy'), api: api),
      1 => QualifyScreen(key: const ValueKey('calificar'), api: api),
      2 => SheetsContactsScreen(key: const ValueKey('contactos'), api: api),
      3 => ProgressScreen(
          key: const ValueKey('avance'),
          api: api,
          onOpenLog: () => Navigator.of(context).push(MaterialPageRoute(
              builder: (_) => Scaffold(
                    appBar: AppBar(),
                    body: DailyLogScreen(api: api),
                  ))),
        ),
      _ => SheetsSettingsScreen(api: api, onDisconnect: widget.onDisconnect),
    };
    return Scaffold(
      body: SafeArea(bottom: false, child: body),
      bottomNavigationBar: NavigationBar(
        selectedIndex: _index,
        onDestinationSelected: (i) => setState(() => _index = i),
        destinations: const [
          NavigationDestination(icon: Icon(Icons.today_outlined), label: 'Hoy'),
          NavigationDestination(icon: Icon(Icons.fact_check_outlined), label: 'Calificar'),
          NavigationDestination(icon: Icon(Icons.people_outline), label: 'Contactos'),
          NavigationDestination(icon: Icon(Icons.insights_outlined), label: 'Avance'),
          NavigationDestination(icon: Icon(Icons.settings_outlined), label: 'Ajustes'),
        ],
      ),
    );
  }
}

/// "Registro diario IA": un resumen por día, escrito por Gemini.
class DailyLogScreen extends StatefulWidget {
  const DailyLogScreen({super.key, required this.api});

  final SheetsApi api;

  @override
  State<DailyLogScreen> createState() => _DailyLogScreenState();
}

class _DailyLogScreenState extends State<DailyLogScreen> {
  List<DailyLog>? _logs;
  String? _error;
  bool _generating = false;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final logs = await widget.api.dailyLogs();
      if (mounted) {
        setState(() {
          _logs = logs;
          _error = null;
        });
      }
    } catch (e) {
      if (mounted) setState(() => _error = '$e');
    }
  }

  Future<void> _generate() async {
    setState(() => _generating = true);
    try {
      await widget.api.summarizeToday();
      await _load();
    } catch (e) {
      if (mounted) showSnack(context, '$e');
    } finally {
      if (mounted) setState(() => _generating = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final logs = _logs;
    if (logs == null) {
      return _error == null
          ? const Center(child: CircularProgressIndicator())
          : sheetsErrorView(_error!, _load);
    }
    return RefreshIndicator(
      onRefresh: _load,
      child: ListView(
        padding: const EdgeInsets.fromLTRB(16, 8, 16, 32),
        children: [
          const ScreenHeader(
            title: 'Registro diario',
            subtitle: 'Cada noche la hoja resume tu día y tu semana con Gemini.',
          ),
          FilledButton.icon(
            onPressed: _generating ? null : _generate,
            icon: _generating
                ? const SizedBox(
                    width: 18, height: 18, child: CircularProgressIndicator(strokeWidth: 2))
                : const Icon(Icons.auto_awesome),
            label: Text(_generating ? 'Generando…' : 'Generar el registro de hoy'),
          ),
          const SizedBox(height: 12),
          if (logs.isEmpty)
            const EmptyState(
              icon: Icons.auto_awesome_outlined,
              message: 'Aún no hay días registrados. El primero aparece esta noche.',
            ),
          for (final log in logs)
            SectionCard(
              title: appointmentLabel(log.date, withTime: false),
              icon: Icons.event_note_outlined,
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Wrap(
                    spacing: 6,
                    runSpacing: 6,
                    children: [
                      Pill(label: '📞 ${log.stats.calls}'),
                      Pill(label: '💬 ${log.stats.whatsapps}'),
                      Pill(label: '✅ ${log.stats.answered}', color: const Color(0xFF2EBD85)),
                      Pill(label: '🔕 ${log.stats.noAnswer}', color: const Color(0xFFFFA726)),
                      if (log.stats.interested > 0)
                        Pill(label: '⭐ ${log.stats.interested}', color: const Color(0xFF66BB6A)),
                      Pill(
                        label: 'Bloque ${log.stats.contactedFromBlock}/${log.stats.assigned}',
                        color: theme.colorScheme.outline,
                      ),
                      if (log.stats.carriedOver > 0)
                        Pill(
                          label: '↪ ${log.stats.carriedOver} a mañana',
                          color: theme.colorScheme.outline,
                        ),
                    ],
                  ),
                  if (log.summary.isNotEmpty) ...[
                    const SizedBox(height: 12),
                    Text(log.summary),
                  ],
                ],
              ),
            ),
        ],
      ),
    );
  }
}

/// Ajustes: qué hoja está conectada y cómo desconectarla.
class SheetsSettingsScreen extends StatefulWidget {
  const SheetsSettingsScreen({super.key, required this.api, required this.onDisconnect});

  final SheetsApi api;
  final VoidCallback onDisconnect;

  @override
  State<SheetsSettingsScreen> createState() => _SheetsSettingsScreenState();
}

class _SheetsSettingsScreenState extends State<SheetsSettingsScreen> {
  SheetInfo? _info;
  String? _error;
  WhatsappApp? _whatsapp;
  ({bool daily, TimeOfDay time, bool appointments})? _reminders;

  @override
  void initState() {
    super.initState();
    SheetsReminders.load().then((r) {
      if (mounted) setState(() => _reminders = r);
    });
    WhatsappApp.load().then((app) {
      if (mounted) setState(() => _whatsapp = app);
    });
    widget.api.ping().then((info) {
      if (mounted) setState(() => _info = info);
    }).catchError((Object e) {
      if (mounted) setState(() => _error = '$e');
    });
  }

  bool _backingUp = false;
  bool _busyExtra = false;

  Future<void> _extra(Future<String> Function() action) async {
    setState(() => _busyExtra = true);
    try {
      final msg = await action();
      if (mounted) showSnack(context, msg);
    } catch (e) {
      if (!mounted) return;
      final t = '$e';
      showSnack(
          context,
          t.contains('MailApp') || t.toLowerCase().contains('permis') || t.contains('authoriz')
              ? 'Falta un permiso nuevo: en la hoja usa una vez Mi Red App → 1. Configurar la hoja y acéptalo.'
              : t);
    } finally {
      if (mounted) setState(() => _busyExtra = false);
    }
  }

  Future<void> _backup() async {
    setState(() => _backingUp = true);
    try {
      final r = await widget.api.backupNow();
      if (!mounted) return;
      showSnack(context, 'Copia guardada en tu Google Drive: ${r.name} ✅');
      final info = await widget.api.ping();
      if (mounted) setState(() => _info = info);
    } catch (e) {
      if (!mounted) return;
      final msg = '$e';
      showSnack(
          context,
          msg.contains('DriveApp') || msg.toLowerCase().contains('permis')
              ? 'Falta el permiso de Google Drive: en la hoja usa una vez el menú '
                  'Mi Red App → 1. Configurar la hoja y acéptalo.'
              : msg);
    } finally {
      if (mounted) setState(() => _backingUp = false);
    }
  }

  /// Reprograma los avisos con el último "Hoy" guardado.
  Future<void> _resync() async {
    final last = await widget.api.lastToday();
    if (last != null) await SheetsReminders.sync(last);
  }

  @override
  Widget build(BuildContext context) {
    final info = _info;
    return ListView(
      padding: const EdgeInsets.fromLTRB(16, 8, 16, 32),
      children: [
        const ScreenHeader(title: 'Ajustes'),
        SectionCard(
          title: 'Hoja conectada',
          icon: Icons.table_chart_outlined,
          child: info == null
              ? Text(_error ?? 'Consultando…')
              : Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(info.name, style: Theme.of(context).textTheme.titleMedium),
                    const SizedBox(height: 8),
                    Text('Bloque diario: ${info.blockSize} prospectos'),
                    Text(info.hasGemini
                        ? 'Resumen diario con Gemini: activado ✅'
                        : 'Resumen diario con Gemini: falta guardar la clave '
                            '(menú Mi Red App → Guardar clave de Gemini).'),
                    const SizedBox(height: 8),
                    Text(
                      'El tamaño del bloque y la hora del resumen se cambian en la '
                      'pestaña "App Mi Red" de la hoja.',
                      style: TextStyle(color: Theme.of(context).colorScheme.outline),
                    ),
                  ],
                ),
        ),
        SectionCard(
          title: 'Copia de seguridad',
          icon: Icons.backup_outlined,
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(info?.lastBackup == null
                  ? 'Cada domingo la hoja guarda una copia completa en tu Google Drive '
                      '(carpeta "Copias de Mi Red", las últimas 8).'
                  : 'Última copia: ${appointmentLabel(info!.lastBackup!, withTime: false)}. '
                      'Se hace sola cada domingo en tu Google Drive (carpeta "Copias de Mi Red").'),
              const SizedBox(height: 8),
              OutlinedButton.icon(
                onPressed: _backingUp ? null : _backup,
                icon: _backingUp
                    ? const SizedBox(width: 16, height: 16, child: CircularProgressIndicator(strokeWidth: 2))
                    : const Icon(Icons.backup_outlined),
                label: const Text('Hacer una copia ahora'),
              ),
            ],
          ),
        ),
        SectionCard(
          title: 'Tablero y resumen semanal',
          icon: Icons.insights_outlined,
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              const Text('La pestaña "Tablero" de tu hoja tiene gráficos que se actualizan solos cada mañana. '
                  'Cada domingo a las 6 p. m. te llega a tu correo de Google el resumen de tu semana '
                  '(se apaga en la pestaña "App Mi Red").'),
              const SizedBox(height: 8),
              Wrap(spacing: 8, runSpacing: 8, children: [
                OutlinedButton.icon(
                  onPressed: _busyExtra ? null : () => _extra(() async {
                    await widget.api.refreshDashboard();
                    return 'Tablero actualizado: ábrelo en la pestaña "Tablero" de tu hoja';
                  }),
                  icon: const Icon(Icons.bar_chart),
                  label: const Text('Actualizar tablero'),
                ),
                OutlinedButton.icon(
                  onPressed: _busyExtra ? null : () => _extra(() async {
                    final mail = await widget.api.sendWeeklySummary();
                    return 'Resumen enviado a $mail ✅';
                  }),
                  icon: const Icon(Icons.mail_outline),
                  label: const Text('Enviarme el resumen ahora'),
                ),
              ]),
            ],
          ),
        ),
        SectionCard(
          title: 'Abrir chats con',
          icon: Icons.chat_outlined,
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              SegmentedButton<WhatsappApp>(
                showSelectedIcon: false,
                segments: [
                  for (final app in WhatsappApp.values)
                    ButtonSegment(value: app, label: Text(app.label)),
                ],
                selected: {_whatsapp ?? WhatsappApp.normal},
                onSelectionChanged: (v) async {
                  setState(() => _whatsapp = v.first);
                  await v.first.save();
                },
              ),
              const SizedBox(height: 8),
              Text(
                'Si el elegido no está instalado, se abre el otro.',
                style: TextStyle(color: Theme.of(context).colorScheme.outline),
              ),
            ],
          ),
        ),
        if (_reminders case final r?)
          SectionCard(
            title: 'Recordatorios en el celular',
            icon: Icons.notifications_outlined,
            child: Column(
              children: [
                SwitchListTile(
                  contentPadding: EdgeInsets.zero,
                  title: const Text('Recordatorio diario'),
                  subtitle: Text('Cuántos tienes en el bloque y en seguimientos · '
                      '${r.time.format(context)}'),
                  value: r.daily,
                  onChanged: (v) async {
                    await SheetsReminders.save(daily: v);
                    setState(() => _reminders = (daily: v, time: r.time, appointments: r.appointments));
                    _resync();
                  },
                ),
                if (r.daily)
                  Align(
                    alignment: Alignment.centerLeft,
                    child: OutlinedButton.icon(
                      icon: const Icon(Icons.schedule),
                      label: Text('Hora: ${r.time.format(context)}'),
                      onPressed: () async {
                        final t = await showTimePicker(context: context, initialTime: r.time);
                        if (t == null) return;
                        await SheetsReminders.save(time: t);
                        setState(() => _reminders = (daily: r.daily, time: t, appointments: r.appointments));
                        _resync();
                      },
                    ),
                  ),
                SwitchListTile(
                  contentPadding: EdgeInsets.zero,
                  title: const Text('Avisarme 1 hora antes de cada cita'),
                  value: r.appointments,
                  onChanged: (v) async {
                    await SheetsReminders.save(appointments: v);
                    setState(() => _reminders = (daily: r.daily, time: r.time, appointments: v));
                    _resync();
                  },
                ),
              ],
            ),
          ),
        Card(
          child: Column(
            children: [
              ListTile(
                leading: const Icon(Icons.contacts_outlined, color: gold),
                title: const Text('Importar contactos del celular'),
                subtitle: const Text('Toda tu agenda a la hoja, sin repetir los que ya están'),
                trailing: const Icon(Icons.chevron_right),
                onTap: () => Navigator.of(context).push(MaterialPageRoute(
                    builder: (_) => ImportPhoneContactsScreen(api: widget.api))),
              ),
              ListTile(
                leading: const Icon(Icons.cleaning_services_outlined, color: gold),
                title: const Text('Limpieza de la hoja'),
                subtitle: const Text('Teléfonos repetidos, números sin +57, incompletos y sin nombre'),
                trailing: const Icon(Icons.chevron_right),
                onTap: () => Navigator.of(context).push(
                    MaterialPageRoute(builder: (_) => CleanupScreen(api: widget.api))),
              ),
              ListTile(
                leading: const Icon(Icons.groups_outlined, color: gold),
                title: const Text('Eventos y presentaciones'),
                subtitle: const Text('Invitados, confirmados y asistentes'),
                trailing: const Icon(Icons.chevron_right),
                onTap: () => Navigator.of(context).push(
                    MaterialPageRoute(builder: (_) => EventsScreen(api: widget.api))),
              ),
              ListTile(
                leading: const Icon(Icons.cloud_upload_outlined, color: gold),
                title: const Text('Guardado sin internet'),
                subtitle: ValueListenableBuilder<int>(
                  valueListenable: SheetsApi.pendingCount,
                  builder: (context, n, _) =>
                      Text(n == 0 ? 'Todo está enviado a la hoja' : '$n por enviar'),
                ),
                trailing: const Icon(Icons.chevron_right),
                onTap: () => Navigator.of(context).push(
                    MaterialPageRoute(builder: (_) => _PendingScreen(api: widget.api))),
              ),
            ],
          ),
        ),
        const SizedBox(height: 16),
        Card(
          child: ListTile(
            leading: const Icon(Icons.link_off),
            title: const Text('Desconectar la hoja'),
            subtitle: const Text('Para conectar otra hoja o cambiar el token'),
            onTap: () async {
              final ok = await confirm(context,
                  title: '¿Desconectar la hoja?',
                  message: 'Tus datos siguen en la hoja; solo se borra la conexión '
                      'de este teléfono.',
                  action: 'Desconectar');
              if (ok) widget.onDisconnect();
            },
          ),
        ),
      ],
    );
  }
}


/// Lo que se guardó sin internet y falta enviar (o que la hoja rechazó).
class _PendingScreen extends StatefulWidget {
  const _PendingScreen({required this.api});

  final SheetsApi api;

  @override
  State<_PendingScreen> createState() => _PendingScreenState();
}

class _PendingScreenState extends State<_PendingScreen> {
  List<PendingAction>? _items;
  bool _sending = false;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    final items = await OfflineQueue.load();
    SheetsApi.pendingCount.value = items.length;
    if (mounted) setState(() => _items = items);
  }

  Future<void> _send() async {
    setState(() => _sending = true);
    final n = await widget.api.sendPending();
    if (!mounted) return;
    setState(() => _sending = false);
    showSnack(context, n == 0 ? 'No se envió nada (¿sin conexión?)' : '$n enviados ✅');
    _load();
  }

  @override
  Widget build(BuildContext context) {
    final items = _items;
    return Scaffold(
      appBar: AppBar(title: const Text('Guardado sin internet')),
      body: items == null
          ? const Center(child: CircularProgressIndicator())
          : ListView(
              padding: const EdgeInsets.all(16),
              children: [
                const Text('Cuando no hay internet, las llamadas, los WhatsApp, los '
                    '"no interesado" y los contactos nuevos se guardan aquí y se envían '
                    'solos a la hoja apenas vuelve la conexión (con la fecha y la hora '
                    'en que los hiciste).'),
                const SizedBox(height: 12),
                FilledButton.icon(
                  onPressed: _sending || items.isEmpty ? null : _send,
                  icon: const Icon(Icons.cloud_upload_outlined),
                  label: const Text('Enviar ahora'),
                ),
                const SizedBox(height: 12),
                if (items.isEmpty)
                  const Text('Todo está enviado a la hoja ✅', textAlign: TextAlign.center),
                for (final a in items)
                  Card(
                    child: ListTile(
                      leading: Icon(a.failed ? Icons.error_outline : Icons.schedule,
                          color: a.failed ? Theme.of(context).colorScheme.error : null),
                      title: Text(a.label),
                      subtitle: Text([
                        appointmentLabel(a.createdAt),
                        if (a.failed) 'La hoja lo rechazó: ${a.error}',
                      ].join('\n')),
                      trailing: PopupMenuButton<String>(
                        onSelected: (v) async {
                          if (v == 'reintentar') {
                            await OfflineQueue.retry(a.id);
                          } else {
                            await OfflineQueue.remove(a.id);
                          }
                          _load();
                        },
                        itemBuilder: (_) => [
                          if (a.failed)
                            const PopupMenuItem(value: 'reintentar', child: Text('Reintentar')),
                          const PopupMenuItem(value: 'borrar', child: Text('Borrar')),
                        ],
                      ),
                    ),
                  ),
              ],
            ),
    );
  }
}
