import 'package:flutter/material.dart';
import 'package:shared_preferences/shared_preferences.dart';

import '../widgets/common.dart';
import 'sheet_contact_screen.dart';
import 'sheets_api.dart';
import 'sheets_models.dart';
import 'sheets_widgets.dart' show contactAndLog, fillMessage;

const _videoMessage = 'Hola {nombre}, te comparto el video de la presentación. Son pocos minutos y ahí '
    'se entiende todo: {enlace}';

Color temperatureColor(int t) =>
    t >= 60 ? const Color(0xFFEF5350) : t >= 30 ? const Color(0xFFFFA726) : const Color(0xFF42A5F5);

/// Pastilla del termómetro (🔥 72).
class TemperaturePill extends StatelessWidget {
  const TemperaturePill(this.value, {super.key});

  final int value;

  @override
  Widget build(BuildContext context) => Pill(
        label: '${temperatureEmoji(value)} ${temperatureLevel(value)} $value',
        color: temperatureColor(value),
        dense: false,
      );
}

// --- 1. Enviar el video con seguimiento ---

/// Pide el enlace del video, crea el enlace con seguimiento y abre WhatsApp.
Future<void> sendTrackedVideo(
  BuildContext context,
  SheetsApi api,
  SheetContact c, {
  Map<String, String> situations = const {},
}) async {
  const key = 'sheets_video_url';
  final prefs = await SharedPreferences.getInstance();
  var saved = prefs.getString(key) ?? '';
  if (saved.isEmpty) {
    try {
      saved = await api.savedVideoUrl();
    } catch (_) {}
  }
  if (!context.mounted) return;
  final url = TextEditingController(text: saved);
  var remember = true;
  final ok = await showDialog<bool>(
    context: context,
    builder: (context) => StatefulBuilder(
      builder: (context, setState) => AlertDialog(
        title: const Text('Enviar el video'),
        content: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.start, children: [
          const Text('Le llega un enlace propio. Cuando lo abra, queda anotado en tu hoja y te sale en Hoy '
              'para llamarlo en caliente.'),
          const SizedBox(height: 12),
          TextField(
            controller: url,
            keyboardType: TextInputType.url,
            decoration: const InputDecoration(labelText: 'Enlace del video (YouTube, Drive…)', hintText: 'https://…'),
          ),
          CheckboxListTile(
            contentPadding: EdgeInsets.zero,
            value: remember,
            onChanged: (v) => setState(() => remember = v ?? true),
            title: const Text('Usar siempre este video'),
          ),
        ]),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Cancelar')),
          FilledButton(onPressed: () => Navigator.pop(context, true), child: const Text('Crear y enviar')),
        ],
      ),
    ),
  );
  final video = url.text.trim();
  url.dispose();
  if (ok != true || !context.mounted) return;
  if (!video.startsWith('https://')) {
    showSnack(context, 'El enlace del video debe empezar por https://');
    return;
  }
  try {
    final link = await api.videoLink(c, video, save: remember);
    if (remember) await prefs.setString(key, video);
    if (!context.mounted) return;
    final template = situations['Video'] ?? _videoMessage;
    final text = fillMessage(template.contains('{enlace}') ? template : '$template {enlace}', c)
        .replaceAll('{enlace}', link);
    await whatsappPhone(context, c.phone, text: text);
  } catch (e) {
    if (context.mounted) showSnack(context, '$e');
  }
}

// --- 2. Termómetro de cierre ---

class ThermometerScreen extends StatefulWidget {
  const ThermometerScreen({super.key, required this.api});

  final SheetsApi api;

  @override
  State<ThermometerScreen> createState() => _ThermometerScreenState();
}

class _ThermometerScreenState extends State<ThermometerScreen> {
  ThermometerData? _data;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final d = await widget.api.thermometer();
      if (mounted) setState(() => _data = d);
    } catch (e) {
      if (mounted) setState(() => _error = '$e');
    }
  }

  @override
  Widget build(BuildContext context) {
    final d = _data;
    return Scaffold(
      appBar: AppBar(title: const Text('Termómetro de cierre')),
      body: d == null
          ? Center(child: _error == null ? const CircularProgressIndicator() : Text(_error!))
          : RefreshIndicator(
              onRefresh: _load,
              child: ListView(
                padding: const EdgeInsets.fromLTRB(16, 8, 16, 32),
                children: [
                  const Text('Qué tan cerca está cada persona de inscribirse: suma si agendó, se interesó, vio '
                      'la presentación o el video y si hablaron hace poco; resta los días sin contacto y '
                      'las llamadas sin respuesta.'),
                  const SizedBox(height: 12),
                  Row(children: [
                    for (final (label, n, t) in [('🔥 Calientes', d.hot, 80), ('🌤 Tibios', d.warm, 40), ('❄️ Fríos', d.cold, 0)])
                      Expanded(
                        child: Card(
                          color: temperatureColor(t).withValues(alpha: 0.15),
                          child: Padding(
                            padding: const EdgeInsets.symmetric(vertical: 12),
                            child: Column(children: [
                              Text('$n', style: Theme.of(context).textTheme.headlineSmall),
                              Text(label),
                            ]),
                          ),
                        ),
                      ),
                  ]),
                  const SizedBox(height: 8),
                  if (d.contacts.isEmpty)
                    const EmptyState(icon: Icons.thermostat, message: 'Aún no hay contactos con temperatura.'),
                  for (final c in d.contacts)
                    Card(
                      child: ListTile(
                        leading: CircleAvatar(
                          backgroundColor: temperatureColor(c.temperature ?? 0).withValues(alpha: 0.2),
                          child: Text('${c.temperature ?? 0}'),
                        ),
                        title: Text(c.name),
                        subtitle: Text([
                          if (c.status.isNotEmpty) c.status,
                          if (c.nextStep.isNotEmpty) c.nextStep,
                        ].join(' · ')),
                        trailing: IconButton(
                          tooltip: 'Llamar',
                          icon: const Icon(Icons.call_outlined, color: Color(0xFF2EBD85)),
                          onPressed: c.phone.isEmpty
                              ? null
                              : () async {
                                  await contactAndLog(context, widget.api, c, whatsapp: false);
                                  _load();
                                },
                        ),
                        onTap: () async {
                          await Navigator.of(context).push(MaterialPageRoute(
                              builder: (_) => SheetContactScreen(api: widget.api, contact: c)));
                          _load();
                        },
                      ),
                    ),
                ],
              ),
            ),
    );
  }
}

