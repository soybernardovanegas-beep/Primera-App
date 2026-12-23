import 'dart:async';

import 'package:flutter/material.dart';

import '../widgets/common.dart';
import 'sheet_contact_screen.dart';
import 'sheets_api.dart';
import 'sheets_models.dart';
import 'sheets_widgets.dart';

/// Rellena {nombre}, {evento}, {fecha} y {lugar} de un mensaje de evento.
String fillEventMessage(String template, SheetEvent e, String name) {
  final first = name.trim().split(RegExp(r'\s+')).first;
  final at = e.at;
  return template
      .replaceAll('{nombre}', first)
      .replaceAll('{evento}', e.name)
      .replaceAll('{fecha}', at == null ? 'la fecha acordada' : appointmentLabel(at))
      .replaceAll('{lugar}', e.place.isEmpty ? '' : 'Es en: ${e.place}.')
      .replaceAll(RegExp(r' {2,}'), ' ')
      .trim();
}

/// Eventos y presentaciones: los próximos primero.
class EventsScreen extends StatefulWidget {
  const EventsScreen({super.key, required this.api});

  final SheetsApi api;

  @override
  State<EventsScreen> createState() => _EventsScreenState();
}

class _EventsScreenState extends State<EventsScreen> {
  List<SheetEvent>? _events;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final r = await widget.api.events();
      if (mounted) {
        setState(() {
          _events = r.events;
          _error = null;
        });
      }
    } catch (e) {
      if (mounted) setState(() => _error = '$e');
    }
  }

  Future<void> _create() async {
    final created = await Navigator.of(context).push<SheetEvent>(
        MaterialPageRoute(builder: (_) => _NewEventScreen(api: widget.api)));
    if (created != null && mounted) {
      await _open(created);
    }
  }

  Future<void> _open(SheetEvent e) async {
    await Navigator.of(context).push(MaterialPageRoute(
        builder: (_) => EventDetailScreen(api: widget.api, eventId: e.id, title: e.name)));
    _load();
  }

  @override
  Widget build(BuildContext context) {
    final events = _events;
    return Scaffold(
      appBar: AppBar(title: const Text('Eventos')),
      floatingActionButton: FloatingActionButton.extended(
        onPressed: _create,
        backgroundColor: gold,
        foregroundColor: Colors.black87,
        icon: const Icon(Icons.add),
        label: const Text('Nuevo evento'),
      ),
      body: events == null
          ? (_error == null
              ? const Center(child: CircularProgressIndicator())
              : Center(
                  child: Padding(
                    padding: const EdgeInsets.all(24),
                    child: Column(mainAxisSize: MainAxisSize.min, children: [
                      Text(_error!, textAlign: TextAlign.center),
                      const SizedBox(height: 12),
                      OutlinedButton(onPressed: _load, child: const Text('Reintentar')),
                    ]),
                  ),
                ))
          : RefreshIndicator(
              onRefresh: _load,
              child: ListView(
                padding: const EdgeInsets.fromLTRB(16, 8, 16, 96),
                children: [
                  if (events.isEmpty)
                    const Padding(
                      padding: EdgeInsets.all(24),
                      child: Text(
                        'Crea tu primera presentación (Zoom o presencial), invita a tus '
                        'contactos y marca quién confirmó y quién asistió. A los que '
                        'asistan les queda el seguimiento listo para el día siguiente.',
                        textAlign: TextAlign.center,
                      ),
                    ),
                  for (final e in events)
                    Card(
                      child: ListTile(
                        leading: Icon(e.isPast ? Icons.event_available : Icons.event,
                            color: e.isPast ? null : gold),
                        title: Text(e.name),
                        subtitle: Text([
                          if (e.at != null) appointmentLabel(e.at!),
                          '${e.counts['total']} invitados · ${e.counts['Confirmó']} confirmaron'
                              '${e.isPast ? ' · ${e.counts['Asistió']} asistieron' : ''}',
                        ].join('\n')),
                        isThreeLine: true,
                        trailing: const Icon(Icons.chevron_right),
                        onTap: () => _open(e),
                      ),
                    ),
                ],
              ),
            ),
    );
  }
}

class _NewEventScreen extends StatefulWidget {
  const _NewEventScreen({required this.api});

  final SheetsApi api;

  @override
  State<_NewEventScreen> createState() => _NewEventScreenState();
}

class _NewEventScreenState extends State<_NewEventScreen> {
  final _name = TextEditingController();
  final _place = TextEditingController();
  final _notes = TextEditingController();
  DateTime? _at;
  bool _saving = false;

