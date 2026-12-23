import 'dart:async';

import 'package:flutter/foundation.dart' show kIsWeb;
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:intl/intl.dart';

import '../widgets/common.dart';
import 'sheet_contact_screen.dart';
import 'sheets_api.dart';
import 'sheets_models.dart';
import 'sheets_widgets.dart';
import 'today_screen.dart' show sheetsErrorView;

/// Buscar en los contactos de la hoja y agregar nuevos.
class SheetsContactsScreen extends StatefulWidget {
  const SheetsContactsScreen({super.key, required this.api});

  final SheetsApi api;

  @override
  State<SheetsContactsScreen> createState() => _SheetsContactsScreenState();
}

class _SheetsContactsScreenState extends State<SheetsContactsScreen> {
  final _search = TextEditingController();
  Timer? _debounce;
  List<SheetContact>? _results;
  String? _error;
  int _request = 0;
  bool _loading = false;
  bool _loadingMore = false;
  int? _total;
  bool _mayHaveMore = false;
  static const _pageSize = 50;
  List<({String tag, int count})> _tags = const [];

  @override
  void initState() {
    super.initState();
    widget.api.tags().then((t) {
      if (mounted) setState(() => _tags = t);
    }).catchError((_) {});
    widget.api.lastContacts().then((last) {
      if (mounted && last != null && _results == null) setState(() => _results = last);
    });
    _load();
  }

  @override
  void dispose() {
    _debounce?.cancel();
    _search.dispose();
    super.dispose();
  }

  Future<void> _load() async {
    final id = ++_request;
    setState(() => _loading = true);
    try {
      final page = await widget.api.searchPage(_search.text, limit: _pageSize);
      if (!mounted || id != _request) return;
      setState(() {
        _results = page.contacts;
        _total = page.total;
        _mayHaveMore = page.contacts.length == _pageSize;
        _error = null;
        _loading = false;
      });
    } catch (e) {
      if (mounted && id == _request) {
        setState(() {
          _error = '$e';
          _loading = false;
        });
      }
    }
  }

