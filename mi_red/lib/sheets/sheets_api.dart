import 'dart:async';
import 'dart:convert';

import 'package:flutter/foundation.dart' show kIsWeb;
import 'package:http/http.dart' as http;
import 'package:shared_preferences/shared_preferences.dart';

import 'sheets_models.dart';

/// Dirección de la aplicación web de Apps Script y token de acceso.
class SheetsConnection {
  const SheetsConnection({required this.url, required this.token});

  final String url;
  final String token;

  static const _urlKey = 'sheets_url';
  static const _tokenKey = 'sheets_token';

  static Future<SheetsConnection?> load() async {
    final prefs = await SharedPreferences.getInstance();
    final url = prefs.getString(_urlKey) ?? '';
    final token = prefs.getString(_tokenKey) ?? '';
    if (url.isEmpty || token.isEmpty) return null;
    return SheetsConnection(url: url, token: token);
  }

  Future<void> save() async {
    final prefs = await SharedPreferences.getInstance();
    await prefs.setString(_urlKey, url);
    await prefs.setString(_tokenKey, token);
  }

  static Future<void> clear() async {
    final prefs = await SharedPreferences.getInstance();
    await prefs.remove(_urlKey);
    await prefs.remove(_tokenKey);
    await prefs.remove(SheetsApi._lastTodayKey);
    await prefs.remove(SheetsApi._lastContactsKey);
  }

  /// Valida que la dirección sea una aplicación web de Apps Script.
  static String? validateUrl(String url) {
    final uri = Uri.tryParse(url.trim());
    if (uri == null || uri.scheme != 'https' || uri.host != 'script.google.com') {
      return 'Debe empezar por https://script.google.com/';
    }
    if (!uri.path.endsWith('/exec')) {
      return 'Usa la dirección que termina en /exec';
    }
    return null;
  }
}

class SheetsException implements Exception {
  const SheetsException(this.message);

  final String message;

  @override
  String toString() => message;
}

/// Cliente del programa de la hoja. Todas las llamadas son POST con JSON.
class SheetsApi {
  SheetsApi(this.connection, {http.Client? client})
      : _client = client ?? http.Client();

  final SheetsConnection connection;
  final http.Client _client;

  static const _timeout = Duration(seconds: 60);

  Future<dynamic> _call(String action, [Map<String, dynamic> data = const {}]) async {
    final body = jsonEncode({...data, 'accion': action, 'token': connection.token});
    try {
      // Apps Script responde un POST con una redirección (302) a la
      // respuesta real, que se lee con un GET.
      // En el navegador (pruebas en la web) la redirección la sigue el
      // propio navegador.
      final request = http.Request('POST', Uri.parse(connection.url))
        ..followRedirects = kIsWeb
        ..headers['Content-Type'] = 'application/json'
        ..body = body;
      var response = await http.Response.fromStream(
          await _client.send(request).timeout(_timeout));
      final location = response.headers['location'];
      if (response.statusCode >= 300 && response.statusCode < 400 && location != null) {
        response = await _client.get(Uri.parse(location)).timeout(_timeout);
      }
      return decodeResponse(response.statusCode, response.body);
    } on SheetsException {
      rethrow;
    } on TimeoutException {
      throw const SheetsException(
          'La hoja tardó demasiado en responder. Inténtalo de nuevo.');
    } catch (_) {
      throw const SheetsException(
          'No se pudo conectar con la hoja. Revisa tu internet.');
    }
  }

  /// Interpreta la respuesta del programa: {ok: true, datos} o {ok: false, error}.
  static dynamic decodeResponse(int status, String body) {
    if (status != 200) {
      throw SheetsException('La hoja respondió con un error ($status).');
    }
    final Map<String, dynamic> json;
    try {
      json = jsonDecode(body) as Map<String, dynamic>;
    } catch (_) {
      // Una página HTML suele ser la pantalla de inicio de sesión de Google:
      // la aplicación web no está publicada para "Cualquier persona".
      throw const SheetsException(
          'La hoja no devolvió datos. Revisa que la aplicación web esté '
          'publicada con acceso para "Cualquier persona".');
    }
    if (json['ok'] != true) {
      final error = '${json['error'] ?? 'Error desconocido'}';
      if (error.contains('Token')) {
        throw const SheetsException(
            'El token no coincide. Cópialo de nuevo desde la hoja: menú '
            'Mi Red App → Ver datos de conexión.');
      }
      throw SheetsException(error);
    }
    return json['datos'];
  }

  Future<SheetInfo> ping() async =>
      SheetInfo.fromJson(Map<String, dynamic>.from(await _call('ping') as Map));

  // Lo último que respondió la hoja se guarda en el teléfono para mostrarlo
  // al instante la próxima vez, mientras llegan los datos nuevos.
  static const _lastTodayKey = 'sheets_ultimo_hoy';
  static const _lastContactsKey = 'sheets_ultimos_contactos';

