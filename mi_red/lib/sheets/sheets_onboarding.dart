import 'dart:convert';
import 'dart:io';

import 'package:excel/excel.dart';
import 'package:flutter/foundation.dart';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:path_provider/path_provider.dart';
import 'package:share_plus/share_plus.dart';

import '../widgets/common.dart';
import 'sheets_api.dart';

/// Un contacto leído de la agenda del teléfono.
class PhoneContact {
  const PhoneContact({required this.name, required this.phones, this.email = ''});

  factory PhoneContact.fromJson(Map<String, dynamic> j) => PhoneContact(
        name: '${j['nombre'] ?? ''}'.trim(),
        phones: [for (final p in (j['telefonos'] as List? ?? const [])) '$p'],
        email: '${j['email'] ?? ''}',
      );

  final String name;
  final List<String> phones;
  final String email;

  String get phone => phones.isEmpty ? '' : phones.first;

  Map<String, dynamic> toJson() => {'nombre': name, 'telefonos': phones, 'email': email};

  /// Lo que recibe la acción "importar" de la hoja.
  Map<String, dynamic> toSheet(String segment) => {
        'nombre': name,
        'telefono': phone,
        if (phones.length > 1) 'otros': phones.sublist(1),
        if (email.isNotEmpty) 'email': email,
        if (segment.isNotEmpty) 'segmento': segment,
      };
}

/// Igual que en la hoja: 10 dígitos que empiezan por 3 → +57 3xx xxx xxxx.
String formatPhoneCo(String phone) {
  var d = phone.replaceAll(RegExp(r'\D'), '');
  if (d.length == 10 && d.startsWith('3')) d = '57$d';
  if (d.length == 12 && d.startsWith('57')) {
    return '+57 ${d.substring(2, 5)} ${d.substring(5, 8)} ${d.substring(8)}';
  }
  return phone.trim();
}

String _key(String phone) {
  final d = phone.replaceAll(RegExp(r'\D'), '');
  return d.length > 10 ? d.substring(d.length - 10) : d;
}

/// Quita los que no tienen número y los repetidos (mismo número).
List<PhoneContact> cleanPhoneContacts(List<PhoneContact> list) {
  final seen = <String>{};
  final out = <PhoneContact>[];
  for (final c in list) {
    final k = _key(c.phone);
    if (k.length < 7 || !seen.add(k)) continue;
    out.add(c);
  }
  return out;
}

/// Encabezado de "Contactos calificados" (A a V), el mismo de la hoja.
const sheetHeader = [
  'Prioridad', 'Calificación', 'Puntaje', 'Segmento', 'Nombre', 'Teléfono', 'Otros teléfonos',
  'País', 'Ciudad', 'Email', 'Dirección', 'Señales detectadas', 'Siguiente acción sugerida',
  'Link WhatsApp', 'SNo', 'Acción', 'Fecha calificación', 'Estado', 'Último contacto',
  'Próximo seguimiento', 'Notas', 'Nivel',
];

/// Filas con el formato de la hoja, listas para Google Sheets.
List<List<String>> sheetRows(List<PhoneContact> contacts, DateTime today, {String segment = 'Contactos del celular'}) {
  final dm = '${today.day.toString().padLeft(2, '0')}/${today.month.toString().padLeft(2, '0')}';
  var sno = 0;
  return [
    for (final c in cleanPhoneContacts(contacts))
      () {
        final phone = formatPhoneCo(c.phone);
        final digits = phone.replaceAll(RegExp(r'\D'), '');
        sno++;
        return [
          '', '', '', segment, c.name.isEmpty ? phone : c.name, phone,
          c.phones.skip(1).map(formatPhoneCo).where((p) => _key(p) != _key(phone)).take(3).join(' / '),
          phone.startsWith('+57') || digits.length == 10 ? 'Colombia' : '', '', c.email, '',
          'importado del celular $dm', 'Calificar y contactar', 'https://wa.me/$digits', '$sno',
          '', '', 'Pendiente', '', '', '', '',
        ];
      }(),
  ];
}