  Future<void> _loadMore() async {
    final current = _results;
    if (current == null || _loadingMore) return;
    final id = _request;
    setState(() => _loadingMore = true);
    try {
      final page = await widget.api
          .searchPage(_search.text, limit: _pageSize, offset: current.length);
      if (!mounted || id != _request) return;
      setState(() {
        _results = [...current, ...page.contacts];
        _total = page.total ?? _total;
        _mayHaveMore = page.contacts.length == _pageSize;
        _loadingMore = false;
      });
    } catch (e) {
      if (!mounted) return;
      setState(() => _loadingMore = false);
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text('$e')));
    }
  }

  String _countLabel(int shown) {
    final total = _total;
    final searching = _search.text.trim().isNotEmpty;
    if (total == null) {
      return searching ? '$shown resultados' : 'Primeros $shown por prioridad';
    }
    final of = NumberFormat.decimalPattern('es').format(total);
    return searching
        ? '$shown de $of resultados'
        : 'Mostrando $shown de $of contactos, por prioridad';
  }

  void _onChanged(String _) {
    _debounce?.cancel();
    _debounce = Timer(const Duration(milliseconds: 600), _load);
  }

  Future<void> _open(SheetContact c) async {
    await Navigator.of(context).push(MaterialPageRoute(
        builder: (_) => SheetContactScreen(api: widget.api, contact: c)));
    _load();
  }

  Future<void> _add() async {
    final created = await Navigator.of(context).push<SheetContact>(MaterialPageRoute(
        builder: (_) => AddSheetContactScreen(api: widget.api)));
    if (created != null) {
      _search.text = created.name;
      _load();
    }
  }

  @override
  Widget build(BuildContext context) {
    final results = _results;
    return Scaffold(
      floatingActionButton: FloatingActionButton.extended(
        onPressed: _add,
        backgroundColor: gold,
        foregroundColor: Colors.black87,
        icon: const Icon(Icons.person_add_alt),
        label: const Text('Nuevo'),
      ),
      body: Column(
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 8, 16, 8),
            child: TextField(
              controller: _search,
              onChanged: _onChanged,
              textInputAction: TextInputAction.search,
              onSubmitted: (_) => _load(),
              decoration: const InputDecoration(
                prefixIcon: Icon(Icons.search),
                hintText: 'Buscar por nombre, teléfono, ciudad, segmento o #etiqueta',
              ),
            ),
          ),
          if (_tags.isNotEmpty)
            SizedBox(
              height: 44,
              child: ListView(
                scrollDirection: Axis.horizontal,
                padding: const EdgeInsets.symmetric(horizontal: 16),
                children: [
                  for (final t in _tags)
                    Padding(
                      padding: const EdgeInsets.only(right: 6, bottom: 6),
                      child: FilterChip(
                        label: Text('#${t.tag} (${t.count})'),
                        selected: _search.text.trim().toLowerCase() == '#${t.tag.toLowerCase()}',
                        onSelected: (sel) {
                          setState(() => _search.text = sel ? '#${t.tag}' : '');
                          _load();
                        },
                      ),
                    ),
                ],
              ),
            ),
          if (_loading && results != null) const LinearProgressIndicator(minHeight: 2),
          Expanded(
            child: results == null
                ? (_error == null
                    ? const Center(child: CircularProgressIndicator())
                    : sheetsErrorView(_error!, _load))
                : RefreshIndicator(
                    onRefresh: _load,
                    child: results.isEmpty
                        ? ListView(children: const [
                            EmptyState(
                                icon: Icons.search_off,
                                message: 'No se encontraron contactos.'),
                          ])
                        : ListView(
                            padding: const EdgeInsets.fromLTRB(16, 0, 16, 96),
                            children: [
                              Text(
                                _countLabel(results.length),
                                style: TextStyle(
                                    color: Theme.of(context).colorScheme.outline),
                              ),
                              const SizedBox(height: 8),
                              for (final c in results)
                                SheetContactCard(
                                  contact: c,
                                  showFollowUp: true,
                                  onTap: () => _open(c),
                                  onCall: () async {
                                    if (await contactAndLog(context, widget.api, c,
                                            whatsapp: false) !=
                                        null) {
                                      _load();
                                    }
                                  },
                                  onWhatsapp: () async {
                                    if (await contactAndLog(context, widget.api, c,
                                            whatsapp: true) !=
                                        null) {
                                      _load();
                                    }
                                  },
                                ),
                              if (_mayHaveMore)
                                Padding(
                                  padding: const EdgeInsets.only(top: 8),
                                  child: Center(
                                    child: _loadingMore
                                        ? const Padding(
                                            padding: EdgeInsets.all(12),
                                            child: CircularProgressIndicator(),
                                          )
                                        : OutlinedButton.icon(
                                            onPressed: _loadMore,
                                            icon: const Icon(Icons.expand_more),
                                            label: const Text('Ver 50 más'),
                                          ),
                                  ),
                                ),
                            ],
                          ),
                  ),
          ),
        ],
      ),
    );
  }
}

/// Agregar un contacto: se escribe al final de "Contactos calificados".
class AddSheetContactScreen extends StatefulWidget {
  const AddSheetContactScreen({super.key, required this.api});

  final SheetsApi api;

  @override
  State<AddSheetContactScreen> createState() => _AddSheetContactScreenState();
}

class _AddSheetContactScreenState extends State<AddSheetContactScreen> {
  final _formKey = GlobalKey<FormState>();
  final _name = TextEditingController();
  final _phone = TextEditingController();
  final _city = TextEditingController();
  final _notes = TextEditingController();
  List<String> _segments = const [];
  String? _segment;
  bool _toTodayBlock = true;
  bool _saving = false;
  String _grade = '';
  String _action = '';

  static const _channel = MethodChannel('mi_red/apps');

  /// Elige a alguien de los contactos del teléfono y llena nombre y número.
  Future<void> _pickFromPhone() async {
    try {
      final r = await _channel.invokeMapMethod<String, dynamic>('pickContact');
      if (r == null || !mounted) return;
      setState(() {
        _name.text = '${r['name'] ?? ''}';
        _phone.text = '${r['phone'] ?? ''}';
      });
    } catch (_) {
      if (mounted) showSnack(context, 'No se pudo abrir tus contactos');
    }
  }

  @override
  void initState() {
    super.initState();
    widget.api.ping().then((info) {
      if (mounted) setState(() => _segments = info.segments);
    }).catchError((_) {});
  }

  @override
  void dispose() {
    for (final c in [_name, _phone, _city, _notes]) {
      c.dispose();
    }
    super.dispose();
  }