  @override
  void dispose() {
    for (final c in [_name, _place, _notes]) {
      c.dispose();
    }
    super.dispose();
  }

  Future<void> _pickDate() async {
    final now = DateTime.now();
    final date = await showDatePicker(
      context: context,
      initialDate: _at ?? now.add(const Duration(days: 1)),
      firstDate: DateTime(now.year, now.month, now.day),
      lastDate: DateTime(now.year + 1, now.month, now.day),
      helpText: 'Día del evento',
    );
    if (date == null || !mounted) return;
    final time = await showTimePicker(
      context: context,
      initialTime: _at != null ? TimeOfDay.fromDateTime(_at!) : const TimeOfDay(hour: 19, minute: 0),
      helpText: 'Hora del evento',
    );
    if (time == null) return;
    setState(() => _at = DateTime(date.year, date.month, date.day, time.hour, time.minute));
  }

  Future<void> _save() async {
    final at = _at;
    if (_name.text.trim().isEmpty || at == null) {
      showSnack(context, 'Escribe el nombre y elige el día y la hora');
      return;
    }
    setState(() => _saving = true);
    try {
      final r = await widget.api.createEvent(
        name: _name.text.trim(),
        at: at,
        place: _place.text.trim(),
        notes: _notes.text.trim(),
      );
      if (!mounted) return;
      showSnack(
          context,
          r.inCalendar
              ? 'Evento creado y guardado en tu Google Calendar ✅'
              : 'Evento creado ✅ (para Google Calendar acepta el permiso en la hoja: '
                  'Mi Red App → 1. Configurar la hoja)');
      Navigator.of(context).pop(r.event);
    } catch (e) {
      if (!mounted) return;
      setState(() => _saving = false);
      showSnack(context, '$e');
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Nuevo evento')),
      body: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          TextField(
            controller: _name,
            textCapitalization: TextCapitalization.sentences,
            decoration: const InputDecoration(
              labelText: 'Nombre *',
              hintText: 'Ej: Presentación de negocio por Zoom',
            ),
          ),
          const SizedBox(height: 12),
          OutlinedButton.icon(
            onPressed: _pickDate,
            icon: const Icon(Icons.event_outlined),
            label: Text(_at == null ? 'Elegir día y hora *' : appointmentLabel(_at!)),
          ),
          const SizedBox(height: 12),
          TextField(
            controller: _place,
            decoration: const InputDecoration(
              labelText: 'Lugar o enlace',
              hintText: 'Dirección o enlace de Zoom / Meet',
            ),
          ),
          const SizedBox(height: 12),
          TextField(
            controller: _notes,
            minLines: 2,
            maxLines: 4,
            textCapitalization: TextCapitalization.sentences,
            decoration: const InputDecoration(labelText: 'Notas'),
          ),
          const SizedBox(height: 20),
          FilledButton(
            onPressed: _saving ? null : _save,
            child: const Text('Crear evento'),
          ),
        ],
      ),
    );
  }
}

/// Un evento: invitados por estado, invitar y mandar mensajes.
class EventDetailScreen extends StatefulWidget {
  const EventDetailScreen({
    super.key,
    required this.api,
    required this.eventId,
    required this.title,
  });

  final SheetsApi api;
  final String eventId;
  final String title;

  @override
  State<EventDetailScreen> createState() => _EventDetailScreenState();
}