/// Archivo .xlsx con la pestaña "Contactos calificados" en el formato de la app.
List<int> buildContactsXlsx(List<PhoneContact> contacts, DateTime today) {
  final excel = Excel.createExcel();
  final first = excel.getDefaultSheet() ?? 'Sheet1';
  excel.rename(first, 'Contactos calificados');
  final sheet = excel['Contactos calificados'];
  sheet.appendRow([for (final h in sheetHeader) TextCellValue(h)]);
  for (final r in sheetRows(contacts, today)) {
    sheet.appendRow([for (final v in r) v.isEmpty ? null : TextCellValue(v)]);
  }
  return excel.encode() ?? const [];
}

/// Guarda los contactos del celular dentro de la app mientras se conecta la hoja.
class PhoneContactsStore {
  PhoneContactsStore._();

  static Future<File> _file() async =>
      File('${(await getApplicationDocumentsDirectory()).path}/contactos_celular.json');

  static Future<List<PhoneContact>> load() async {
    if (kIsWeb) return const [];
    try {
      final f = await _file();
      if (!await f.exists()) return const [];
      final j = jsonDecode(await f.readAsString()) as List;
      return [for (final x in j) PhoneContact.fromJson(Map<String, dynamic>.from(x as Map))];
    } catch (_) {
      return const [];
    }
  }

  static Future<void> save(List<PhoneContact> list) async {
    final f = await _file();
    await f.writeAsString(jsonEncode([for (final c in list) c.toJson()]));
  }

  static Future<void> clear() async {
    final f = await _file();
    if (await f.exists()) await f.delete();
  }
}

/// Lee toda la agenda del teléfono (pide el permiso la primera vez).
Future<List<PhoneContact>> readPhoneContacts() async {
  try {
    final r = await const MethodChannel('mi_red/apps').invokeMethod<List>('readAllContacts');
    return cleanPhoneContacts([
      for (final x in r ?? const []) PhoneContact.fromJson(Map<String, dynamic>.from(x as Map)),
    ]);
  } on PlatformException catch (e) {
    throw Exception(e.code == 'sin_permiso'
        ? 'Sin permiso para leer los contactos. Actívalo en Ajustes del teléfono → Apps → Mi Red Sheets → Permisos.'
        : e.message ?? 'No se pudieron leer los contactos');
  } on MissingPluginException {
    throw Exception('Esta versión no puede leer los contactos.');
  }
}