  Future<void> _remember(String key, Object? data) async {
    try {
      final prefs = await SharedPreferences.getInstance();
      await prefs.setString(key, jsonEncode(data));
    } catch (_) {
      // Guardar la copia es opcional.
    }
  }

  static Future<Object?> _recall(String key) async {
    try {
      final prefs = await SharedPreferences.getInstance();
      final raw = prefs.getString(key);
      return raw == null ? null : jsonDecode(raw);
    } catch (_) {
      return null;
    }
  }

  /// Mensajes por situación de la última carga de "Hoy" (para elegir
  /// mensaje al abrir WhatsApp desde cualquier pantalla).
  static Map<String, String> situations = const {};

  Future<TodayData> today() async {
    final data = await _call('hoy');
    unawaited(_remember(_lastTodayKey, data));
    final today = TodayData.fromJson(Map<String, dynamic>.from(data as Map));
    situations = today.situations;
    return today;
  }

  /// Embudo, conversión, horario y actividad de los últimos días.
  Future<ProgressData> progress() async =>
      ProgressData.fromJson(Map<String, dynamic>.from(await _call('avance') as Map));

  /// Agenda una cita: queda en la hoja (estado Agendado) y en Google Calendar.
  Future<({SheetContact contact, bool inCalendar, String calendarError})> schedule(
    SheetContact c,
    DateTime at, {
    String note = '',
    int minutes = 60,
  }) async {
    String two(int n) => n.toString().padLeft(2, '0');
    final d = Map<String, dynamic>.from(await _call('agendar', {
      'sno': c.sno,
      'fila': c.row,
      'fecha': isoDate(at),
      'hora': '${two(at.hour)}:${two(at.minute)}',
      'minutos': minutes,
      if (note.trim().isNotEmpty) 'nota': note.trim(),
    }) as Map);
    return (
      contact: SheetContact.fromJson(Map<String, dynamic>.from(d['contacto'] as Map)),
      inCalendar: d['calendario'] == true,
      calendarError: '${d['errorCalendario'] ?? ''}',
    );
  }

  /// Sugerencia de Gemini para calificar (la hoja no le envía teléfonos).
  Future<QualifySuggestion> suggestQualification(SheetContact c) async =>
      QualifySuggestion.fromJson(Map<String, dynamic>.from(
          await _call('sugerirCalificacion', {'sno': c.sno, 'fila': c.row}) as Map));

  /// El último "Hoy" guardado en el teléfono, o null.
  Future<TodayData?> lastToday() async {
    final data = await _recall(_lastTodayKey);
    if (data is! Map) return null;
    try {
      final today = TodayData.fromJson(Map<String, dynamic>.from(data));
      if (situations.isEmpty) situations = today.situations;
      return today;
    } catch (_) {
      return null;
    }
  }

  static List<SheetContact> _contacts(List list) => [
        for (final c in list) SheetContact.fromJson(Map<String, dynamic>.from(c as Map)),
      ];

  Future<List<SheetContact>> search(String query, {int limit = 50}) async =>
      (await searchPage(query, limit: limit)).contacts;

  /// Una página de resultados y cuántos coinciden en total.
  Future<({List<SheetContact> contacts, int? total})> searchPage(String query,
      {int limit = 50, int offset = 0}) async {
    final data = await _call(
        'buscar', {'q': query, 'limite': limit, 'desde': offset, 'conTotal': true});
    // Un programa de la hoja anterior responde solo la lista.
    final list = (data is Map ? data['contactos'] : data) as List;
    final total = data is Map ? (data['total'] as num?)?.toInt() : null;
    if (query.trim().isEmpty && offset == 0) {
      unawaited(_remember(_lastContactsKey, list));
    }
    return (contacts: _contacts(list), total: total);
  }

  /// La última lista inicial de contactos guardada en el teléfono, o null.
  Future<List<SheetContact>?> lastContacts() async {
    final data = await _recall(_lastContactsKey);
    if (data is! List) return null;
    try {
      return _contacts(data);
    } catch (_) {
      return null;
    }
  }

  Future<(SheetContact, List<ContactLogEntry>)> contact(SheetContact c) async {
    final d = Map<String, dynamic>.from(
        await _call('contacto', {'sno': c.sno, 'fila': c.row}) as Map);
    return (
      SheetContact.fromJson(Map<String, dynamic>.from(d['contacto'] as Map)),
      [
        for (final e in (d['historial'] as List? ?? const []))
          ContactLogEntry.fromJson(Map<String, dynamic>.from(e as Map)),
      ],
    );
  }