// --- 5. Pregúntale a tu hoja ---

class AskSheetScreen extends StatefulWidget {
  const AskSheetScreen({super.key, required this.api});

  final SheetsApi api;

  @override
  State<AskSheetScreen> createState() => _AskSheetScreenState();
}

class _AskSheetScreenState extends State<AskSheetScreen> {
  static const _examples = [
    '¿A quién de Pereira no he llamado nunca?',
    '¿Quiénes vieron la presentación y no han decidido?',
    '¿Cuántos interesados tuve el mes pasado?',
    'Interesados con calificación A que no contacto hace 2 semanas',
  ];
  final _q = TextEditingController();
  AskResult? _result;
  bool _busy = false;

  @override
  void dispose() {
    _q.dispose();
    super.dispose();
  }

  Future<void> _ask([String? text]) async {
    if (text != null) _q.text = text;
    final q = _q.text.trim();
    if (q.isEmpty) return;
    FocusScope.of(context).unfocus();
    setState(() => _busy = true);
    try {
      final r = await widget.api.ask(q);
      if (mounted) setState(() => _result = r);
    } catch (e) {
      if (mounted) showSnack(context, '$e');
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final r = _result;
    return Scaffold(
      appBar: AppBar(title: const Text('Pregúntale a tu hoja')),
      body: ListView(
        padding: const EdgeInsets.fromLTRB(16, 8, 16, 32),
        children: [
          TextField(
            controller: _q,
            minLines: 1,
            maxLines: 3,
            textInputAction: TextInputAction.search,
            onSubmitted: (_) => _ask(),
            decoration: InputDecoration(
              hintText: 'Escribe tu pregunta',
              suffixIcon: IconButton(
                icon: _busy
                    ? const SizedBox(width: 18, height: 18, child: CircularProgressIndicator(strokeWidth: 2))
                    : const Icon(Icons.send),
                onPressed: _busy ? null : _ask,
              ),
            ),
          ),
          const SizedBox(height: 8),
          Text('Gemini solo recibe tu pregunta, no tus contactos: la búsqueda se hace en tu hoja.',
              style: TextStyle(color: Theme.of(context).colorScheme.outline, fontSize: 12)),
          const SizedBox(height: 8),
          if (r == null)
            Wrap(spacing: 8, runSpacing: 8, children: [
              for (final e in _examples) ActionChip(label: Text(e), onPressed: _busy ? null : () => _ask(e)),
            ])
          else ...[
            Card(
              child: Padding(
                padding: const EdgeInsets.all(16),
                child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                  if (r.explanation.isNotEmpty)
                    Text(r.explanation, style: TextStyle(color: Theme.of(context).colorScheme.outline)),
                  const SizedBox(height: 4),
                  Text(
                    r.byRecords
                        ? '${r.records} ${r.records == 1 ? 'registro' : 'registros'} de ${r.total} ${r.total == 1 ? 'persona' : 'personas'}'
                        : r.total == 0
                            ? 'No encontré a nadie.'
                            : '${r.total} ${r.total == 1 ? 'persona' : 'personas'}',
                    style: Theme.of(context).textTheme.titleLarge,
                  ),
                  if (r.total > r.contacts.length)
                    Text('Te muestro las primeras ${r.contacts.length}.'),
                ]),
              ),
            ),
            for (final c in r.contacts)
              ListTile(
                contentPadding: EdgeInsets.zero,
                leading: const Icon(Icons.person_outline),
                title: Text(c.name),
                subtitle: Text([
                  if (c.status.isNotEmpty) c.status,
                  if (c.city.isNotEmpty) c.city,
                  if (c.lastContact != null) 'último contacto ${appointmentLabel(c.lastContact!, withTime: false)}',
                ].join(' · ')),
                onTap: () => Navigator.of(context)
                    .push(MaterialPageRoute(builder: (_) => SheetContactScreen(api: widget.api, contact: c))),
              ),
          ],
        ],
      ),
    );
  }
}
