import 'package:flutter/material.dart';

import '../widgets/common.dart';
import 'sheets_api.dart';
import 'sheets_models.dart';

/// Limpieza de la hoja: teléfonos repetidos, números sin +57, incompletos y
/// contactos sin nombre. Cada cambio queda en la pestaña "Limpieza" y lo que
/// se borra al unir, en "Borrados".
class CleanupScreen extends StatefulWidget {
  const CleanupScreen({super.key, required this.api});

  final SheetsApi api;

  @override
  State<CleanupScreen> createState() => _CleanupScreenState();
}

class _CleanupScreenState extends State<CleanupScreen> {
  CleanupData? _data;
  String? _error;
  bool _working = false;

  /// Para cada grupo de duplicados, el SNo que se queda.
  final Map<String, String> _keep = {};

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    setState(() => _error = null);
    try {
      final d = await widget.api.cleanup();
      if (mounted) setState(() => _data = d);
    } catch (e) {
      if (mounted) setState(() => _error = '$e');
    }
  }

  Future<void> _run(Future<String> Function() action) async {
    setState(() => _working = true);
    try {
      final msg = await action();
      if (mounted) showSnack(context, msg);
      await _load();
    } catch (e) {
      if (mounted) showSnack(context, '$e');
    } finally {
      if (mounted) setState(() => _working = false);
    }
  }

  Future<void> _fixAll(int n) async {
    final ok = await confirm(
      context,
      title: '¿Poner el +57 a $n números?',
      message: 'Ejemplo: 3203287498 → +57 320 328 7498. Cada cambio queda anotado '
          'en la pestaña "Limpieza" de la hoja con el número anterior.',
      action: 'Corregir',
    );
    if (!ok) return;
    await _run(() async => '${await widget.api.fixCountryCode()} números corregidos ✅');
  }

  Future<void> _merge(({String key, List<SheetContact> contacts}) group) async {
    final keepSno = _keep[group.key] ?? group.contacts.first.sno;
    final keep = group.contacts.firstWhere((c) => c.sno == keepSno);
    final remove = group.contacts.where((c) => c.sno != keepSno).toList();
    final ok = await confirm(
      context,
      title: '¿Dejar solo a ${keep.name}?',
      message: 'Se le pasan las notas y los conteos de llamadas de '
          '${remove.map((c) => c.name).join(', ')}, y esos se quitan de la hoja. '
          'La fila completa de cada uno queda copiada en la pestaña "Borrados".',
      action: 'Unir',
    );
    if (!ok) return;
    await _run(() async {
      await widget.api.mergeDuplicates(keep, remove);
      return 'Unidos ✅';
    });
  }

  Future<void> _ignore(String key) =>
      _run(() async {
        await widget.api.ignoreCleanup(key);
        return 'Listo: no vuelve a salir';
      });

  Future<void> _editPhone(SheetContact c) async {
    final controller = TextEditingController(text: c.phone);
    final phone = await showDialog<String>(
      context: context,
      builder: (context) => AlertDialog(
        title: Text('Teléfono de ${c.name}'),
        content: TextField(
          controller: controller,
          autofocus: true,
          keyboardType: TextInputType.phone,
          decoration: const InputDecoration(hintText: 'Ej: 3203287498'),
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context), child: const Text('Cancelar')),
          FilledButton(
              onPressed: () => Navigator.pop(context, controller.text.trim()),
              child: const Text('Guardar')),
        ],
      ),
    );
    controller.dispose();
    if (phone == null || phone.isEmpty) return;
    await _run(() async {
      final u = await widget.api.changePhone(c, phone);
      return 'Guardado: ${u.phone}';
    });
  }

  Future<void> _discard(SheetContact c) async {
    final ok = await confirm(
      context,
      title: '¿Descartar a ${c.name}?',
      message: 'Queda marcado como "No agregar" y copiado en la pestaña Descartados. '
          'Ya no sale en Calificar ni en los bloques.',
      action: 'Descartar',
    );
    if (!ok) return;
    await _run(() async {
      await widget.api.discard(c);
      return '${c.name} descartado';
    });
  }

  @override
  Widget build(BuildContext context) {
    final d = _data;
    final theme = Theme.of(context);
    Widget header(String title, int total, String help) => Padding(
          padding: const EdgeInsets.fromLTRB(4, 16, 4, 4),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text('$title ($total)', style: theme.textTheme.titleMedium?.copyWith(color: gold)),
              Text(help, style: theme.textTheme.bodySmall),
            ],
          ),
        );
    String subtitle(SheetContact c) => [
          c.phone,
          if (c.status.isNotEmpty) c.status,
          if (c.calls + c.whatsapps > 0) '${c.calls} llamadas · ${c.whatsapps} WhatsApp',
          if (c.lastContact != null) 'último contacto ${appointmentLabel(c.lastContact!, withTime: false)}',
        ].join(' · ');

    return Scaffold(
      appBar: AppBar(title: const Text('Limpieza de la hoja')),
      body: d == null
          ? Center(
              child: _error == null
                  ? const Column(mainAxisSize: MainAxisSize.min, children: [
                      CircularProgressIndicator(),
                      SizedBox(height: 12),
                      Text('Revisando todos tus contactos…'),
                    ])
                  : Padding(
                      padding: const EdgeInsets.all(24),
                      child: Column(mainAxisSize: MainAxisSize.min, children: [
                        Text(_error!, textAlign: TextAlign.center),
                        const SizedBox(height: 12),
                        OutlinedButton(onPressed: _load, child: const Text('Reintentar')),
                      ]),
                    ))
          : RefreshIndicator(
              onRefresh: _load,
              child: ListView(
                padding: const EdgeInsets.fromLTRB(12, 8, 12, 32),
                children: [
                  if (_working) const LinearProgressIndicator(minHeight: 2),
                  if ((d.totals['duplicados'] ?? 0) +
                          (d.totals['sinFormato'] ?? 0) +
                          (d.totals['incompletos'] ?? 0) +
                          (d.totals['sinNombre'] ?? 0) ==
                      0)
                    const Padding(
                      padding: EdgeInsets.all(24),
                      child: Text('¡Tu hoja está limpia! ✨', textAlign: TextAlign.center),
                    ),
                  // --- Sin +57 ---
                  if (d.noCountryCode.isNotEmpty) ...[
                    header('Números sin +57', d.totals['sinFormato'] ?? 0,
                        'Celulares de 10 dígitos sin la clave del país.'),
                    Card(
                      child: Column(
                        children: [
                          for (final x in d.noCountryCode.take(5))
                            ListTile(
                              dense: true,
                              title: Text(x.contact.name),
                              subtitle: Text('${x.contact.phone}  →  ${x.fixed}'),
                            ),
                          Padding(
                            padding: const EdgeInsets.all(12),
                            child: FilledButton.icon(
                              onPressed: _working ? null : () => _fixAll(d.totals['sinFormato'] ?? 0),
                              icon: const Icon(Icons.auto_fix_high),
                              label: Text('Corregir los ${d.totals['sinFormato']}'),
                            ),
                          ),
                        ],
                      ),
                    ),
                  ],
                  // --- Duplicados ---
                  if (d.duplicates.isNotEmpty) ...[
                    header('Teléfonos repetidos', d.totals['duplicados'] ?? 0,
                        'Elige cuál se queda: recibe las notas y conteos de los otros.'),
                    for (final g in d.duplicates)
                      Card(
                        child: Padding(
                          padding: const EdgeInsets.symmetric(vertical: 4),
                          child: Column(
                            children: [
                              RadioGroup<String>(
                                groupValue: _keep[g.key] ?? g.contacts.first.sno,
                                onChanged: (v) => setState(() => _keep[g.key] = v!),
                                child: Column(
                                  children: [
                                    for (final c in g.contacts)
                                      RadioListTile<String>(
                                        value: c.sno,
                                        dense: true,
                                        title: Text(c.name.isEmpty ? '(sin nombre)' : c.name),
                                        subtitle: Text(subtitle(c)),
                                      ),
                                  ],
                                ),
                              ),
                              OverflowBar(
                                alignment: MainAxisAlignment.end,
                                children: [
                                  TextButton(
                                    onPressed: _working ? null : () => _ignore('d:${g.key}'),
                                    child: const Text('No son la misma persona'),
                                  ),
                                  FilledButton.tonal(
                                    onPressed: _working ? null : () => _merge(g),
                                    child: const Text('Unir'),
                                  ),
                                  const SizedBox(width: 8),
                                ],
                              ),
                            ],
                          ),
                        ),
                      ),
                  ],
                  // --- Incompletos ---
                  if (d.incomplete.isNotEmpty) ...[
                    header('Números incompletos o raros', d.totals['incompletos'] ?? 0,
                        'Tienen menos de 10 dígitos o demasiados.'),
                    for (final c in d.incomplete)
                      Card(
                        child: ListTile(
                          title: Text(c.name.isEmpty ? '(sin nombre)' : c.name),
                          subtitle: Text(c.phone),
                          trailing: PopupMenuButton<String>(
                            onSelected: (v) => switch (v) {
                              'editar' => _editPhone(c),
                              'descartar' => _discard(c),
                              _ => _ignore('i:${c.sno}'),
                            },
                            itemBuilder: (_) => const [
                              PopupMenuItem(value: 'editar', child: Text('Corregir número')),
                              PopupMenuItem(value: 'descartar', child: Text('Descartar')),
                              PopupMenuItem(value: 'ignorar', child: Text('Está bien así')),
                            ],
                          ),
                        ),
                      ),
                  ],
                  // --- Sin nombre ---
                  if (d.noName.isNotEmpty) ...[
                    header('Sin nombre', d.totals['sinNombre'] ?? 0,
                        'Tienen teléfono pero no nombre: escríbeles el nombre en la hoja o descártalos.'),
                    for (final c in d.noName)
                      Card(
                        child: ListTile(
                          title: Text(c.phone),
                          subtitle: Text('Fila ${c.row} de la hoja'),
                          trailing: TextButton(
                            onPressed: _working ? null : () => _discard(c),
                            child: const Text('Descartar'),
                          ),
                        ),
                      ),
                  ],
                ],
              ),
            ),
    );
  }
}