class _EventDetailScreenState extends State<EventDetailScreen> {
  SheetEvent? _event;
  List<EventGuest> _guests = const [];
  Map<String, String> _templates = const {};
  String? _error;
  String _filter = 'Todos';
  final Set<String> _busy = {};

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final r = await widget.api.event(widget.eventId);
      if (mounted) {
        setState(() {
          _event = r.event;
          _guests = r.guests;
          _templates = r.templates;
          _error = null;
        });
      }
    } catch (e) {
      if (mounted) setState(() => _error = '$e');
    }
  }

  Future<void> _invite() async {
    final picked = await Navigator.of(context).push<List<SheetContact>>(MaterialPageRoute(
        builder: (_) => _PickContactsScreen(
            api: widget.api, already: {for (final g in _guests) g.sno})));
    if (picked == null || picked.isEmpty || !mounted) return;
    showSnack(context, 'Invitando…');
    try {
      final n = await widget.api.invite(widget.eventId, picked);
      if (!mounted) return;
      showSnack(context, '$n invitado${n == 1 ? '' : 's'} ✅ Ahora mándales la invitación por WhatsApp.');
      _load();
    } catch (e) {
      if (mounted) showSnack(context, '$e');
    }
  }

  Future<void> _setStatus(EventGuest g, String status) async {
    setState(() => _busy.add(g.sno));
    try {
      await widget.api.setGuestStatus(widget.eventId, g, status);
      if (!mounted) return;
      if (status == 'Asistió') {
        showSnack(context, '${g.name}: asistió ✅ Queda en Hoy para el seguimiento.');
      }
      await _load();
    } catch (e) {
      if (mounted) showSnack(context, '$e');
    } finally {
      if (mounted) setState(() => _busy.remove(g.sno));
    }
  }

  /// Mensaje según el estado: invitación, recordatorio o gracias.
  Future<void> _message(EventGuest g) async {
    final e = _event;
    if (e == null) return;
    final options = <(String, String)>[
      for (final k in ['Invitación', 'Recordatorio', 'Gracias por venir'])
        if (_templates[k] != null) (k, fillEventMessage(_templates[k]!, e, g.name)),
    ];
    final text = await showModalBottomSheet<String>(
      context: context,
      builder: (context) => SafeArea(
        child: ListView(
          shrinkWrap: true,
          padding: const EdgeInsets.symmetric(vertical: 12),
          children: [
            for (final (label, text) in options)
              ListTile(
                leading: const Icon(Icons.chat_outlined, color: gold),
                title: Text(label),
                subtitle: Text(text, maxLines: 3, overflow: TextOverflow.ellipsis),
                onTap: () => Navigator.of(context).pop(text),
              ),
            const Padding(
              padding: EdgeInsets.fromLTRB(16, 4, 16, 8),
              child: Text('Los textos se cambian en la pestaña Mensajes de la hoja '
                  '(filas que empiezan por "Evento:").',
                  style: TextStyle(fontSize: 12)),
            ),
          ],
        ),
      ),
    );
    if (text == null || !mounted) return;
    await whatsappPhone(context, g.phone, text: text);
  }

  @override
  Widget build(BuildContext context) {
    final e = _event;
    final theme = Theme.of(context);
    final shown = _filter == 'Todos' ? _guests : _guests.where((g) => g.status == _filter).toList();
    return Scaffold(
      appBar: AppBar(title: Text(e?.name ?? widget.title)),
      floatingActionButton: e == null
          ? null
          : FloatingActionButton.extended(
              onPressed: _invite,
              backgroundColor: gold,
              foregroundColor: Colors.black87,
              icon: const Icon(Icons.person_add_alt),
              label: const Text('Invitar'),
            ),
      body: e == null
          ? Center(
              child: _error == null
                  ? const CircularProgressIndicator()
                  : Padding(
                      padding: const EdgeInsets.all(24),
                      child: Text(_error!, textAlign: TextAlign.center),
                    ))
          : RefreshIndicator(
              onRefresh: _load,
              child: ListView(
                padding: const EdgeInsets.fromLTRB(16, 8, 16, 96),
                children: [
                  if (e.at != null)
                    Text(appointmentLabel(e.at!),
                        style: theme.textTheme.titleMedium?.copyWith(color: gold)),
                  if (e.place.isNotEmpty) ...[
                    const SizedBox(height: 4),
                    SelectableText(e.place),
                  ],
                  if (e.notes.isNotEmpty) ...[
                    const SizedBox(height: 4),
                    Text(e.notes, style: theme.textTheme.bodySmall),
                  ],
                  const SizedBox(height: 12),
                  Wrap(
                    spacing: 8,
                    runSpacing: 8,
                    children: [
                      for (final f in ['Todos', ...guestStatuses])
                        ChoiceChip(
                          label: Text('$f (${f == 'Todos' ? e.counts['total'] : e.counts[f]})'),
                          selected: _filter == f,
                          onSelected: (_) => setState(() => _filter = f),
                        ),
                    ],
                  ),
                  const SizedBox(height: 8),
                  if (_guests.isEmpty)
                    const Padding(
                      padding: EdgeInsets.all(24),
                      child: Text('Todavía no hay invitados. Toca "Invitar" para elegir contactos.',
                          textAlign: TextAlign.center),
                    ),
                  for (final g in shown)
                    Card(
                      child: Padding(
                        padding: const EdgeInsets.fromLTRB(12, 8, 4, 8),
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Row(
                              children: [
                                Expanded(
                                  child: InkWell(
                                    onTap: g.contact == null
                                        ? null
                                        : () => Navigator.of(context).push(MaterialPageRoute(
                                            builder: (_) => SheetContactScreen(
                                                api: widget.api, contact: g.contact!))),
                                    child: Column(
                                      crossAxisAlignment: CrossAxisAlignment.start,
                                      children: [
                                        Text(g.name, style: theme.textTheme.titleSmall),
                                        Text(g.phone, style: theme.textTheme.bodySmall),
                                      ],
                                    ),
                                  ),
                                ),
                                IconButton(
                                  tooltip: 'WhatsApp',
                                  onPressed: g.phone.isEmpty ? null : () => _message(g),
                                  icon: const Icon(Icons.chat_outlined, color: Color(0xFF2EBD85)),
                                ),
                                IconButton(
                                  tooltip: 'Llamar',
                                  onPressed: g.phone.isEmpty ? null : () => callPhone(context, g.phone),
                                  icon: const Icon(Icons.call_outlined),
                                ),
                              ],
                            ),
                            const SizedBox(height: 4),
                            _busy.contains(g.sno)
                                ? const LinearProgressIndicator(minHeight: 2)
                                : Wrap(
                                    spacing: 6,
                                    children: [
                                      for (final s in guestStatuses)
                                        ChoiceChip(
                                          visualDensity: VisualDensity.compact,
                                          label: Text(s),
                                          selected: g.status == s,
                                          selectedColor: s == 'Asistió'
                                              ? statusColor('Interesado').withValues(alpha: 0.35)
                                              : null,
                                          onSelected: (_) {
                                            if (g.status != s) unawaited(_setStatus(g, s));
                                          },
                                        ),
                                    ],
                                  ),
                          ],
                        ),
                      ),
                    ),
                ],
              ),
            ),
    );
  }
}