Future<void> shareContactsFile(List<PhoneContact> contacts) async {
  final dir = await getTemporaryDirectory();
  final file = File('${dir.path}/Mi Red - contactos.xlsx');
  await file.writeAsBytes(buildContactsXlsx(contacts, DateTime.now()));
  await SharePlus.instance.share(ShareParams(
    files: [XFile(file.path, mimeType: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet')],
    text: 'Mis contactos para Mi Red. Súbelo a Google Drive y ábrelo con Google Sheets.',
  ));
}

/// Traer los contactos del celular: se guardan en la app y, si hay hoja
/// conectada ([api]), se suben a ella.
class ImportPhoneContactsScreen extends StatefulWidget {
  const ImportPhoneContactsScreen({super.key, this.api});

  final SheetsApi? api;

  @override
  State<ImportPhoneContactsScreen> createState() => _ImportPhoneContactsScreenState();
}

class _ImportPhoneContactsScreenState extends State<ImportPhoneContactsScreen> {
  List<PhoneContact>? _contacts;
  final _segment = TextEditingController(text: 'Contactos del celular');
  final _search = TextEditingController();
  bool _busy = false;
  String? _progress;
  String? _result;

  @override
  void initState() {
    super.initState();
    PhoneContactsStore.load().then((l) {
      if (mounted) setState(() => _contacts = l);
    });
  }

  @override
  void dispose() {
    _segment.dispose();
    _search.dispose();
    super.dispose();
  }

  Future<void> _read() async {
    setState(() => _busy = true);
    try {
      final l = await readPhoneContacts();
      await PhoneContactsStore.save(l);
      if (!mounted) return;
      setState(() {
        _contacts = l;
        _result = null;
      });
      showSnack(context, '${l.length} contactos guardados en la app ✅');
    } catch (e) {
      if (mounted) showSnack(context, '$e'.replaceFirst('Exception: ', ''));
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _upload() async {
    final api = widget.api!;
    final list = _contacts ?? const [];
    setState(() {
      _busy = true;
      _progress = 'Subiendo 0 de ${list.length}…';
    });
    try {
      final r = await api.importContacts(
        [for (final c in list) c.toSheet(_segment.text.trim())],
        onProgress: (done, total) {
          if (mounted) setState(() => _progress = 'Subiendo $done de $total…');
        },
      );
      await PhoneContactsStore.clear();
      if (!mounted) return;
      setState(() {
        _contacts = const [];
        _result = '✅ ${r.added} contactos nuevos en tu hoja.'
            '${r.repeated > 0 ? ' ${r.repeated} ya estaban (no se repitieron).' : ''}'
            '${r.noNumber > 0 ? ' ${r.noNumber} sin número válido.' : ''}'
            '\n\nLos encuentras en Calificar, con el segmento "${_segment.text.trim()}".';
      });
    } catch (e) {
      if (mounted) showSnack(context, '$e');
    } finally {
      if (mounted) {
        setState(() {
          _busy = false;
          _progress = null;
        });
      }
    }
  }

  Future<void> _share() async {
    setState(() => _busy = true);
    try {
      await shareContactsFile(_contacts ?? const []);
    } catch (e) {
      if (mounted) showSnack(context, '$e');
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _clear() async {
    final ok = await confirm(context,
        title: '¿Borrar los contactos guardados en la app?',
        message: 'Solo se borran de Mi Red; tu agenda del teléfono no cambia.',
        action: 'Borrar');
    if (!ok) return;
    await PhoneContactsStore.clear();
    if (mounted) setState(() => _contacts = const []);
  }

  @override
  Widget build(BuildContext context) {
    final list = _contacts;
    final q = _search.text.trim().toLowerCase();
    final shown = list == null
        ? const <PhoneContact>[]
        : (q.isEmpty ? list : list.where((c) => c.name.toLowerCase().contains(q) || c.phone.contains(q)).toList());
    return Scaffold(
      appBar: AppBar(title: const Text('Contactos del celular')),
      body: list == null
          ? const Center(child: CircularProgressIndicator())
          : ListView(
              padding: const EdgeInsets.fromLTRB(16, 8, 16, 32),
              children: [
                if (_result != null)
                  Card(
                    color: const Color(0xFF2EBD85).withValues(alpha: 0.15),
                    child: Padding(padding: const EdgeInsets.all(16), child: Text(_result!)),
                  ),
                Text(
                  list.isEmpty
                      ? 'Trae todos los contactos de tu agenda. Quedan guardados en la app '
                          '(solo en este teléfono) hasta que los subas a tu hoja de Google Sheets.'
                      : '${list.length} contactos guardados en la app.',
                  style: Theme.of(context).textTheme.titleMedium,
                ),
                const SizedBox(height: 12),
                OutlinedButton.icon(
                  onPressed: _busy ? null : _read,
                  icon: const Icon(Icons.contacts_outlined),
                  label: Text(list.isEmpty ? 'Leer contactos del celular' : 'Volver a leer la agenda'),
                ),
                if (list.isNotEmpty) ...[
                  const SizedBox(height: 16),
                  TextField(
                    controller: _segment,
                    decoration: const InputDecoration(
                      labelText: 'Segmento en la hoja',
                      helperText: 'Así los reconoces después en Calificar y en Contactos',
                    ),
                  ),
                  const SizedBox(height: 16),
                  if (widget.api != null)
                    FilledButton.icon(
                      onPressed: _busy ? null : _upload,
                      icon: const Icon(Icons.cloud_upload_outlined),
                      label: Text('Subir ${list.length} a mi hoja'),
                    ),
                  if (_progress != null)
                    Padding(
                      padding: const EdgeInsets.only(top: 8),
                      child: Column(children: [const LinearProgressIndicator(), const SizedBox(height: 4), Text(_progress!)]),
                    ),
                  const SizedBox(height: 8),
                  OutlinedButton.icon(
                    onPressed: _busy ? null : _share,
                    icon: const Icon(Icons.table_view_outlined),
                    label: const Text('Descargar archivo para Google Sheets'),
                  ),
                  const Padding(
                    padding: EdgeInsets.symmetric(vertical: 6),
                    child: Text(
                      'El archivo ya trae la pestaña "Contactos calificados" con las columnas de la app. '
                      'Guárdalo en Google Drive y ábrelo con Google Sheets.',
                    ),
                  ),
                  TextButton.icon(
                    onPressed: _busy ? null : _clear,
                    icon: const Icon(Icons.delete_outline),
                    label: const Text('Borrar de la app'),
                  ),
                  const Divider(),
                  TextField(
                    controller: _search,
                    onChanged: (_) => setState(() {}),
                    decoration: const InputDecoration(prefixIcon: Icon(Icons.search), hintText: 'Buscar'),
                  ),
                  for (final c in shown.take(200))
                    ListTile(
                      dense: true,
                      contentPadding: EdgeInsets.zero,
                      leading: const Icon(Icons.person_outline),
                      title: Text(c.name.isEmpty ? '(sin nombre)' : c.name),
                      subtitle: Text(formatPhoneCo(c.phone)),
                    ),
                  if (shown.length > 200)
                    Padding(
                      padding: const EdgeInsets.all(8),
                      child: Text('…y ${shown.length - 200} más', textAlign: TextAlign.center),
                    ),
                ],
              ],
            ),
    );
  }
}

const googleSignupUrl = 'https://accounts.google.com/signup';
const newSheetUrl = 'https://sheets.new';

/// Guía paso a paso para crear la hoja de Google y conectarla con la app.
class GoogleSheetGuideScreen extends StatefulWidget {
  const GoogleSheetGuideScreen({super.key});

  @override
  State<GoogleSheetGuideScreen> createState() => _GoogleSheetGuideScreenState();
}

class _GoogleSheetGuideScreenState extends State<GoogleSheetGuideScreen> {
  int _saved = 0;

  @override
  void initState() {
    super.initState();
    _refresh();
  }

  Future<void> _refresh() async {
    final l = await PhoneContactsStore.load();
    if (mounted) setState(() => _saved = l.length);
  }

  Future<String> _program() => rootBundle.loadString('sheets_backend/Codigo.gs');

  Future<void> _copyProgram() async {
    await Clipboard.setData(ClipboardData(text: await _program()));
    if (mounted) showSnack(context, 'Programa copiado. Pégalo en Apps Script (paso 4).');
  }

  Future<void> _sendProgram() async {
    final dir = await getTemporaryDirectory();
    final file = File('${dir.path}/Codigo.gs.txt');
    await file.writeAsString(await _program());
    await SharePlus.instance.share(ShareParams(
      files: [XFile(file.path, mimeType: 'text/plain')],
      text: 'Programa de Mi Red para pegar en Apps Script.',
    ));
  }

  Widget _step(int n, String title, List<Widget> children) => Card(
        margin: const EdgeInsets.only(bottom: 12),
        child: Padding(
          padding: const EdgeInsets.all(16),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Row(children: [
                CircleAvatar(radius: 14, backgroundColor: gold, child: Text('$n', style: const TextStyle(color: Colors.black87))),
                const SizedBox(width: 12),
                Expanded(child: Text(title, style: Theme.of(context).textTheme.titleMedium)),
              ]),
              const SizedBox(height: 8),
              ...children,
            ],
          ),
        ),
      );

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Crear mi hoja de Google')),
      body: ListView(
        padding: const EdgeInsets.fromLTRB(16, 8, 16, 32),
        children: [
          const Text('Tus contactos quedan en tu propia hoja de Google Sheets, gratis, y la app '
              'trabaja sobre ella. Sigue estos pasos una sola vez.'),
          const SizedBox(height: 12),
          _step(1, 'Tu cuenta de Google', [
            const Text('Si ya usas Gmail o la Play Store, ya tienes una: sigue al paso 2.'),
            const SizedBox(height: 8),
            OutlinedButton.icon(
              onPressed: () => launchExternal(context, Uri.parse(googleSignupUrl)),
              icon: const Icon(Icons.person_add_alt_1_outlined),
              label: const Text('No tengo cuenta: crearla gratis'),
            ),
          ]),
          _step(2, 'Trae tus contactos del celular', [
            Text(_saved == 0
                ? 'Se guardan en la app mientras creas la hoja.'
                : '✅ $_saved contactos guardados en la app.'),
            const SizedBox(height: 8),
            OutlinedButton.icon(
              onPressed: () async {
                await Navigator.of(context)
                    .push(MaterialPageRoute(builder: (_) => const ImportPhoneContactsScreen()));
                _refresh();
              },
              icon: const Icon(Icons.contacts_outlined),
              label: Text(_saved == 0 ? 'Traer contactos' : 'Ver o volver a leer'),
            ),
          ]),
          _step(3, 'Crea la hoja', [
            const Text('Elige una:'),
            const SizedBox(height: 8),
            FilledButton.tonalIcon(
              onPressed: () => launchExternal(context, Uri.parse(newSheetUrl)),
              icon: const Icon(Icons.add_chart_outlined),
              label: const Text('Crear una hoja vacía'),
            ),
            const Padding(
              padding: EdgeInsets.symmetric(vertical: 6),
              child: Text('Tus contactos se suben desde la app al final (paso 5). Es lo más fácil.'),
            ),
            OutlinedButton.icon(
              onPressed: _saved == 0
                  ? null
                  : () async => shareContactsFile(await PhoneContactsStore.load()),
              icon: const Icon(Icons.table_view_outlined),
              label: const Text('O descargar el archivo con mis contactos'),
            ),
            const Padding(
              padding: EdgeInsets.only(top: 6),
              child: Text('Guárdalo en Google Drive, ábrelo y usa Archivo → Guardar como hoja de cálculo de Google.'),
            ),
          ]),
          _step(4, 'Pon el programa de Mi Red en la hoja', [
            const Text('Este paso es más cómodo en un computador (sheets.google.com con tu misma cuenta).'),
            const SizedBox(height: 8),
            Row(children: [
              Expanded(
                child: OutlinedButton.icon(
                  onPressed: _copyProgram,
                  icon: const Icon(Icons.copy),
                  label: const Text('Copiar'),
                ),
              ),
              const SizedBox(width: 8),
              Expanded(
                child: OutlinedButton.icon(
                  onPressed: _sendProgram,
                  icon: const Icon(Icons.send_outlined),
                  label: const Text('Enviármelo'),
                ),
              ),
            ]),
            const SizedBox(height: 8),
            const Text(
              'a. En la hoja: Extensiones → Apps Script.\n'
              'b. Borra lo que haya, pega el programa y toca Guardar.\n'
              'c. Recarga la hoja: aparece el menú "Mi Red App".\n'
              'd. Mi Red App → 1. Configurar la hoja (acepta los permisos de Google).\n'
              'e. En Apps Script: Implementar → Nueva implementación → tipo "Aplicación web", '
              'Ejecutar como: Yo, Quién tiene acceso: Cualquier persona → Implementar.\n'
              'f. En la hoja: Mi Red App → Ver datos de conexión para la app.',
            ),
          ]),
          _step(5, 'Conecta la app', [
            const Text('Vuelve a la pantalla anterior, pega la dirección y el token, y toca Conectar. '
                'La app te ofrece subir los contactos guardados.'),
            const SizedBox(height: 8),
            FilledButton(onPressed: () => Navigator.pop(context), child: const Text('Ir a conectar')),
          ]),
        ],
      ),
    );
  }
}
