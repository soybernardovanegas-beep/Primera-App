import 'dart:async';
import 'dart:convert';

import 'package:flutter/foundation.dart' show ValueNotifier, kIsWeb;
import 'package:http/http.dart' as http;
import 'package:shared_preferences/shared_preferences.dart';

import 'sheets_models.dart';
import 'sheets_native.dart';
import 'sheets_offline.dart';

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

/// No hubo conexión (o la hoja no respondió a tiempo).
class SheetsConnectionError extends SheetsException {
  const SheetsConnectionError(super.message);
}

/// Sin internet: la acción quedó guardada en el celular y se enviará sola.
class QueuedOffline extends SheetsException {
  const QueuedOffline()
      : super('Sin internet: quedó guardado en el celular y se enviará a la '
            'hoja cuando vuelva la conexión.');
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
      throw const SheetsConnectionError(
          'La hoja tardó demasiado en responder. Inténtalo de nuevo.');
    } catch (_) {
      throw const SheetsConnectionError(
          'No se pudo conectar con la hoja. Revisa tu internet.');
    }
  }

  /// Para acciones que se pueden hacer sin internet: si no hay conexión, se
  /// guardan en el celular ([OfflineQueue]) y se lanza [QueuedOffline].
  Future<dynamic> _callOrQueue(String action, Map<String, dynamic> data, String label) async {
    final now = DateTime.now();
    final withId = {
      ...data,
      'idUnico': OfflineQueue.newId(),
      'fechaOriginal': isoDate(now),
      'horaOriginal':
          '${now.hour.toString().padLeft(2, '0')}:${now.minute.toString().padLeft(2, '0')}',
    };
    try {
      final r = await _call(action, withId);
      unawaited(sendPending());
      return r;
    } on SheetsConnectionError {
      await OfflineQueue.add(PendingAction(
          id: '${withId['idUnico']}', action: action, data: withId, label: label, createdAt: now));
      pendingCount.value = (await OfflineQueue.load()).length;
      throw const QueuedOffline();
    }
  }

  /// Cuántas acciones esperan conexión (para mostrarlo en pantalla).
  static final pendingCount = ValueNotifier<int>(0);
  static bool _sending = false;

  /// Envía lo guardado sin conexión, en orden. Devuelve cuántas se enviaron.
  Future<int> sendPending() async {
    if (_sending) return 0;
    _sending = true;
    var sent = 0;
    try {
      for (final a in await OfflineQueue.load()) {
        if (a.failed) continue;
        try {
          await _call(a.action, a.data);
          await OfflineQueue.remove(a.id);
          sent++;
        } on SheetsConnectionError {
          break;
        } on SheetsException catch (e) {
          await OfflineQueue.markFailed(a.id, e.message);
        }
      }
    } finally {
      _sending = false;
      pendingCount.value = (await OfflineQueue.load()).length;
    }
    return sent;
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

  // --- Socios ---

  Future<PartnersOverview> partners() async =>
      PartnersOverview.fromJson(Map<String, dynamic>.from(await _call('socios') as Map));

  Future<PartnerDetail> partner(String id) async =>
      PartnerDetail.fromJson(Map<String, dynamic>.from(await _call('socio', {'id': id}) as Map));

  Future<String> savePartner({
    String? id,
    required String name,
    String phone = '',
    String rank = '',
    num goal = 0,
    DateTime? start,
    String notes = '',
    bool active = true,
    String? sponsorId,
  }) async {
    final d = await _call('guardarSocio', {
      'socioDe': ?sponsorId,
      'id': ?id,
      'nombre': name,
      'telefono': phone,
      'rango': rank,
      'meta': goal,
      'inicio': start == null ? '' : isoDate(start),
      'notas': notes,
      'activo': active,
    }) as Map;
    return '${d['id']}';
  }

  Future<int> addPartnerFollowUps(String partnerId, List<PlanPerson> people, {DateTime? presentation, String note = ''}) async {
    final d = await _call('agregarSeguimientosSocio', {
      'socioId': partnerId,
      'personas': [for (final p in people) {'nombre': p.name, 'telefono': p.phone}],
      'fecha': presentation == null ? '' : isoDate(presentation),
      'nota': note,
    }) as Map;
    return (d['agregados'] as num? ?? 0).toInt();
  }

  Future<PartnerFollowUp> updatePartnerFollowUp(
    String id, {
    String? status,
    String? nextStep,
    DateTime? next,
    bool clearNext = false,
    String note = '',
    String? phone,
  }) async {
    final d = await _call('seguimientoSocio', {
      'id': id,
      'estado': ?status,
      'proximoPaso': ?nextStep,
      if (clearNext) 'proximo': '' else if (next != null) 'proximo': isoDate(next),
      'nota': note,
      'telefono': ?phone,
    }) as Map;
    return PartnerFollowUp.fromJson(Map<String, dynamic>.from(d['seguimiento'] as Map));
  }

  Future<void> addPartnerProduction(String partnerId,
      {required String type, num quantity = 0, num value = 0, DateTime? date, String note = ''}) async {
    await _call('produccionSocio', {
      'socioId': partnerId,
      'tipo': type,
      'cantidad': quantity,
      'valor': value,
      'fecha': date == null ? '' : isoDate(date),
      'nota': note,
    });
  }

  Future<PartnerPlan> interpretPartners(String text) async =>
      PartnerPlan.fromJson(Map<String, dynamic>.from(await _call('interpretarSocios', {'texto': text}) as Map));

  /// Guarda lo revisado: devuelve {socios, seguimientos, produccion}.
  Future<Map<String, int>> applyPartnerPlan(List<PartnerPlanAction> actions) async {
    final d = await _call('aplicarPlanSocios', {
      'acciones': [for (final a in actions) a.toJson(isoDate)],
    }) as Map;
    return {for (final e in d.entries) '${e.key}': (e.value as num? ?? 0).toInt()};
  }

  // --- Competencia, plan de rango, recompra, citas y objeciones ---

  Future<({String month, List<CompetitionRow> rows})> competition({String? month}) async {
    final d = Map<String, dynamic>.from(await _call('competencia', {'mes': ?month}) as Map);
    return (
      month: '${d['mes']}',
      rows: [
        for (final r in (d['socios'] as List? ?? const []))
          CompetitionRow.fromJson(Map<String, dynamic>.from(r as Map)),
      ],
    );
  }

  Future<RankPlan> rankPlan() async =>
      RankPlan.fromJson(Map<String, dynamic>.from(await _call('planRango') as Map));

  Future<void> addMyPoints(num points, {DateTime? date, String note = ''}) =>
      _call('misPuntos', {'puntos': points, 'fecha': date == null ? '' : isoDate(date), 'nota': note});

  /// "Ya compró" (done) o recordar en unos días.
  Future<void> markRepurchase(Repurchase r, {required bool done, int days = 5}) => _call('recompra', {
        'clave': r.key,
        'ultima': r.lastSaleIso,
        'accion': done ? 'listo' : 'posponer',
        'dias': days,
      });

  Future<SheetContact> confirmAppointment(SheetContact c) async {
    final d = Map<String, dynamic>.from(await _call('confirmarCita', {'sno': c.sno, 'fila': c.row}) as Map);
    return SheetContact.fromJson(Map<String, dynamic>.from(d['contacto'] as Map));
  }

  Future<List<SavedObjection>> objections() async => [
        for (final o in (await _call('objeciones') as List? ?? const []))
          SavedObjection.fromJson(Map<String, dynamic>.from(o as Map)),
      ];

  Future<ObjectionHelp> answerObjection(String text, {SheetContact? contact}) async =>
      ObjectionHelp.fromJson(Map<String, dynamic>.from(await _call('responderObjecion', {
        'texto': text,
        if (contact != null) 'sno': contact.sno,
        if (contact != null) 'fila': contact.row,
      }) as Map));

  Future<void> saveObjection(String objection, String answer) =>
      _call('guardarObjecion', {'objecion': objection, 'respuesta': answer});

  Future<void> useObjection(SavedObjection o) => _call('usarObjecion', {'fila': o.row});

  // --- Próximas acciones de cada contacto ---

  Future<({List<NextAction> pending, List<NextAction> done})> actions({SheetContact? contact}) async {
    final d = Map<String, dynamic>.from(await _call('acciones', {'sno': ?contact?.sno}) as Map);
    List<NextAction> list(Object? l) => [
          for (final x in (l as List? ?? const [])) NextAction.fromJson(Map<String, dynamic>.from(x as Map)),
        ];
    return (pending: list(d['pendientes']), done: list(d['hechas']));
  }

  /// Crea (sin id) o cambia una acción. La hora es 'HH:mm' o ''.
  Future<NextAction> saveAction({
    String id = '',
    SheetContact? contact,
    required String text,
    required DateTime date,
    String time = '',
  }) async {
    final d = Map<String, dynamic>.from(await _call('guardarAccion', {
      if (id.isNotEmpty) 'id': id,
      if (id.isEmpty && contact != null) 'sno': contact.sno,
      if (id.isEmpty && contact != null) 'fila': contact.row,
      'texto': text,
      'fecha': isoDate(date),
      'hora': time,
    }) as Map);
    return NextAction.fromJson(Map<String, dynamic>.from(d['accion'] as Map));
  }

  Future<void> completeAction(NextAction a, {bool done = true}) =>
      _call('hacerAccion', {'id': a.id, 'hecha': done, if (a.row > 0) 'fila': a.row});

  Future<void> deleteAction(NextAction a) => _call('borrarAccion', {'id': a.id});

  // --- Referidos, seguimiento de venta, testimonios, inventario, viaje, segmentos y socios quietos ---

  /// list: 'postventa' o 'referidos'; result: 'bien', 'mal', 'pedido' o 'listo'.
  Future<void> markClient(ClientNotice n, {required String list, String result = 'listo', String note = ''}) =>
      _call('marcarCliente', {
        'lista': list,
        'clave': n.key,
        'resultado': result,
        'producto': n.product,
        'nota': note,
        if (n.sno.isNotEmpty) 'sno': n.sno,
        if (n.sno.isNotEmpty) 'fila': n.row,
      });

  /// Agrega referidos de un contacto (o de un cliente sin ficha, por su nombre).
  Future<({List<SheetContact> added, List<String> errors})> addReferrals(
    List<PlanPerson> people, {
    String sno = '',
    int row = 0,
    String name = '',
  }) async {
    final d = Map<String, dynamic>.from(await _call('agregarReferidos', {
      'personas': [for (final p in people) {'nombre': p.name, 'telefono': p.phone}],
      if (sno.isNotEmpty) 'sno': sno,
      if (sno.isNotEmpty) 'fila': row,
      'nombre': name,
    }) as Map);
    return (
      added: [
        for (final c in (d['agregados'] as List? ?? const []))
          SheetContact.fromJson(Map<String, dynamic>.from(c as Map)),
      ],
      errors: [for (final e in (d['errores'] as List? ?? const [])) '$e'],
    );
  }

  Future<({List<ReferralRank> ranking, int total, int signedUp})> referrals() async {
    final d = Map<String, dynamic>.from(await _call('referidos') as Map);
    return (
      ranking: [
        for (final r in (d['ranking'] as List? ?? const []))
          ReferralRank.fromJson(Map<String, dynamic>.from(r as Map)),
      ],
      total: (d['total'] as num? ?? 0).toInt(),
      signedUp: (d['inscritos'] as num? ?? 0).toInt(),
    );
  }

  Future<List<Testimonial>> testimonials() async => [
        for (final t in (await _call('testimonios') as List? ?? const []))
          Testimonial.fromJson(Map<String, dynamic>.from(t as Map)),
      ];

  Future<String> saveTestimonial(Testimonial t) async {
    final d = await _call('guardarTestimonio', {
      if (t.id.isNotEmpty) 'id': t.id,
      'quien': t.who,
      'beneficio': t.benefit,
      'para': t.forWhom,
      'texto': t.text,
      'enlace': t.link,
    }) as Map;
    return '${d['id']}';
  }

  Future<void> deleteTestimonial(Testimonial t) => _call('borrarTestimonio', {'id': t.id});

  Future<({List<Testimonial> suggested, int total})> suggestTestimonials(SheetContact c) async {
    final d = Map<String, dynamic>.from(await _call('sugerirTestimonios', {'sno': c.sno, 'fila': c.row}) as Map);
    return (
      suggested: [
        for (final t in (d['sugeridos'] as List? ?? const []))
          Testimonial.fromJson(Map<String, dynamic>.from(t as Map)),
      ],
      total: (d['total'] as num? ?? 0).toInt(),
    );
  }

  Future<void> useTestimonial(Testimonial t, {SheetContact? contact}) => _call('usarTestimonio', {
        'id': t.id,
        if (contact != null) 'sno': contact.sno,
        if (contact != null) 'fila': contact.row,
      });

  Future<({List<StockItem> items, List<String> suggested})> inventory() async {
    final d = Map<String, dynamic>.from(await _call('inventario') as Map);
    return (
      items: [
        for (final i in (d['items'] as List? ?? const [])) StockItem.fromJson(Map<String, dynamic>.from(i as Map)),
      ],
      suggested: [for (final s in (d['sugeridos'] as List? ?? const [])) '$s'],
    );
  }

  Future<StockItem> adjustInventory(String product, {num? change, num? quantity, num? minimum}) async =>
      StockItem.fromJson(Map<String, dynamic>.from(await _call('ajustarInventario', {
        'producto': product,
        'cambio': ?change,
        'cantidad': ?quantity,
        'minimo': ?minimum,
      }) as Map));

  Future<void> deleteInventory(String product) => _call('borrarInventario', {'producto': product});

  Future<List<({String city, int total})>> cities() async => [
        for (final c in (await _call('ciudades') as List? ?? const []))
          (city: '${(c as Map)['ciudad']}', total: (c['total'] as num? ?? 0).toInt()),
      ];

  Future<({int total, List<SheetContact> contacts})> travel(String city) async {
    final d = Map<String, dynamic>.from(await _call('viaje', {'ciudad': city}) as Map);
    return (
      total: (d['total'] as num? ?? 0).toInt(),
      contacts: [
        for (final c in (d['contactos'] as List? ?? const []))
          SheetContact.fromJson(Map<String, dynamic>.from(c as Map)),
      ],
    );
  }

  Future<List<SegmentFunnel>> segments() async {
    final d = Map<String, dynamic>.from(await _call('segmentos') as Map);
    return [
      for (final s in (d['segmentos'] as List? ?? const []))
        SegmentFunnel.fromJson(Map<String, dynamic>.from(s as Map)),
    ];
  }

  Future<QuietPartners> quietPartners() async =>
      QuietPartners.fromJson(Map<String, dynamic>.from(await _call('sociosQuietos') as Map));

  Future<void> wroteToPartner(String id) => _call('escribiSocio', {'id': id});

  Future<({String message, bool gemini})> reactivationMessage(String id) async {
    final d = Map<String, dynamic>.from(await _call('mensajeReactivar', {'id': id}) as Map);
    return (message: '${d['mensaje'] ?? ''}', gemini: d['gemini'] == true);
  }

  Future<TodayData> today() async {
    // Primero lo que quedó sin enviar, para que "Hoy" ya lo cuente.
    if ((await OfflineQueue.load()).any((a) => !a.failed)) await sendPending();
    final data = await _call('hoy');
    unawaited(_remember(_lastTodayKey, data));
    final today = TodayData.fromJson(Map<String, dynamic>.from(data as Map));
    situations = today.situations;
    unawaited(SheetsNative.updateWidget(
      date: isoDate(today.today),
      pending: today.block.where((c) => !c.contactedOn(today.today)).length,
      followUps: today.followUps.where((c) => !c.contactedOn(today.today)).length,
      appointments: today.appointments.where((c) {
        final a = c.appointment;
        return a != null && isoDate(a) == isoDate(today.today);
      }).length,
    ));
    return today;
  }

  /// Gemini ordena una nota dictada: resultado, estado, nota y seguimiento.
  Future<NoteSuggestion> interpretNote(SheetContact c, String text,
          {required bool whatsapp}) async =>
      NoteSuggestion.fromJson(Map<String, dynamic>.from(await _call('interpretarNota', {
        'sno': c.sno,
        'fila': c.row,
        'texto': text,
        'canal': whatsapp ? 'whatsapp' : 'llamada',
      }) as Map));

  // --- Eventos ---

  static Map<String, String> _templates(Object? v) =>
      {for (final e in Map<String, dynamic>.from(v as Map? ?? const {}).entries) e.key: '${e.value}'};

  Future<({List<SheetEvent> events, Map<String, String> templates})> events() async {
    final d = Map<String, dynamic>.from(await _call('eventos') as Map);
    return (
      events: [
        for (final e in (d['eventos'] as List? ?? const []))
          SheetEvent.fromJson(Map<String, dynamic>.from(e as Map)),
      ],
      templates: _templates(d['plantillas']),
    );
  }

  Future<({SheetEvent event, List<EventGuest> guests, Map<String, String> templates})> event(
      String id) async {
    final d = Map<String, dynamic>.from(await _call('evento', {'id': id}) as Map);
    return (
      event: SheetEvent.fromJson(Map<String, dynamic>.from(d['evento'] as Map)),
      guests: [
        for (final g in (d['invitados'] as List? ?? const []))
          EventGuest.fromJson(Map<String, dynamic>.from(g as Map)),
      ],
      templates: _templates(d['plantillas']),
    );
  }

  Future<({SheetEvent event, bool inCalendar})> createEvent({
    required String name,
    required DateTime at,
    String place = '',
    String notes = '',
  }) async {
    String two(int n) => n.toString().padLeft(2, '0');
    final d = Map<String, dynamic>.from(await _call('crearEvento', {
      'nombre': name,
      'fecha': isoDate(at),
      'hora': '${two(at.hour)}:${two(at.minute)}',
      'lugar': place,
      'notas': notes,
    }) as Map);
    return (
      event: SheetEvent.fromJson(Map<String, dynamic>.from(d['evento'] as Map)),
      inCalendar: d['calendario'] == true,
    );
  }

  Future<int> invite(String eventId, List<SheetContact> contacts) async {
    final d = Map<String, dynamic>.from(await _call('invitar', {
      'id': eventId,
      'contactos': [for (final c in contacts) {'sno': c.sno, 'fila': c.row}],
    }) as Map);
    return (d['agregados'] as num?)?.toInt() ?? 0;
  }

  /// Invitado → Confirmó / Asistió / No asistió.
  Future<void> setGuestStatus(String eventId, EventGuest g, String status) =>
      _call('estadoInvitado', {
        'id': eventId,
        'sno': g.sno,
        'fila': g.contact?.row ?? 0,
        'estado': status,
      });

  // --- Contacto: cumpleaños, etiquetas, secuencia, resumen ---

  static SheetContact _contactResult(Object? d) =>
      SheetContact.fromJson(Map<String, dynamic>.from((d as Map)['contacto'] as Map));

  /// Cumpleaños 'dd/mm' ('' para borrarlo).
  Future<SheetContact> setBirthday(SheetContact c, String ddmm) async =>
      _contactResult(await _call('cumple', {'sno': c.sno, 'fila': c.row, 'cumple': ddmm}));

  Future<SheetContact> setTags(SheetContact c, List<String> tags) async =>
      _contactResult(await _call('etiquetar', {'sno': c.sno, 'fila': c.row, 'etiquetas': tags}));

  /// Etiquetas usadas en la hoja con cuántos contactos tiene cada una.
  Future<List<({String tag, int count})>> tags() async => [
        for (final t in (await _call('etiquetas') as List))
          (tag: '${(t as Map)['etiqueta']}', count: (t['contactos'] as num?)?.toInt() ?? 0),
      ];

  /// "Vio la presentación": empieza el seguimiento de los días 1, 3 y 7.
  Future<SheetContact> startSequence(SheetContact c) async =>
      _contactResult(await _call('iniciarSecuencia', {'sno': c.sno, 'fila': c.row}));

  /// Resumen de la persona en 3 líneas (Gemini).
  Future<String> personSummary(SheetContact c) async =>
      '${(await _call('resumenContacto', {'sno': c.sno, 'fila': c.row}) as Map)['texto'] ?? ''}';

  // --- Ventas y catálogo ---

  Future<SalesData> sales() async =>
      SalesData.fromJson(Map<String, dynamic>.from(await _call('ventas') as Map));

  Future<SheetContact?> addSale({
    required String type,
    required double value,
    SheetContact? contact,
    String product = '',
    String notes = '',
    DateTime? date,
    int units = 1,
    void Function(StockItem item)? onStock,
  }) async {
    final d = Map<String, dynamic>.from(await _call('registrarVenta', {
      'unidades': units,
      'tipo': type,
      'valor': value,
      if (contact != null) 'sno': contact.sno,
      if (contact != null) 'fila': contact.row,
      'producto': product,
      'notas': notes,
      if (date != null) 'fecha': isoDate(date),
    }) as Map);
    if (d['inventario'] is Map && onStock != null) {
      onStock(StockItem.fromJson(Map<String, dynamic>.from(d['inventario'] as Map)));
    }
    return d['contacto'] is Map
        ? SheetContact.fromJson(Map<String, dynamic>.from(d['contacto'] as Map))
        : null;
  }

  /// Cambia un ajuste de la pestaña "App Mi Red" (meta, rango…).
  Future<void> saveSetting(String name, Object value) =>
      _call('guardarAjuste', {'nombre': name, 'valor': value});

  Future<List<Product>> catalog() async => [
        for (final p in (await _call('catalogo') as List))
          Product.fromJson(Map<String, dynamic>.from(p as Map)),
      ];

  Future<List<Product>> saveProduct({
    int? row,
    required String name,
    required double price,
    String benefits = '',
    String photo = '',
    bool active = true,
  }) async => [
        for (final p in (await _call('guardarProducto', {
          'fila': ?row,
          'producto': name,
          'precio': price,
          'beneficios': benefits,
          'foto': photo,
          'activo': active,
        }) as List))
          Product.fromJson(Map<String, dynamic>.from(p as Map)),
      ];

  /// Copia de seguridad de la hoja en Google Drive ahora mismo.
  Future<({String date, String name})> backupNow() async {
    final d = Map<String, dynamic>.from(await _call('copiaSeguridad') as Map);
    return (date: '${d['fecha'] ?? ''}', name: '${d['nombre'] ?? ''}');
  }

  // --- Importar, rescatar, arranque, reporte y logros ---

  /// Sube contactos del celular a la hoja (en tandas de 500).
  Future<({int added, int repeated, int noNumber})> importContacts(
    List<Map<String, dynamic>> contacts, {
    void Function(int done, int total)? onProgress,
  }) async {
    var added = 0, repeated = 0, noNumber = 0;
    for (var i = 0; i < contacts.length; i += 500) {
      final part = contacts.sublist(i, i + 500 > contacts.length ? contacts.length : i + 500);
      final d = Map<String, dynamic>.from(await _call('importar', {'contactos': part}) as Map);
      added += (d['agregados'] as num? ?? 0).toInt();
      repeated += (d['repetidos'] as num? ?? 0).toInt();
      noNumber += (d['sinNumero'] as num? ?? 0).toInt();
      onProgress?.call(i + part.length, contacts.length);
    }
    return (added: added, repeated: repeated, noNumber: noNumber);
  }

  Future<List<SheetContact>> rescue() async => [
        for (final c in (await _call('rescatar') as List))
          SheetContact.fromJson(Map<String, dynamic>.from(c as Map)),
      ];

  Future<StatusIdea> statusIdea({bool another = false}) async => StatusIdea.fromJson(
      Map<String, dynamic>.from(await _call('ideaEstado', {if (another) 'otra': true}) as Map));

  static List<StartupPlan> _plans(Object? d) => [
        for (final x in (d as List? ?? const []))
          StartupPlan.fromJson(Map<String, dynamic>.from(x as Map)),
      ];

  Future<List<StartupPlan>> startup() async => _plans(await _call('arranque'));

  Future<List<StartupPlan>> startStartup(SheetContact c) async =>
      _plans((await _call('iniciarArranque', {'sno': c.sno, 'fila': c.row}) as Map)['plan']);

  Future<List<StartupPlan>> markStartup(String sno, int step, bool done) async =>
      _plans(await _call('marcarArranque', {'sno': sno, 'paso': step, 'hecho': done}));

  Future<MonthReport> monthReport(String month) async =>
      MonthReport.fromJson(Map<String, dynamic>.from(await _call('reporteMes', {'mes': month}) as Map));

  Future<AchievementsData> achievements() async =>
      AchievementsData.fromJson(Map<String, dynamic>.from(await _call('logros') as Map));

  // --- Video, termómetro, segunda oportunidad, preguntas, tablero y correo ---

  Future<List<SheetContact>> secondChance() async => [
        for (final c in (await _call('segundaOportunidad') as List))
          SheetContact.fromJson(Map<String, dynamic>.from(c as Map)),
      ];

  Future<ThermometerData> thermometer() async =>
      ThermometerData.fromJson(Map<String, dynamic>.from(await _call('termometro') as Map));

  /// Dirección que abre el video de [c] y avisa a la hoja cuando lo abre.
  Future<String> videoLink(SheetContact c, String url, {bool save = false}) async {
    final d = Map<String, dynamic>.from(await _call('enlaceVideo', {
      'sno': c.sno,
      'fila': c.row,
      'url': url,
      if (save) 'guardar': true,
    }) as Map);
    return videoUrlFor(connection.url, '${d['codigo']}');
  }

  static String videoUrlFor(String webAppUrl, String code) {
    final u = Uri.parse(webAppUrl);
    return u.replace(queryParameters: {...u.queryParameters, 'v': code}).toString();
  }

  /// Enlace guardado del video de presentación ('' si no hay).
  Future<String> savedVideoUrl() async =>
      '${(await _call('videos') as Map)['enlace'] ?? ''}';

  Future<AskResult> ask(String question) async =>
      AskResult.fromJson(Map<String, dynamic>.from(await _call('preguntar', {'pregunta': question}) as Map));

  Future<void> refreshDashboard() => _call('tablero');

  /// Envía ya el resumen semanal; devuelve el correo al que llegó.
  Future<String> sendWeeklySummary() async =>
      '${(await _call('resumenSemanal') as Map)['correo'] ?? ''}';

  // --- Limpieza ---

  Future<CleanupData> cleanup() async =>
      CleanupData.fromJson(Map<String, dynamic>.from(await _call('limpieza') as Map));

  /// Pone el +57 a los números elegidos, o a todos si [contacts] es null.
  Future<int> fixCountryCode([List<SheetContact>? contacts]) async {
    final d = Map<String, dynamic>.from(await _call('corregirFormato', {
      if (contacts == null) 'todos': true,
      if (contacts != null) 'contactos': [for (final c in contacts) {'sno': c.sno, 'fila': c.row}],
    }) as Map);
    return (d['corregidos'] as num?)?.toInt() ?? 0;
  }

  Future<SheetContact> changePhone(SheetContact c, String phone) async {
    final d = Map<String, dynamic>.from(
        await _call('cambiarTelefono', {'sno': c.sno, 'fila': c.row, 'telefono': phone}) as Map);
    return SheetContact.fromJson(Map<String, dynamic>.from(d['contacto'] as Map));
  }

  /// Une duplicados: [keep] se queda; los demás se borran (copia en Borrados).
  Future<void> mergeDuplicates(SheetContact keep, List<SheetContact> remove) =>
      _call('unirDuplicados', {
        'mantener': {'sno': keep.sno, 'fila': keep.row},
        'quitar': [for (final c in remove) {'sno': c.sno, 'fila': c.row}],
      });

  /// "Está bien así": 'd:' + número para duplicados, 'i:' + SNo para incompletos.
  Future<void> ignoreCleanup(String key) => _call('ignorarLimpieza', {'clave': key});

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
    final d = Map<String, dynamic>.from(await _callOrQueue('registrar', {
      'sno': c.sno,
      'fila': c.row,
      'canal': whatsapp ? 'whatsapp' : 'llamada',
      'resultado': result.code,
      'estado': ?status,
      if (note != null && note.trim().isNotEmpty) 'nota': note.trim(),
      if (nextDate != null) 'proximaFecha': isoDate(nextDate),
      if (nextStep != null && nextStep.trim().isNotEmpty) 'proximoPaso': nextStep.trim(),
    }, '${whatsapp ? 'WhatsApp' : 'Llamada'} a ${c.name}') as Map);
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
  Future<void> notInterested(SheetContact c) => _callOrQueue(
      'noInteresado', {'sno': c.sno, 'fila': c.row}, '${c.name}: no interesado');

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
    final d = Map<String, dynamic>.from(await _callOrQueue('agregar', {
      if (grade.isNotEmpty) 'calificacion': grade,
      if (action.isNotEmpty) 'marca': action,
      'nombre': name,
      'telefono': phone,
      'ciudad': city,
      if (segment.isNotEmpty) 'segmento': segment,
      'notas': notes,
      'alBloqueDeHoy': addToTodayBlock,
      'forzar': force,
    }, 'Nuevo contacto: $name') as Map);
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