  Future<void> _save({bool force = false}) async {
    if (!_formKey.currentState!.validate()) return;
    setState(() => _saving = true);
    try {
      final created = await widget.api.add(
        name: _name.text.trim(),
        phone: _phone.text.trim(),
        city: _city.text.trim(),
        segment: _segment ?? '',
        notes: _notes.text.trim(),
        grade: _grade,
        action: _action,
        addToTodayBlock: _toTodayBlock,
        force: force,
      );
      if (!mounted) return;
      showSnack(context, '${created.name} quedó en la hoja ✅');
      Navigator.of(context).pop(created);
    } on QueuedOffline catch (e) {
      if (!mounted) return;
      showSnack(context, e.message);
      Navigator.of(context).pop();
    } on SheetsException catch (e) {
      if (!mounted) return;
      setState(() => _saving = false);
      if (e.message.startsWith('Ya existe')) {
        final ok = await confirm(context,
            title: 'Posible duplicado',
            message: '${e.message}\n\n¿Agregarlo de todas formas?',
            action: 'Agregar');
        if (ok) _save(force: true);
      } else {
        showSnack(context, e.message);
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Nuevo contacto')),
      body: Form(
        key: _formKey,
        child: ListView(
          padding: const EdgeInsets.all(16),
          children: [
            if (!kIsWeb)
              Padding(
                padding: const EdgeInsets.only(bottom: 12),
                child: OutlinedButton.icon(
                  onPressed: _pickFromPhone,
                  icon: const Icon(Icons.contacts_outlined),
                  label: const Text('Elegir de mis contactos del teléfono'),
                ),
              ),
            TextFormField(
              controller: _name,
              textCapitalization: TextCapitalization.words,
              decoration: const InputDecoration(labelText: 'Nombre *'),
              validator: (v) => (v ?? '').trim().isEmpty ? 'Escribe el nombre' : null,
            ),
            const SizedBox(height: 12),
            TextFormField(
              controller: _phone,
              keyboardType: TextInputType.phone,
              decoration: const InputDecoration(
                labelText: 'Teléfono',
                hintText: 'Ej: 3203287498',
              ),
            ),
            const SizedBox(height: 12),
            TextFormField(
              controller: _city,
              textCapitalization: TextCapitalization.words,
              decoration: const InputDecoration(labelText: 'Ciudad'),
            ),
            const SizedBox(height: 12),
            DropdownButtonFormField<String>(
              initialValue: _segment,
              isExpanded: true,
              decoration: const InputDecoration(labelText: 'Segmento'),
              hint: const Text('Nuevo (por clasificar)'),
              items: [
                for (final s in _segments) DropdownMenuItem(value: s, child: Text(s)),
              ],
              onChanged: (v) => setState(() => _segment = v),
            ),
            const SizedBox(height: 12),
            TextFormField(
              controller: _notes,
              minLines: 2,
              maxLines: 5,
              textCapitalization: TextCapitalization.sentences,
              decoration: const InputDecoration(labelText: 'Notas'),
            ),
            const SizedBox(height: 16),
            Text('Calificación (opcional)', style: Theme.of(context).textTheme.labelLarge),
            const SizedBox(height: 6),
            Wrap(spacing: 8, children: [
              for (final g in const ['A', 'B', 'C', 'D'])
                ChoiceChip(
                  label: Text(g),
                  selected: _grade == g,
                  onSelected: (sel) => setState(() => _grade = sel ? g : ''),
                ),
            ]),
            const SizedBox(height: 12),
            Text('Acción (opcional)', style: Theme.of(context).textTheme.labelLarge),
            const SizedBox(height: 6),
            Wrap(spacing: 8, children: [
              for (final a in const ['Llamada', 'WhatsApp'])
                ChoiceChip(
                  label: Text(a),
                  selected: _action == a,
                  onSelected: (sel) => setState(() => _action = sel ? a : ''),
                ),
            ]),
            SwitchListTile(
              contentPadding: EdgeInsets.zero,
              title: const Text('Agregar al bloque de hoy'),
              value: _toTodayBlock,
              onChanged: (v) => setState(() => _toTodayBlock = v),
            ),
            const SizedBox(height: 12),
            FilledButton(
              onPressed: _saving ? null : () => _save(),
              child: const Text('Guardar en la hoja'),
            ),
          ],
        ),
      ),
    );
  }
}