/// Busca y elige varios contactos para invitar.
class _PickContactsScreen extends StatefulWidget {
  const _PickContactsScreen({required this.api, required this.already});

  final SheetsApi api;
  final Set<String> already;

  @override
  State<_PickContactsScreen> createState() => _PickContactsScreenState();
}

class _PickContactsScreenState extends State<_PickContactsScreen> {
  final _search = TextEditingController();
  final Map<String, SheetContact> _picked = {};
  List<SheetContact>? _results;
  Timer? _debounce;
  bool _loading = false;

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void dispose() {
    _debounce?.cancel();
    _search.dispose();
    super.dispose();
  }

  Future<void> _load() async {
    setState(() => _loading = true);
    try {
      final r = await widget.api.search(_search.text, limit: 60);
      if (mounted) setState(() => _results = r);
    } catch (e) {
      if (mounted) showSnack(context, '$e');
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final results = _results;
    return Scaffold(
      appBar: AppBar(title: const Text('Invitar contactos')),
      floatingActionButton: _picked.isEmpty
          ? null
          : FloatingActionButton.extended(
              onPressed: () => Navigator.of(context).pop(_picked.values.toList()),
              backgroundColor: gold,
              foregroundColor: Colors.black87,
              icon: const Icon(Icons.check),
              label: Text('Invitar ${_picked.length}'),
            ),
      body: Column(
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 8, 16, 8),
            child: TextField(
              controller: _search,
              onChanged: (_) {
                _debounce?.cancel();
                _debounce = Timer(const Duration(milliseconds: 450), _load);
              },
              decoration: const InputDecoration(
                prefixIcon: Icon(Icons.search),
                hintText: 'Buscar por nombre, teléfono, ciudad o segmento',
              ),
            ),
          ),
          if (_loading) const LinearProgressIndicator(minHeight: 2),
          Expanded(
            child: results == null
                ? const SizedBox.shrink()
                : ListView(
                    padding: const EdgeInsets.only(bottom: 96),
                    children: [
                      for (final c in results)
                        CheckboxListTile(
                          value: widget.already.contains(c.sno) || _picked.containsKey(c.sno),
                          onChanged: widget.already.contains(c.sno)
                              ? null
                              : (v) => setState(() =>
                                  v == true ? _picked[c.sno] = c : _picked.remove(c.sno)),
                          title: Text(c.name),
                          subtitle: Text([
                            c.phone,
                            if (c.status.isNotEmpty) c.status,
                            if (widget.already.contains(c.sno)) 'ya invitado',
                          ].join(' · ')),
                        ),
                    ],
                  ),
          ),
        ],
      ),
    );
  }
}