  /// Registra una llamada o un WhatsApp y devuelve el contacto actualizado.
  Future<SheetContact> log(
    SheetContact c, {
    required bool whatsapp,
    required ContactResult result,
    String? status,
    String? note,
    DateTime? nextDate,
    String? nextStep,
  }) async {
    final d = Map<String, dynamic>.from(await _call('registrar', {
      'sno': c.sno,
      'fila': c.row,
      'canal': whatsapp ? 'whatsapp' : 'llamada',
      'resultado': result.code,
      'estado': ?status,
      if (note != null && note.trim().isNotEmpty) 'nota': note.trim(),
      if (nextDate != null) 'proximaFecha': isoDate(nextDate),
      if (nextStep != null && nextStep.trim().isNotEmpty) 'proximoPaso': nextStep.trim(),
    }) as Map);
    return SheetContact.fromJson(Map<String, dynamic>.from(d['contacto'] as Map));
  }

  /// Contactos sin calificar (sin Acción), por prioridad, y cuántos faltan.
  Future<({List<SheetContact> contacts, int total})> toQualify(
      {int offset = 0, int limit = 30}) async {
    final d = Map<String, dynamic>.from(
        await _call('porCalificar', {'desde': offset, 'limite': limit}) as Map);
    return (
      contacts: _contacts(d['contactos'] as List? ?? const []),
      total: (d['total'] as num?)?.toInt() ?? 0,
    );
  }

  /// Califica: marca la Acción (Llamada o WhatsApp) y, si se pide, cambia la
  /// calificación y lo agrega al bloque de hoy.
  ///
  /// Devuelve el contacto actualizado y los valores anteriores, para
  /// deshacer con [undoQualify].
  Future<({SheetContact contact, Map<String, dynamic> before})> qualify(
    SheetContact c, {
    required bool whatsapp,
    String? grade,
    bool addToToday = false,
  }) async {
    final d = Map<String, dynamic>.from(await _call('calificar', {
      'sno': c.sno,
      'fila': c.row,
      'marca': whatsapp ? 'WhatsApp' : 'Llamada',
      'calificacion': ?grade,
      'alBloqueDeHoy': addToToday,
    }) as Map);
    return (
      contact: SheetContact.fromJson(Map<String, dynamic>.from(d['contacto'] as Map)),
      before: Map<String, dynamic>.from(d['antes'] as Map? ?? const {}),
    );
  }

  /// Deshace una calificación con los valores que devolvió [qualify].
  Future<SheetContact> undoQualify(SheetContact c, Map<String, dynamic> before) async {
    final d = Map<String, dynamic>.from(await _call(
        'deshacerCalificacion', {'sno': c.sno, 'fila': c.row, 'antes': before}) as Map);
    return SheetContact.fromJson(Map<String, dynamic>.from(d['contacto'] as Map));
  }

  /// "No agregar": lo marca como descartado y lo copia a la pestaña
  /// Descartados; ya no sale en Calificar ni en los bloques.
  Future<void> discard(SheetContact c) =>
      _call('descartar', {'sno': c.sno, 'fila': c.row});

  /// Marca "No interesado" sin registrar una llamada.
  Future<void> notInterested(SheetContact c) =>
      _call('noInteresado', {'sno': c.sno, 'fila': c.row});

  /// Borra el contacto de la hoja; antes se copia la fila completa a la
  /// pestaña Borrados.
  Future<void> delete(SheetContact c) =>
      _call('borrar', {'sno': c.sno, 'fila': c.row});

  /// Deshace "No agregar".
  Future<void> restore(SheetContact c) =>
      _call('restaurar', {'sno': c.sno, 'fila': c.row});

  Future<SheetContact> add({
    required String name,
    required String phone,
    String city = '',
    String segment = '',
    String notes = '',
    String grade = '',
    String action = '',
    bool addToTodayBlock = true,
    bool force = false,
  }) async {
    final d = Map<String, dynamic>.from(await _call('agregar', {
      if (grade.isNotEmpty) 'calificacion': grade,
      if (action.isNotEmpty) 'marca': action,
      'nombre': name,
      'telefono': phone,
      'ciudad': city,
      if (segment.isNotEmpty) 'segmento': segment,
      'notas': notes,
      'alBloqueDeHoy': addToTodayBlock,
      'forzar': force,
    }) as Map);
    return SheetContact.fromJson(Map<String, dynamic>.from(d['contacto'] as Map));
  }

  Future<List<DailyLog>> dailyLogs() async {
    final list = await _call('diario') as List;
    return [
      for (final r in list) DailyLog.fromJson(Map<String, dynamic>.from(r as Map)),
    ];
  }

  /// Genera ahora el registro de hoy (con Gemini si hay clave).
  Future<String> summarizeToday() async {
    final d = Map<String, dynamic>.from(await _call('resumir') as Map);
    return '${d['resumen'] ?? ''}';
  }
}

String isoDate(DateTime d) =>
    '${d.year.toString().padLeft(4, '0')}-${d.month.toString().padLeft(2, '0')}-'
    '${d.day.toString().padLeft(2, '0')}';
