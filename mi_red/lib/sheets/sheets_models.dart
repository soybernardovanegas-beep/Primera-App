/// Datos que llegan del programa de la hoja (Apps Script) de Mi Red Sheets.
library;

DateTime? _date(Object? v) {
  final s = (v ?? '').toString();
  if (s.isEmpty) return null;
  return DateTime.tryParse(s);
}

int _int(Object? v) => v is num ? v.toInt() : int.tryParse('${v ?? ''}') ?? 0;

/// Un contacto de la pestaña "Contactos calificados".
class SheetContact {
  const SheetContact({
    required this.row,
    required this.sno,
    required this.name,
    required this.phone,
    required this.city,
    required this.segment,
    required this.grade,
    required this.priority,
    required this.status,
    required this.lastContact,
    required this.nextFollowUp,
    required this.notes,
    required this.block,
    required this.lastChannel,
    required this.calls,
    required this.whatsapps,
    required this.noAnswerCount,
    required this.noAnswerDates,
    required this.answeredOn,
    required this.wrongNumber,
    required this.nextStep,
    required this.message,
    this.action = '',
    this.signals = '',
    this.suggestedAction = '',
    this.appointment,
    this.firstName = '',
    this.suggestion = '',
    this.answersAtThisHour = false,
    this.birthday = '',
    this.tags = const [],
    this.sequenceStart,
    this.daysToBirthday,
    this.daysWithoutContact,
    this.temperature,
    this.appointmentConfirmed = false,
    this.referredBy = '',
  });

  factory SheetContact.fromJson(Map<String, dynamic> j) => SheetContact(
        row: _int(j['fila']),
        sno: '${j['sno'] ?? ''}',
        name: '${j['nombre'] ?? ''}',
        phone: '${j['telefono'] ?? ''}',
        city: '${j['ciudad'] ?? ''}',
        segment: '${j['segmento'] ?? ''}',
        grade: '${j['calificacion'] ?? ''}',
        priority: j['prioridad'] == null ? null : _int(j['prioridad']),
        status: '${j['estado'] ?? ''}',
        lastContact: _date(j['ultimoContacto']),
        nextFollowUp: _date(j['proximoSeguimiento']),
        notes: '${j['notas'] ?? ''}',
        block: _date(j['bloque']),
        lastChannel: '${j['ultimoCanal'] ?? ''}',
        calls: _int(j['llamadas']),
        whatsapps: _int(j['whatsapps']),
        noAnswerCount: _int(j['noContesto']),
        noAnswerDates: '${j['fechasSinRespuesta'] ?? ''}',
        answeredOn: _date(j['fechaContesto']),
        wrongNumber: j['numeroEquivocado'] == true,
        nextStep: '${j['proximoPaso'] ?? ''}',
        message: '${j['mensaje'] ?? ''}',
        action: '${j['accion'] ?? ''}',
        signals: '${j['senales'] ?? ''}',
        suggestedAction: '${j['siguienteAccion'] ?? ''}',
        appointment: _date(j['cita']),
        firstName: '${j['primerNombre'] ?? ''}',
        suggestion: '${j['sugerencia'] ?? ''}',
        answersAtThisHour: j['contestaAEstaHora'] == true,
        birthday: '${j['cumple'] ?? ''}',
        tags: [for (final t in (j['etiquetas'] is List ? j['etiquetas'] as List : const [])) '$t'],
        sequenceStart: _date(j['secuencia']),
        daysToBirthday: j['diasCumple'] == null ? null : _int(j['diasCumple']),
        daysWithoutContact: j['diasSinContacto'] == null ? null : _int(j['diasSinContacto']),
        temperature: j['temperatura'] == null ? null : _int(j['temperatura']),
        appointmentConfirmed: j['citaConfirmada'] == true,
        referredBy: '${j['referidoPor'] ?? ''}',
      );

  /// SNo de quien lo refirió ('' si nadie).
  final String referredBy;

  /// El prospecto confirmó la cita (solo en la lista de citas de Hoy).
  final bool appointmentConfirmed;

  /// Termómetro de cierre (0-100), cuando la hoja lo calcula.
  final int? temperature;

  /// Días sin contacto (solo en "Interesados por rescatar").
  final int? daysWithoutContact;

  /// Cumpleaños 'dd/mm' ('' si no se sabe).
  final String birthday;
  final List<String> tags;

  /// Día en que vio la presentación (seguimiento de días 1, 3 y 7), o null.
  final DateTime? sequenceStart;

  /// Días que faltan para el cumpleaños (solo en la lista de Hoy).
  final int? daysToBirthday;

  bool isBirthdayOn(DateTime d) =>
      birthday ==
      '${d.day.toString().padLeft(2, '0')}/${d.month.toString().padLeft(2, '0')}';

  /// Copia para mostrar mientras un registro espera conexión.
  SheetContact pendingSync(DateTime when) => SheetContact(
        row: row, sno: sno, name: name, phone: phone, city: city, segment: segment,
        grade: grade, priority: priority, status: status, lastContact: when,
        nextFollowUp: nextFollowUp, notes: notes, block: block, lastChannel: lastChannel,
        calls: calls, whatsapps: whatsapps, noAnswerCount: noAnswerCount,
        noAnswerDates: noAnswerDates, answeredOn: answeredOn, wrongNumber: wrongNumber,
        nextStep: 'Pendiente de enviar a la hoja (sin internet)', message: message,
        action: action, signals: signals, suggestedAction: suggestedAction,
        appointment: appointment, firstName: firstName, suggestion: suggestion,
        birthday: birthday, tags: tags, sequenceStart: sequenceStart,
      );

  final int row;
  final String sno;
  final String name;
  final String phone;
  final String city;
  final String segment;
  final String grade;
  final int? priority;
  final String status;
  final DateTime? lastContact;
  final DateTime? nextFollowUp;
  final String notes;
  final DateTime? block;
  final String lastChannel;
  final int calls;
  final int whatsapps;
  final int noAnswerCount;
  final String noAnswerDates;
  final DateTime? answeredOn;
  final bool wrongNumber;
  final String nextStep;

  /// Mensaje de WhatsApp de la pestaña "Mensajes" según su segmento.
  final String message;

  /// Acción marcada al calificar (columna P): "Llamada", "WhatsApp" o "".
  final String action;

  /// Señales detectadas y siguiente acción sugerida (columnas L y M); solo
  /// llegan en la lista para calificar.
  final String signals;
  final String suggestedAction;

  /// Cita agendada (fecha y hora), si tiene.
  final DateTime? appointment;
  final String firstName;

  /// Consejo de la hoja (p. ej. "3 llamadas sin respuesta: prueba por WhatsApp").
  final String suggestion;

  /// Ya contestó antes a esta hora del día.
  final bool answersAtThisHour;

  bool contactedOn(DateTime day) {
    final c = lastContact;
    return c != null && !DateTime(c.year, c.month, c.day).isBefore(day);
  }
}

/// Números del día que calcula la hoja.
class DayStats {
  const DayStats({
    required this.assigned,
    required this.contactedFromBlock,
    required this.carriedOver,
    required this.calls,
    required this.whatsapps,
    required this.answered,
    required this.noAnswer,
    required this.wrongNumbers,
    required this.interested,
  });

  factory DayStats.fromJson(Map<String, dynamic> j) => DayStats(
        assigned: _int(j['bloqueAsignado']),
        contactedFromBlock: _int(j['contactadosBloque']),
        carriedOver: _int(j['pasanAlSiguiente']),
        calls: _int(j['llamadas']),
        whatsapps: _int(j['whatsapps']),
        answered: _int(j['contestaron']),
        noAnswer: _int(j['noContestaron']),
        wrongNumbers: _int(j['equivocados']),
        interested: _int(j['interesados']),
      );

  final int assigned;
  final int contactedFromBlock;
  final int carriedOver;
  final int calls;
  final int whatsapps;
  final int answered;
  final int noAnswer;
  final int wrongNumbers;
  final int interested;
}

/// Lo que la app muestra en "Hoy".
class TodayData {
  const TodayData({
    required this.today,
    required this.blockSize,
    required this.block,
    required this.followUps,
    required this.stats,
    this.appointments = const [],
    this.situations = const {},
    this.bestHours,
    this.birthdays = const [],
    this.rescueCount = 0,
    this.startupDue = const [],
    this.secondChanceCount = 0,
    this.videosOpened = const [],
    this.partnerFollowUpsDue = 0,
    this.repurchases = const [],
    this.confirmTemplate = '',
    this.postSale = const [],
    this.askReferrals = const [],
    this.lowStock = const [],
    this.quietPartners = 0,
    this.actions = const [],
  });

  factory TodayData.fromJson(Map<String, dynamic> j) => TodayData(
        today: DateTime.parse('${j['hoy']}'),
        blockSize: _int(j['tamanoBloque']),
        block: [
          for (final c in (j['bloque'] as List? ?? const []))
            SheetContact.fromJson(Map<String, dynamic>.from(c as Map)),
        ],
        followUps: [
          for (final c in (j['seguimientos'] as List? ?? const []))
            SheetContact.fromJson(Map<String, dynamic>.from(c as Map)),
        ],
        stats: DayStats.fromJson(
            Map<String, dynamic>.from(j['estadisticas'] as Map? ?? const {})),
        appointments: [
          for (final c in (j['citas'] as List? ?? const []))
            SheetContact.fromJson(Map<String, dynamic>.from(c as Map)),
        ],
        situations: {
          for (final e in (j['mensajesSituacion'] as Map? ?? const {}).entries)
            '${e.key}': '${e.value}',
        },
        bestHours: j['mejorHorario'] is Map
            ? BestHours.fromJson(Map<String, dynamic>.from(j['mejorHorario'] as Map))
            : null,
        birthdays: [
          for (final c in (j['cumpleanos'] as List? ?? const []))
            SheetContact.fromJson(Map<String, dynamic>.from(c as Map)),
        ],
        rescueCount: _int(j['rescatar']),
        secondChanceCount: _int(j['segundaOportunidad']),
        partnerFollowUpsDue: _int(j['seguimientosSocios']),
        repurchases: [
          for (final x in (j['recompras'] as List? ?? const []))
            Repurchase.fromJson(Map<String, dynamic>.from(x as Map)),
        ],
        confirmTemplate: '${j['mensajeConfirmarCita'] ?? ''}',
        postSale: [
          for (final x in (j['postVenta'] as List? ?? const []))
            ClientNotice.fromJson(Map<String, dynamic>.from(x as Map)),
        ],
        askReferrals: [
          for (final x in (j['pedirReferidos'] as List? ?? const []))
            ClientNotice.fromJson(Map<String, dynamic>.from(x as Map)),
        ],
        lowStock: [
          for (final x in (j['inventarioBajo'] as List? ?? const []))
            StockItem.fromJson(Map<String, dynamic>.from(x as Map)),
        ],
        quietPartners: _int(j['sociosQuietos']),
        actions: [
          for (final x in (j['acciones'] as List? ?? const []))
            NextAction.fromJson(Map<String, dynamic>.from(x as Map)),
        ],
        videosOpened: [
          for (final x in (j['videos'] as List? ?? const []))
            VideoOpen.fromJson(Map<String, dynamic>.from(x as Map)),
        ],
        startupDue: [
          for (final x in (j['arranque'] as List? ?? const []))
            StartupDue.fromJson(Map<String, dynamic>.from(x as Map)),
        ],
      );

  /// Interesados sin contacto hace 14 días o más.
  final int rescueCount;

  /// No interesados hace 90 días o más.
  final int secondChanceCount;

  /// Quiénes abrieron tu video desde ayer.
  final List<VideoOpen> videosOpened;

  /// Seguimientos de tus socios que tocan hoy.
  final int partnerFollowUpsDue;

  /// Clientes a los que ya les toca volver a comprar.
  final List<Repurchase> repurchases;

  /// Plantilla del mensaje para confirmar una cita ({nombre}, {cuando}, {hora}).
  final String confirmTemplate;

  /// Clientes a los que hay que preguntarles cómo les fue (3 a 10 días después de comprar).
  final List<ClientNotice> postSale;

  /// Clientes e inscritos a los que ya se les pueden pedir referidos.
  final List<ClientNotice> askReferrals;

  /// Productos del inventario que se están acabando.
  final List<StockItem> lowStock;

  /// Socios quietos a los que aún no les has escrito.
  final int quietPartners;

  /// Próximas acciones de hoy y las atrasadas.
  final List<NextAction> actions;

  /// Citas que hay que confirmar: las de mañana y las de hoy que no han pasado.
  List<SheetContact> appointmentsToConfirm(DateTime now) {
    final day = DateTime(today.year, today.month, today.day);
    return appointments.where((c) {
      final at = c.appointment;
      if (at == null || c.appointmentConfirmed || !at.isAfter(now)) return false;
      final d = DateTime(at.year, at.month, at.day).difference(day).inDays;
      return d == 0 || d == 1;
    }).toList();
  }

  /// Pasos del plan de arranque que ya tocan.
  final List<StartupDue> startupDue;

  final List<SheetContact> appointments;

  /// Cumpleaños de hoy y de los próximos 7 días.
  final List<SheetContact> birthdays;

  /// Mensajes de WhatsApp por situación: {etiqueta: plantilla}.
  final Map<String, String> situations;
  final BestHours? bestHours;
  final DateTime today;
  final int blockSize;
  final List<SheetContact> block;
  final List<SheetContact> followUps;
  final DayStats stats;

  int get doneInBlock => block.where((c) => c.contactedOn(today)).length;
}

/// Una fila de la pestaña "Registro de contactos".
class ContactLogEntry {
  const ContactLogEntry({
    required this.date,
    required this.time,
    required this.channel,
    required this.result,
    required this.status,
    required this.note,
    required this.nextStep,
  });

  factory ContactLogEntry.fromJson(Map<String, dynamic> j) => ContactLogEntry(
        date: _date(j['fecha']),
        time: '${j['hora'] ?? ''}',
        channel: '${j['canal'] ?? ''}',
        result: '${j['resultado'] ?? ''}',
        status: '${j['estado'] ?? ''}',
        note: '${j['nota'] ?? ''}',
        nextStep: '${j['proximoPaso'] ?? ''}',
      );

  final DateTime? date;
  final String time;
  final String channel;
  final String result;
  final String status;
  final String note;
  final String nextStep;
}

/// Una fila de la pestaña "Registro diario IA".
class DailyLog {
  const DailyLog({required this.date, required this.stats, required this.summary});

  factory DailyLog.fromJson(Map<String, dynamic> j) => DailyLog(
        date: DateTime.parse('${j['fecha']}'),
        stats: DayStats.fromJson(j),
        summary: '${j['resumen'] ?? ''}',
      );

  final DateTime date;
  final DayStats stats;
  final String summary;
}

/// Resultado de una llamada o un WhatsApp, como lo entiende la hoja.
enum ContactResult {
  noAnswer('no_contesto'),
  answered('contesto'),
  sent('enviado'),
  replied('respondio'),
  wrongNumber('numero_equivocado');

  const ContactResult(this.code);

  final String code;
}

/// Estados que se pueden elegir cuando la persona contestó o respondió.
const answeredStatuses = [
  'Respondió',
  'Interesado',
  'Agendado',
  'No interesado',
  'Inscrito',
];

/// Datos generales de la hoja conectada.
class SheetInfo {
  const SheetInfo({
    required this.name,
    required this.blockSize,
    required this.hasGemini,
    required this.segments,
    this.lastBackup,
  });

  factory SheetInfo.fromJson(Map<String, dynamic> j) => SheetInfo(
        name: '${j['hoja'] ?? ''}',
        blockSize: _int(j['tamanoBloque']),
        hasGemini: j['gemini'] == true,
        segments: [for (final s in (j['segmentos'] as List? ?? const [])) '$s'],
        lastBackup: _date(j['ultimaCopia']),
      );

  /// Última copia de seguridad en Drive (null si nunca).
  final DateTime? lastBackup;

  final String name;
  final int blockSize;
  final bool hasGemini;
  final List<String> segments;
}

/// La franja de 2 horas en que más contestan las llamadas.
class BestHours {
  const BestHours({required this.from, required this.to, required this.rate, required this.calls});

  factory BestHours.fromJson(Map<String, dynamic> j) => BestHours(
        from: _int(j['desde']),
        to: _int(j['hasta']),
        rate: (j['tasa'] as num?)?.toDouble() ?? 0,
        calls: _int(j['llamadas']),
      );

  final int from;
  final int to;
  final double rate;
  final int calls;

  static String hourLabel(int h) {
    final h12 = h % 12 == 0 ? 12 : h % 12;
    return '$h12';
  }

  static String period(int h) => h < 12 ? 'a. m.' : 'p. m.';

  /// "6 a 8 p. m." o "11 a. m. a 1 p. m.".
  String get label => period(from) == period(to % 24)
      ? '${hourLabel(from)} a ${hourLabel(to)} ${period(from)}'
      : '${hourLabel(from)} ${period(from)} a ${hourLabel(to)} ${period(to % 24)}';
}

/// Una etapa del embudo y cuántos llegaron a ella.
class FunnelStage {
  const FunnelStage(this.name, this.count);

  final String name;
  final int count;
}

/// Lo que muestra la pantalla Avance.
class ProgressData {
  const ProgressData({
    required this.pending,
    required this.stages,
    required this.calls,
    required this.answered,
    required this.interestedByCall,
    required this.whatsapps,
    required this.replied,
    required this.interestedByWhatsapp,
    required this.callsByHour,
    required this.bestHours,
    required this.days,
  });

  factory ProgressData.fromJson(Map<String, dynamic> j) {
    final funnel = Map<String, dynamic>.from(j['embudo'] as Map? ?? const {});
    final conv = Map<String, dynamic>.from(j['conversion'] as Map? ?? const {});
    final hours = Map<String, dynamic>.from(j['horario'] as Map? ?? const {});
    return ProgressData(
      pending: _int(funnel['pendientes']),
      stages: [
        for (final e in (funnel['etapas'] as List? ?? const []))
          FunnelStage('${(e as Map)['etapa']}', _int(e['contactos'])),
      ],
      calls: _int(conv['llamadas']),
      answered: _int(conv['contestaron']),
      interestedByCall: _int(conv['interesadosLlamada']),
      whatsapps: _int(conv['whatsapps']),
      replied: _int(conv['respondieron']),
      interestedByWhatsapp: _int(conv['interesadosWhatsapp']),
      callsByHour: [
        for (final e in (hours['porHora'] as List? ?? const []))
          (hour: _int((e as Map)['hora']), calls: _int(e['llamadas']), answered: _int(e['contestaron'])),
      ],
      bestHours: hours['mejor'] is Map
          ? BestHours.fromJson(Map<String, dynamic>.from(hours['mejor'] as Map))
          : null,
      days: [
        for (final e in (j['dias'] as List? ?? const []))
          DayCount(
            DateTime.parse('${(e as Map)['fecha']}'),
            _int(e['contactos']),
            _int(e['conversaciones']),
          ),
      ],
    );
  }

  final int pending;
  final List<FunnelStage> stages;
  final int calls;
  final int answered;
  final int interestedByCall;
  final int whatsapps;
  final int replied;
  final int interestedByWhatsapp;
  final List<({int hour, int calls, int answered})> callsByHour;
  final BestHours? bestHours;

  /// De hoy hacia atrás.
  final List<DayCount> days;
}

/// Contactos y conversaciones de un día.
class DayCount {
  const DayCount(this.date, this.contacts, this.conversations);

  final DateTime? date;
  final int contacts;
  final int conversations;
}

/// Metas diarias (se guardan en el teléfono).
class DailyGoals {
  const DailyGoals({this.contacts = 25, this.conversations = 5});

  final int contacts;
  final int conversations;

  bool metBy(int contacts, int conversations) =>
      contacts >= this.contacts && conversations >= this.conversations;

  /// Días seguidos cumpliendo la meta. Si hoy aún no se cumple, cuenta
  /// desde ayer (el día no ha terminado).
  int streak(List<DayCount> days) {
    var i = 0;
    if (days.isNotEmpty && !metBy(days.first.contacts, days.first.conversations)) i = 1;
    var n = 0;
    for (; i < days.length; i++) {
      if (!metBy(days[i].contacts, days[i].conversations)) break;
      n++;
    }
    return n;
  }
}

/// Lo que sugiere Gemini al calificar.
class QualifySuggestion {
  const QualifySuggestion({
    required this.grade,
    required this.whatsapp,
    required this.message,
    required this.reason,
  });

  factory QualifySuggestion.fromJson(Map<String, dynamic> j) => QualifySuggestion(
        grade: '${j['calificacion'] ?? ''}',
        whatsapp: j['canal'] == 'WhatsApp',
        message: '${j['mensaje'] ?? ''}',
        reason: '${j['razon'] ?? ''}',
      );

  final String grade;
  final bool whatsapp;
  final String message;
  final String reason;
}

/// Lo que Gemini sacó de una nota dictada (lo vacío no se cambia).
class NoteSuggestion {
  const NoteSuggestion({
    required this.result,
    required this.status,
    required this.note,
    required this.nextDate,
    required this.nextStep,
    this.appointment,
  });

  factory NoteSuggestion.fromJson(Map<String, dynamic> j) => NoteSuggestion(
        appointment: _date(j['cita']),
        result: ContactResult.values
            .where((r) => r.code == '${j['resultado'] ?? ''}')
            .firstOrNull,
        status: '${j['estado'] ?? ''}',
        note: '${j['nota'] ?? ''}',
        nextDate: _date(j['proximaFecha']),
        nextStep: '${j['proximoPaso'] ?? ''}',
      );

  final ContactResult? result;
  final String status;
  final String note;
  final DateTime? nextDate;
  final String nextStep;

  /// Cita con día y hora si quedaron en verse.
  final DateTime? appointment;
}

const guestStatuses = ['Invitado', 'Confirmó', 'Asistió', 'No asistió'];

/// Un evento o presentación (pestaña Eventos).
class SheetEvent {
  const SheetEvent({
    required this.id,
    required this.name,
    required this.at,
    required this.place,
    required this.notes,
    required this.counts,
  });

  factory SheetEvent.fromJson(Map<String, dynamic> j) {
    final c = Map<String, dynamic>.from(j['cuenta'] as Map? ?? const {});
    return SheetEvent(
      id: '${j['id'] ?? ''}',
      name: '${j['nombre'] ?? ''}',
      at: _date(j['fecha']),
      place: '${j['lugar'] ?? ''}',
      notes: '${j['notas'] ?? ''}',
      counts: {for (final s in ['total', ...guestStatuses]) s: _int(c[s])},
    );
  }

  final String id;
  final String name;
  final DateTime? at;
  final String place;
  final String notes;

  /// Invitados por estado, más 'total'.
  final Map<String, int> counts;

  bool get isPast {
    final a = at;
    if (a == null) return false;
    final now = DateTime.now();
    return DateTime(a.year, a.month, a.day).isBefore(DateTime(now.year, now.month, now.day));
  }
}

class EventGuest {
  const EventGuest({
    required this.sno,
    required this.name,
    required this.phone,
    required this.status,
    required this.contact,
  });

  factory EventGuest.fromJson(Map<String, dynamic> j) => EventGuest(
        sno: '${j['sno'] ?? ''}',
        name: '${j['nombre'] ?? ''}',
        phone: '${j['telefono'] ?? ''}',
        status: '${j['estado'] ?? 'Invitado'}',
        contact: j['contacto'] is Map
            ? SheetContact.fromJson(Map<String, dynamic>.from(j['contacto'] as Map))
            : null,
      );

  final String sno;
  final String name;
  final String phone;
  final String status;

  /// El contacto en la hoja (null si ya no existe).
  final SheetContact? contact;
}

/// Lo que encontró la limpieza de la hoja.
class CleanupData {
  const CleanupData({
    required this.totals,
    required this.duplicates,
    required this.incomplete,
    required this.noCountryCode,
    required this.noName,
  });

  factory CleanupData.fromJson(Map<String, dynamic> j) {
    List<SheetContact> list(Object? v) => [
          for (final c in (v as List? ?? const []))
            SheetContact.fromJson(Map<String, dynamic>.from(c as Map)),
        ];
    final t = Map<String, dynamic>.from(j['total'] as Map? ?? const {});
    return CleanupData(
      totals: {for (final e in t.entries) e.key: _int(e.value)},
      duplicates: [
        for (final g in (j['duplicados'] as List? ?? const []))
          (
            key: '${(g as Map)['clave']}',
            contacts: list(g['contactos']),
          ),
      ],
      incomplete: list(j['incompletos']),
      noCountryCode: [
        for (final c in (j['sinFormato'] as List? ?? const []))
          (
            contact: SheetContact.fromJson(Map<String, dynamic>.from(c as Map)),
            fixed: '${c['corregido'] ?? ''}',
          ),
      ],
      noName: list(j['sinNombre']),
    );
  }

  final Map<String, int> totals;
  final List<({String key, List<SheetContact> contacts})> duplicates;
  final List<SheetContact> incomplete;
  final List<({SheetContact contact, String fixed})> noCountryCode;
  final List<SheetContact> noName;
}


double _num(Object? v) => v is num ? v.toDouble() : double.tryParse('${v ?? ''}') ?? 0;

const saleTypes = ['Venta', 'Inscripción', 'Comisión'];

class Sale {
  const Sale({
    required this.date,
    required this.type,
    required this.name,
    required this.product,
    required this.value,
    required this.notes,
  });

  factory Sale.fromJson(Map<String, dynamic> j) => Sale(
        date: _date(j['fecha']),
        type: '${j['tipo'] ?? ''}',
        name: '${j['nombre'] ?? ''}',
        product: '${j['producto'] ?? ''}',
        value: _num(j['valor']),
        notes: '${j['notas'] ?? ''}',
      );

  final DateTime? date;
  final String type;
  final String name;
  final String product;
  final double value;
  final String notes;
}

class MonthSales {
  const MonthSales({
    required this.month,
    required this.sales,
    required this.commissions,
    required this.signups,
    required this.salesCount,
  });

  factory MonthSales.fromJson(Map<String, dynamic> j) => MonthSales(
        month: '${j['mes'] ?? ''}',
        sales: _num(j['ventas']),
        commissions: _num(j['comisiones']),
        signups: _int(j['inscripciones']),
        salesCount: _int(j['numeroVentas']),
      );

  /// 'aaaa-mm'.
  final String month;
  final double sales;
  final double commissions;
  final int signups;
  final int salesCount;

  double get income => sales + commissions;
}

/// Ingresos del mes, meta y siguiente rango (pestaña Ventas y "App Mi Red").
class SalesData {
  const SalesData({
    required this.current,
    required this.months,
    required this.goal,
    required this.nextRank,
    required this.rankVolume,
    required this.recent,
  });

  factory SalesData.fromJson(Map<String, dynamic> j) {
    final rango = Map<String, dynamic>.from(j['rango'] as Map? ?? const {});
    return SalesData(
      current: MonthSales.fromJson(Map<String, dynamic>.from(j['resumen'] as Map? ?? const {})),
      months: [
        for (final m in (j['meses'] as List? ?? const []))
          MonthSales.fromJson(Map<String, dynamic>.from(m as Map)),
      ],
      goal: _num(j['meta']),
      nextRank: '${rango['nombre'] ?? ''}',
      rankVolume: _num(rango['volumen']),
      recent: [
        for (final v in (j['recientes'] as List? ?? const []))
          Sale.fromJson(Map<String, dynamic>.from(v as Map)),
      ],
    );
  }

  final MonthSales current;
  final List<MonthSales> months;
  final double goal;
  final String nextRank;

  /// Volumen de ventas del mes para el siguiente rango (0 = no definido).
  final double rankVolume;
  final List<Sale> recent;
}

/// Un producto del catálogo (pestaña Catálogo).
class Product {
  const Product({
    required this.row,
    required this.name,
    required this.price,
    required this.benefits,
    required this.photo,
    required this.active,
  });

  factory Product.fromJson(Map<String, dynamic> j) => Product(
        row: _int(j['fila']),
        name: '${j['producto'] ?? ''}',
        price: _num(j['precio']),
        benefits: '${j['beneficios'] ?? ''}',
        photo: '${j['foto'] ?? ''}',
        active: j['activo'] != false,
      );

  final int row;
  final String name;
  final double price;
  final String benefits;
  final String photo;
  final bool active;
}

/// Plan de la semana (lunes a domingo) a partir de la meta diaria.
class WeekPlan {
  const WeekPlan({
    required this.days,
    required this.weeklyGoal,
    required this.done,
    required this.perDayFromToday,
    required this.behindBy,
  });

  /// [workDays] = días de trabajo por semana desde el lunes (6 = lunes a sábado).
  factory WeekPlan.build({
    required DateTime today,
    required int dailyGoal,
    required Map<String, int> doneByDay,
    int workDays = 6,
  }) {
    final t = DateTime(today.year, today.month, today.day);
    final monday = t.subtract(Duration(days: t.weekday - 1));
    final dates = [for (var i = 0; i < 7; i++) monday.add(Duration(days: i))];
    String key(DateTime d) =>
        '${d.year}-${d.month.toString().padLeft(2, '0')}-${d.day.toString().padLeft(2, '0')}';
    final weekly = dailyGoal * workDays;
    final doneBefore = dates.where((d) => d.isBefore(t)).fold<int>(0, (s, d) => s + (doneByDay[key(d)] ?? 0));
    final doneToday = doneByDay[key(t)] ?? 0;
    final workLeft = dates.where((d) => !d.isBefore(t) && d.weekday <= workDays).length;
    final remaining = (weekly - doneBefore).clamp(0, weekly);
    final perDay = workLeft == 0 ? 0 : (remaining / workLeft).ceil();
    final expectedBefore = dates.where((d) => d.isBefore(t) && d.weekday <= workDays).length * dailyGoal;
    return WeekPlan(
      days: [
        for (final d in dates)
          (
            date: d,
            done: doneByDay[key(d)] ?? 0,
            target: d.weekday > workDays
                ? 0
                : d.isBefore(t)
                    ? dailyGoal
                    : perDay,
            past: d.isBefore(t),
            isToday: d == t,
          ),
      ],
      weeklyGoal: weekly,
      done: doneBefore + doneToday,
      perDayFromToday: perDay,
      behindBy: (expectedBefore - doneBefore).clamp(0, weekly),
    );
  }

  final List<({DateTime date, int done, int target, bool past, bool isToday})> days;
  final int weeklyGoal;
  final int done;

  /// Contactos por día que tocan desde hoy para cumplir la semana.
  final int perDayFromToday;

  /// Cuántos contactos faltaron en los días ya pasados.
  final int behindBy;
}

// --- Rescatar, arranque, reporte y logros ---

/// Paso de arranque que ya toca (para Hoy).
class StartupDue {
  const StartupDue({required this.sno, required this.name, required this.step, required this.delay});

  factory StartupDue.fromJson(Map<String, dynamic> j) => StartupDue(
        sno: '${j['sno'] ?? ''}',
        name: '${j['nombre'] ?? ''}',
        step: '${j['paso'] ?? ''}',
        delay: _int(j['atraso']),
      );

  final String sno;
  final String name;
  final String step;
  final int delay;
}

class StartupStep {
  const StartupStep({required this.name, required this.due, this.done});

  factory StartupStep.fromJson(Map<String, dynamic> j) => StartupStep(
        name: '${j['nombre'] ?? ''}',
        due: _date(j['vence']) ?? DateTime.now(),
        done: _date(j['hecho']),
      );

  final String name;
  final DateTime due;
  final DateTime? done;
}

/// Plan de 30 días de un inscrito.
class StartupPlan {
  const StartupPlan({
    required this.sno,
    required this.name,
    required this.start,
    required this.steps,
    this.nextName,
    this.delay = 0,
    this.overdue = false,
  });

  factory StartupPlan.fromJson(Map<String, dynamic> j) {
    final next = j['siguiente'] is Map ? Map<String, dynamic>.from(j['siguiente'] as Map) : null;
    return StartupPlan(
      sno: '${j['sno'] ?? ''}',
      name: '${j['nombre'] ?? ''}',
      start: _date(j['inicio']) ?? DateTime.now(),
      steps: [
        for (final s in (j['pasos'] as List? ?? const []))
          StartupStep.fromJson(Map<String, dynamic>.from(s as Map)),
      ],
      nextName: next == null ? null : '${next['nombre']}',
      delay: next == null ? 0 : _int(next['atraso']),
      overdue: j['vencido'] == true,
    );
  }

  final String sno;
  final String name;
  final DateTime start;
  final List<StartupStep> steps;
  final String? nextName;
  final int delay;
  final bool overdue;

  int get doneCount => steps.where((s) => s.done != null).length;
  bool get complete => steps.isNotEmpty && doneCount == steps.length;
}

/// Números de un periodo (mes, semana o todo).
class PeriodNumbers {
  const PeriodNumbers({
    this.from,
    this.to,
    this.contacts = 0,
    this.calls = 0,
    this.whatsapps = 0,
    this.conversations = 0,
    this.interested = 0,
    this.appointments = 0,
    this.presentations = 0,
    this.enrolled = 0,
    this.salesCount = 0,
    this.sales = 0,
    this.commissions = 0,
    this.activeDays = 0,
  });

  factory PeriodNumbers.fromJson(Map<String, dynamic> j) => PeriodNumbers(
        from: _date(j['desde']),
        to: _date(j['hasta']),
        contacts: _int(j['contactos']),
        calls: _int(j['llamadas']),
        whatsapps: _int(j['whatsapps']),
        conversations: _int(j['conversaciones']),
        interested: _int(j['interesados']),
        appointments: _int(j['citas']),
        presentations: _int(j['presentaciones']),
        enrolled: _int(j['inscritos']),
        salesCount: _int(j['numeroVentas']),
        sales: _num(j['ventas']),
        commissions: _num(j['comisiones']),
        activeDays: _int(j['diasActivos']),
      );

  final DateTime? from;
  final DateTime? to;
  final int contacts;
  final int calls;
  final int whatsapps;
  final int conversations;
  final int interested;
  final int appointments;
  final int presentations;
  final int enrolled;
  final int salesCount;
  final double sales;
  final double commissions;
  final int activeDays;

  double get income => sales + commissions;
}

class MonthReport {
  const MonthReport({required this.month, required this.sheetName, required this.current, required this.previous});

  factory MonthReport.fromJson(Map<String, dynamic> j) => MonthReport(
        month: '${j['mes'] ?? ''}',
        sheetName: '${j['hoja'] ?? ''}',
        current: PeriodNumbers.fromJson(Map<String, dynamic>.from(j['actual'] as Map? ?? const {})),
        previous: PeriodNumbers.fromJson(Map<String, dynamic>.from(j['anterior'] as Map? ?? const {})),
      );

  /// 'aaaa-mm'.
  final String month;
  final String sheetName;
  final PeriodNumbers current;
  final PeriodNumbers previous;
}

class AchievementsData {
  const AchievementsData({required this.total, required this.week, required this.month, required this.days});

  factory AchievementsData.fromJson(Map<String, dynamic> j) {
    PeriodNumbers p(String k) => PeriodNumbers.fromJson(Map<String, dynamic>.from(j[k] as Map? ?? const {}));
    return AchievementsData(
      total: p('total'),
      week: p('semana'),
      month: p('mes'),
      days: [
        for (final d in (j['dias'] as List? ?? const []))
          DayCount(_date((d as Map)['fecha']), _int(d['contactos']), _int(d['conversaciones'])),
      ],
    );
  }

  final PeriodNumbers total;
  final PeriodNumbers week;
  final PeriodNumbers month;

  /// De hoy hacia atrás.
  final List<DayCount> days;
}

class StatusIdea {
  const StatusIdea({required this.topic, required this.text});

  factory StatusIdea.fromJson(Map<String, dynamic> j) =>
      StatusIdea(topic: '${j['tema'] ?? ''}', text: '${j['texto'] ?? ''}');

  final String topic;
  final String text;
}

// --- Video, termómetro y preguntas ---

/// Alguien abrió el video que le enviaste.
class VideoOpen {
  const VideoOpen({required this.sno, required this.name, this.when, this.times = 0});

  factory VideoOpen.fromJson(Map<String, dynamic> j) => VideoOpen(
        sno: '${j['sno'] ?? ''}',
        name: '${j['nombre'] ?? ''}',
        when: _date('${j['cuando'] ?? j['ultima'] ?? ''}'.replaceFirst(' ', 'T')),
        times: _int(j['veces']),
      );

  final String sno;
  final String name;
  final DateTime? when;
  final int times;
}

/// Nivel del termómetro: caliente (60+), tibio (30+) o frío.
String temperatureLevel(int t) => t >= 60 ? 'caliente' : t >= 30 ? 'tibio' : 'frío';

String temperatureEmoji(int t) => t >= 60 ? '🔥' : t >= 30 ? '🌤' : '❄️';

class ThermometerData {
  const ThermometerData({required this.hot, required this.warm, required this.cold, required this.contacts});

  factory ThermometerData.fromJson(Map<String, dynamic> j) {
    final c = Map<String, dynamic>.from(j['cuenta'] as Map? ?? const {});
    return ThermometerData(
      hot: _int(c['caliente']),
      warm: _int(c['tibio']),
      cold: _int(c['frío']),
      contacts: [
        for (final x in (j['contactos'] as List? ?? const []))
          SheetContact.fromJson(Map<String, dynamic>.from(x as Map)),
      ],
    );
  }

  final int hot;
  final int warm;
  final int cold;
  final List<SheetContact> contacts;
}

class AskResult {
  const AskResult({required this.explanation, required this.total, required this.records, required this.byRecords, required this.contacts});

  factory AskResult.fromJson(Map<String, dynamic> j) => AskResult(
        explanation: '${j['explicacion'] ?? ''}',
        total: _int(j['total']),
        records: _int(j['registros']),
        byRecords: j['fuente'] == 'registros',
        contacts: [
          for (final x in (j['contactos'] as List? ?? const []))
            SheetContact.fromJson(Map<String, dynamic>.from(x as Map)),
        ],
      );

  final String explanation;
  final int total;
  final int records;
  final bool byRecords;
  final List<SheetContact> contacts;
}

// --- Socios -----------------------------------------------------------------


/// Producción de un periodo: puntos, ventas en pesos, unidades e inscripciones.
class PartnerProduction {
  const PartnerProduction({this.points = 0, this.sales = 0, this.units = 0, this.signups = 0, this.records = 0, this.month = ''});

  factory PartnerProduction.fromJson(Map<String, dynamic> j) => PartnerProduction(
        points: _num(j['puntos']),
        sales: _num(j['ventas']),
        units: _num(j['unidades']),
        signups: _num(j['inscripciones']),
        records: _int(j['registros']),
        month: '${j['mes'] ?? ''}',
      );

  final num points;
  final num sales;
  final num units;
  final num signups;
  final int records;

  /// 'aaaa-mm' cuando es la producción de un mes de la lista.
  final String month;
}

PartnerProduction _prod(Object? v) =>
    v is Map ? PartnerProduction.fromJson(Map<String, dynamic>.from(v)) : const PartnerProduction();

class PartnerSummary {
  const PartnerSummary({
    this.followUps = 0,
    this.active = 0,
    this.dueToday = 0,
    this.interested = 0,
    this.signedUp = 0,
    this.month = const PartnerProduction(),
    this.previousMonth = const PartnerProduction(),
    this.goalPercent,
    this.lastActivity,
    this.daysIdle,
    this.team = 0,
    this.teamTotal = 0,
    this.groupMonth = const PartnerProduction(),
  });

  factory PartnerSummary.fromJson(Map<String, dynamic> j) => PartnerSummary(
        followUps: _int(j['seguimientos']),
        active: _int(j['activos']),
        dueToday: _int(j['paraHoy']),
        interested: _int(j['interesados']),
        signedUp: _int(j['inscritos']),
        month: _prod(j['mes']),
        previousMonth: _prod(j['mesAnterior']),
        goalPercent: j['avanceMeta'] == null ? null : _int(j['avanceMeta']),
        lastActivity: _date(j['ultimaActividad']),
        daysIdle: j['diasSinActividad'] == null ? null : _int(j['diasSinActividad']),
        team: _int(j['equipo']),
        teamTotal: _int(j['equipoTotal']),
        groupMonth: _prod(j['mesGrupo']),
      );

  final int followUps;
  final int active;
  final int dueToday;
  final int interested;
  final int signedUp;
  final PartnerProduction month;
  final PartnerProduction previousMonth;
  final int? goalPercent;
  final DateTime? lastActivity;
  final int? daysIdle;

  /// Socios directos de este socio y todo su equipo hacia abajo.
  final int team;
  final int teamTotal;

  /// Producción del mes del socio más todo su equipo.
  final PartnerProduction groupMonth;
}

/// Un socio con el que trabajas directamente.
class Partner {
  const Partner({
    required this.id,
    required this.name,
    this.phone = '',
    this.start,
    this.rank = '',
    this.goal = 0,
    this.notes = '',
    this.active = true,
    this.summary = const PartnerSummary(),
    this.sponsorId = '',
    this.sponsorName = '',
  });

  factory Partner.fromJson(Map<String, dynamic> j) => Partner(
        id: '${j['id']}',
        name: '${j['nombre'] ?? ''}',
        phone: '${j['telefono'] ?? ''}',
        start: _date(j['inicio']),
        rank: '${j['rango'] ?? ''}',
        goal: _num(j['meta']),
        notes: '${j['notas'] ?? ''}',
        active: j['activo'] != false,
        sponsorId: '${j['socioDe'] ?? ''}',
        sponsorName: '${j['socioDeNombre'] ?? ''}',
        summary: j['resumen'] is Map
            ? PartnerSummary.fromJson(Map<String, dynamic>.from(j['resumen'] as Map))
            : const PartnerSummary(),
      );

  final String id;
  final String name;
  final String phone;
  final DateTime? start;
  final String rank;
  final num goal;
  final String notes;
  final bool active;
  final PartnerSummary summary;

  /// Socio que lo patrocina ('' si es socio directo tuyo).
  final String sponsorId;
  final String sponsorName;

  bool get direct => sponsorId.isEmpty;
}

class PartnersOverview {
  const PartnersOverview({
    required this.partners,
    this.month = const PartnerProduction(),
    this.previousMonth = const PartnerProduction(),
    this.dueToday = 0,
    this.active = 0,
  });

  factory PartnersOverview.fromJson(Map<String, dynamic> j) {
    final t = Map<String, dynamic>.from(j['totales'] as Map? ?? const {});
    return PartnersOverview(
      partners: [
        for (final p in (j['socios'] as List? ?? const [])) Partner.fromJson(Map<String, dynamic>.from(p as Map)),
      ],
      month: _prod(t['mes']),
      previousMonth: _prod(t['mesAnterior']),
      dueToday: _int(t['paraHoy']),
      active: _int(t['activos']),
    );
  }

  final List<Partner> partners;
  final PartnerProduction month;
  final PartnerProduction previousMonth;
  final int dueToday;
  final int active;
}

const partnerFollowUpStatuses = ['Presentado', 'En seguimiento', 'Interesado', 'Inscrito', 'No interesado'];
const partnerProductionTypes = ['Puntos', 'Venta', 'Inscripción'];

/// Un prospecto que está trabajando un socio.
class PartnerFollowUp {
  const PartnerFollowUp({
    required this.id,
    required this.partnerId,
    required this.name,
    this.partner = '',
    this.phone = '',
    this.presentation,
    this.status = 'En seguimiento',
    this.nextStep = '',
    this.next,
    this.notes = '',
    this.updated,
  });

  factory PartnerFollowUp.fromJson(Map<String, dynamic> j) => PartnerFollowUp(
        id: '${j['id']}',
        partnerId: '${j['socioId'] ?? ''}',
        partner: '${j['socio'] ?? ''}',
        name: '${j['nombre'] ?? ''}',
        phone: '${j['telefono'] ?? ''}',
        presentation: _date(j['presentacion']),
        status: '${j['estado'] ?? 'En seguimiento'}',
        nextStep: '${j['proximoPaso'] ?? ''}',
        next: _date(j['proximo']),
        notes: '${j['notas'] ?? ''}',
        updated: _date(j['actualizado']),
      );

  final String id;
  final String partnerId;
  final String partner;
  final String name;
  final String phone;
  final DateTime? presentation;
  final String status;
  final String nextStep;
  final DateTime? next;
  final String notes;
  final DateTime? updated;

  bool get closed => status == 'Inscrito' || status == 'No interesado';

  bool dueOn(DateTime today) {
    final n = next;
    return !closed && n != null && !DateTime(n.year, n.month, n.day).isAfter(DateTime(today.year, today.month, today.day));
  }
}

class PartnerProductionEntry {
  const PartnerProductionEntry({required this.date, required this.type, this.quantity = 0, this.value = 0, this.notes = ''});

  factory PartnerProductionEntry.fromJson(Map<String, dynamic> j) => PartnerProductionEntry(
        date: _date(j['fecha']) ?? DateTime(2000),
        type: '${j['tipo'] ?? ''}',
        quantity: _num(j['cantidad']),
        value: _num(j['valor']),
        notes: '${j['notas'] ?? ''}',
      );

  final DateTime date;
  final String type;
  final num quantity;
  final num value;
  final String notes;
}

class PartnerDetail {
  const PartnerDetail({
    required this.today,
    required this.partner,
    required this.followUps,
    required this.production,
    required this.months,
    this.team = const [],
  });

  factory PartnerDetail.fromJson(Map<String, dynamic> j) => PartnerDetail(
        today: _date(j['hoy']) ?? DateTime.now(),
        partner: Partner.fromJson(Map<String, dynamic>.from(j['socio'] as Map)),
        followUps: [
          for (final f in (j['seguimientos'] as List? ?? const []))
            PartnerFollowUp.fromJson(Map<String, dynamic>.from(f as Map)),
        ],
        production: [
          for (final p in (j['produccion'] as List? ?? const []))
            PartnerProductionEntry.fromJson(Map<String, dynamic>.from(p as Map)),
        ],
        months: [for (final m in (j['meses'] as List? ?? const [])) _prod(m)],
        team: [
          for (final p in (j['equipo'] as List? ?? const [])) Partner.fromJson(Map<String, dynamic>.from(p as Map)),
        ],
      );

  final DateTime today;
  final Partner partner;
  final List<PartnerFollowUp> followUps;
  final List<PartnerProductionEntry> production;
  final List<PartnerProduction> months;

  /// Los socios que entraron con este socio.
  final List<Partner> team;
}

class PlanPerson {
  PlanPerson(this.name, [this.phone = '']);

  String name;
  String phone;
}

/// Una acción que propuso Gemini, editable antes de guardar.
class PartnerPlanAction {
  PartnerPlanAction.fromJson(Map<String, dynamic> j)
      : type = '${j['tipo']}',
        partnerText = '${j['socioTexto'] ?? ''}',
        partnerId = '${j['socioId'] ?? ''}',
        partnerName = '${j['socioNombre'] ?? j['socioTexto'] ?? ''}',
        newPartner = j['socioNuevo'] == true,
        options = [
          for (final o in (j['opciones'] as List? ?? const []))
            (id: '${(o as Map)['id']}', name: '${o['nombre']}'),
        ],
        people = [
          for (final p in (j['personas'] as List? ?? const []))
            PlanPerson('${(p as Map)['nombre'] ?? ''}', '${p['telefono'] ?? ''}'),
        ],
        date = _date(j['fecha']),
        status = '${j['estado'] ?? 'Presentado'}',
        note = '${j['nota'] ?? ''}',
        productionType = '${j['produccionTipo'] ?? 'Puntos'}',
        quantity = _num(j['cantidad']),
        value = _num(j['valor']),
        name = '${j['nombre'] ?? ''}',
        phone = '${j['telefono'] ?? ''}',
        rank = '${j['rango'] ?? ''}',
        goal = _num(j['meta']),
        existingId = '${j['id'] ?? ''}',
        sponsorId = '${j['socioDe'] ?? ''}',
        sponsorName = '${j['socioDeNombre'] ?? ''}',
        newSponsor = j['socioDeNuevo'] == true;

  final String type;
  final String partnerText;
  String partnerId;
  String partnerName;
  bool newPartner;
  final List<({String id, String name})> options;
  final List<PlanPerson> people;
  DateTime? date;
  String status;
  String note;
  String productionType;
  num quantity;
  num value;
  String name;
  String phone;
  String rank;
  num goal;

  /// Para "socio": ya existía (solo se le pone el patrocinador).
  final String existingId;
  String sponsorId;
  String sponsorName;
  bool newSponsor;

  bool get needsPartner => type != 'socio' && partnerId.isEmpty && !(newPartner && partnerName.trim().isNotEmpty);

  Map<String, dynamic> toJson(String Function(DateTime) iso) => {
        'tipo': type,
        'socioId': partnerId,
        'socioNombre': partnerName,
        'socioTexto': partnerText,
        'socioNuevo': newPartner,
        'personas': [for (final p in people) {'nombre': p.name, 'telefono': p.phone}],
        'fecha': date == null ? '' : iso(date!),
        'estado': status,
        'nota': note,
        'produccionTipo': productionType,
        'cantidad': quantity,
        'valor': value,
        'nombre': name,
        'telefono': phone,
        'rango': rank,
        'meta': goal,
        'id': existingId,
        'socioDe': sponsorId,
        'socioDeNombre': sponsorName,
        'socioDeNuevo': newSponsor,
      };
}

class PartnerPlan {
  PartnerPlan.fromJson(Map<String, dynamic> j)
      : actions = [
          for (final a in (j['acciones'] as List? ?? const []))
            PartnerPlanAction.fromJson(Map<String, dynamic>.from(a as Map)),
        ],
        warnings = [for (final w in (j['avisos'] as List? ?? const [])) '$w'],
        partners = [
          for (final s in (j['socios'] as List? ?? const []))
            (id: '${(s as Map)['id']}', name: '${s['nombre']}'),
        ];

  final List<PartnerPlanAction> actions;
  final List<String> warnings;
  final List<({String id, String name})> partners;
}


// --- Recompra, competencia, plan de rango y objeciones -------------------------------

/// Un cliente al que ya le toca volver a comprar.
class Repurchase {
  const Repurchase({
    required this.key,
    required this.name,
    required this.lastSale,
    required this.days,
    this.sno = '',
    this.row = 0,
    this.product = '',
    this.phone = '',
    this.message = '',
    this.lastSaleIso = '',
  });

  factory Repurchase.fromJson(Map<String, dynamic> j) => Repurchase(
        key: '${j['clave']}',
        name: '${j['nombre'] ?? ''}',
        lastSale: _date(j['ultima']) ?? DateTime(2000),
        lastSaleIso: '${j['ultima'] ?? ''}',
        days: _int(j['dias']),
        sno: '${j['sno'] ?? ''}',
        row: _int(j['fila']),
        product: '${j['producto'] ?? ''}',
        phone: '${j['telefono'] ?? ''}',
        message: '${j['mensaje'] ?? ''}',
      );

  final String key;
  final String name;
  final DateTime lastSale;
  final int days;
  final String sno;
  final int row;
  final String product;
  final String phone;
  final String message;

  /// Fecha de la última venta tal como la manda la hoja ('aaaa-mm-dd').
  final String lastSaleIso;
}

class CompetitionRow {
  const CompetitionRow({
    required this.id,
    required this.name,
    this.sponsorId = '',
    this.points = 0,
    this.sales = 0,
    this.signups = 0,
    this.followUps = 0,
    this.newProspects = 0,
  });

  factory CompetitionRow.fromJson(Map<String, dynamic> j) => CompetitionRow(
        id: '${j['id']}',
        name: '${j['nombre'] ?? ''}',
        sponsorId: '${j['socioDe'] ?? ''}',
        points: _num(j['puntos']),
        sales: _num(j['ventas']),
        signups: _num(j['inscritos']),
        followUps: _int(j['seguimientos']),
        newProspects: _int(j['nuevos']),
      );

  final String id;
  final String name;
  final String sponsorId;
  final num points;
  final num sales;
  final num signups;
  final int followUps;
  final int newProspects;
}

/// Categorías de la competencia del mes.
enum CompetitionCategory { points, signups, followUps }

/// Ranking ordenado de una categoría (sin los que tienen 0).
List<CompetitionRow> competitionRanking(List<CompetitionRow> rows, CompetitionCategory cat) {
  num value(CompetitionRow r) => switch (cat) {
        CompetitionCategory.points => r.points,
        CompetitionCategory.signups => r.signups,
        CompetitionCategory.followUps => r.followUps,
      };
  final list = rows.where((r) => value(r) > 0).toList()
    ..sort((a, b) {
      final c = value(b).compareTo(value(a));
      return c != 0 ? c : a.name.compareTo(b.name);
    });
  return list;
}

class RankRequirements {
  const RankRequirements({this.personal = 0, this.group = 0, this.activePartners = 0, this.activeThreshold = 0});

  factory RankRequirements.fromJson(Map<String, dynamic> j) => RankRequirements(
        personal: _num(j['personal']),
        group: _num(j['grupo']),
        activePartners: _num(j['activos']),
        activeThreshold: _num(j['umbral']),
      );

  final num personal;
  final num group;
  final num activePartners;
  final num activeThreshold;

  bool get isEmpty => personal <= 0 && group <= 0 && activePartners <= 0;
}

class RankPlan {
  const RankPlan({
    required this.rank,
    required this.requirements,
    this.personal = 0,
    this.group = 0,
    this.active = 0,
    this.daysLeft = 0,
    this.weeksLeft = 1,
    this.missingPersonal = 0,
    this.missingGroup = 0,
    this.missingActive = 0,
    this.weeklyPersonal = 0,
    this.weeklyGroup = 0,
    this.met = false,
    this.contributions = const [],
    this.nearActive = const [],
    this.myPoints = const [],
  });

  factory RankPlan.fromJson(Map<String, dynamic> j) {
    final p = Map<String, dynamic>.from(j['plan'] as Map? ?? const {});
    final f = Map<String, dynamic>.from(p['faltan'] as Map? ?? const {});
    final w = Map<String, dynamic>.from(p['porSemana'] as Map? ?? const {});
    return RankPlan(
      rank: '${j['rango'] ?? ''}',
      requirements: RankRequirements.fromJson(Map<String, dynamic>.from(j['requisitos'] as Map? ?? const {})),
      personal: _num(p['personal']),
      group: _num(p['grupo']),
      active: _int(p['activos']),
      daysLeft: _int(p['diasRestantes']),
      weeksLeft: _int(p['semanasRestantes']),
      missingPersonal: _num(f['personal']),
      missingGroup: _num(f['grupo']),
      missingActive: _num(f['activos']),
      weeklyPersonal: _num(w['personal']),
      weeklyGroup: _num(w['grupo']),
      met: p['cumple'] == true,
      contributions: [
        for (final a in (p['aportes'] as List? ?? const []))
          (
            name: '${(a as Map)['nombre']}',
            points: _num(a['puntos']),
            percent: _int(a['porcentaje']),
            direct: a['directo'] == true,
          ),
      ],
      nearActive: [
        for (final a in (p['cercaDeActivo'] as List? ?? const []))
          (name: '${(a as Map)['nombre']}', points: _num(a['puntos']), missing: _num(a['faltan'])),
      ],
      myPoints: [
        for (final m in (j['misPuntos'] as List? ?? const []))
          (date: _date((m as Map)['fecha']) ?? DateTime(2000), points: _num(m['cantidad']), note: '${m['notas'] ?? ''}'),
      ],
    );
  }

  final String rank;
  final RankRequirements requirements;
  final num personal;
  final num group;
  final int active;
  final int daysLeft;
  final int weeksLeft;
  final num missingPersonal;
  final num missingGroup;
  final num missingActive;
  final num weeklyPersonal;
  final num weeklyGroup;
  final bool met;
  final List<({String name, num points, int percent, bool direct})> contributions;
  final List<({String name, num points, num missing})> nearActive;
  final List<({DateTime date, num points, String note})> myPoints;
}

/// Una respuesta guardada a una objeción.
class SavedObjection {
  const SavedObjection({required this.row, required this.objection, required this.answer, this.uses = 0});

  factory SavedObjection.fromJson(Map<String, dynamic> j) => SavedObjection(
        row: _int(j['fila']),
        objection: '${j['objecion'] ?? ''}',
        answer: '${j['respuesta'] ?? ''}',
        uses: _int(j['veces']),
      );

  final int row;
  final String objection;
  final String answer;
  final int uses;
}

class ObjectionHelp {
  const ObjectionHelp({this.answers = const [], this.similar = const [], this.notice = ''});

  factory ObjectionHelp.fromJson(Map<String, dynamic> j) => ObjectionHelp(
        answers: [for (final a in (j['respuestas'] as List? ?? const [])) '$a'],
        similar: [
          for (final o in (j['parecidas'] as List? ?? const []))
            SavedObjection.fromJson(Map<String, dynamic>.from(o as Map)),
        ],
        notice: '${j['aviso'] ?? ''}',
      );

  final List<String> answers;
  final List<SavedObjection> similar;
  final String notice;
}


// --- Referidos, testimonios, inventario, viaje, segmentos y socios quietos -----------

/// Un cliente para "¿Cómo le fue?" o "Pide referidos".
class ClientNotice {
  const ClientNotice({
    required this.key,
    required this.name,
    this.sno = '',
    this.row = 0,
    this.product = '',
    this.type = 'Venta',
    this.date,
    this.days = 0,
    this.phone = '',
    this.message = '',
  });

  factory ClientNotice.fromJson(Map<String, dynamic> j) => ClientNotice(
        key: '${j['clave']}',
        name: '${j['nombre'] ?? ''}',
        sno: '${j['sno'] ?? ''}',
        row: _int(j['fila']),
        product: '${j['producto'] ?? ''}',
        type: '${j['tipo'] ?? 'Venta'}',
        date: _date(j['fecha']),
        days: _int(j['dias']),
        phone: '${j['telefono'] ?? ''}',
        message: '${j['mensaje'] ?? ''}',
      );

  final String key;
  final String name;
  final String sno;
  final int row;
  final String product;
  final String type;
  final DateTime? date;
  final int days;
  final String phone;
  final String message;
}

class StockItem {
  const StockItem({required this.product, this.quantity = 0, this.minimum = 0, this.updated, this.low = false});

  factory StockItem.fromJson(Map<String, dynamic> j) {
    final q = _num(j['cantidad']);
    final m = _num(j['minimo']);
    return StockItem(
      product: '${j['producto'] ?? ''}',
      quantity: q,
      minimum: m,
      updated: _date(j['actualizado']),
      low: j['bajo'] is bool ? j['bajo'] as bool : q <= m,
    );
  }

  final String product;
  final num quantity;
  final num minimum;
  final DateTime? updated;
  final bool low;
}

class Testimonial {
  const Testimonial({
    this.id = '',
    this.who = '',
    this.benefit = '',
    this.forWhom = '',
    this.text = '',
    this.link = '',
    this.uses = 0,
  });

  factory Testimonial.fromJson(Map<String, dynamic> j) => Testimonial(
        id: '${j['id'] ?? ''}',
        who: '${j['quien'] ?? ''}',
        benefit: '${j['beneficio'] ?? ''}',
        forWhom: '${j['para'] ?? ''}',
        text: '${j['texto'] ?? ''}',
        link: '${j['enlace'] ?? ''}',
        uses: _int(j['veces']),
      );

  final String id;
  final String who;
  final String benefit;
  final String forWhom;
  final String text;
  final String link;
  final int uses;

  /// Texto para enviar por WhatsApp.
  String get shareText => [
        if (text.isNotEmpty) '"$text"${who.isNotEmpty ? ' — $who' : ''}',
        if (text.isEmpty && who.isNotEmpty) 'Testimonio de $who',
        if (link.isNotEmpty) link,
      ].join('\n');
}

class ReferralRank {
  const ReferralRank({required this.sno, required this.name, this.total = 0, this.interested = 0, this.signedUp = 0});

  factory ReferralRank.fromJson(Map<String, dynamic> j) => ReferralRank(
        sno: '${j['sno'] ?? ''}',
        name: '${j['nombre'] ?? ''}',
        total: _int(j['total']),
        interested: _int(j['interesados']),
        signedUp: _int(j['inscritos']),
      );

  final String sno;
  final String name;
  final int total;
  final int interested;
  final int signedUp;
}

class SegmentFunnel {
  const SegmentFunnel({
    required this.segment,
    this.total = 0,
    this.contacted = 0,
    this.answered = 0,
    this.interested = 0,
    this.signedUp = 0,
    this.answerRate = 0,
    this.interestRate = 0,
    this.signupRate = 0,
    this.fewData = false,
  });

  factory SegmentFunnel.fromJson(Map<String, dynamic> j) => SegmentFunnel(
        segment: '${j['segmento'] ?? ''}',
        total: _int(j['total']),
        contacted: _int(j['contactados']),
        answered: _int(j['contestaron']),
        interested: _int(j['interesados']),
        signedUp: _int(j['inscritos']),
        answerRate: _int(j['tasaContesto']),
        interestRate: _int(j['tasaInteres']),
        signupRate: _int(j['tasaInscrito']),
        fewData: j['pocosDatos'] == true,
      );

  final String segment;
  final int total;
  final int contacted;
  final int answered;
  final int interested;
  final int signedUp;
  final int answerRate;
  final int interestRate;
  final int signupRate;
  final bool fewData;
}

/// Qué decirle al usuario de sus segmentos: el que mejor le funciona y el que menos.
({SegmentFunnel? best, SegmentFunnel? worst}) segmentInsight(List<SegmentFunnel> list) {
  final enough = list.where((s) => !s.fewData).toList();
  if (enough.isEmpty) return (best: null, worst: null);
  int score(SegmentFunnel s) => s.signupRate * 3 + s.interestRate;
  final sorted = [...enough]..sort((a, b) => score(b).compareTo(score(a)));
  return (best: sorted.first, worst: sorted.length > 1 ? sorted.last : null);
}

class QuietPartners {
  const QuietPartners({this.quiet = const [], this.back = const [], this.days = 30});

  factory QuietPartners.fromJson(Map<String, dynamic> j) => QuietPartners(
        quiet: [
          for (final q in (j['quietos'] as List? ?? const []))
            (
              id: '${(q as Map)['id']}',
              name: '${q['nombre'] ?? ''}',
              phone: '${q['telefono'] ?? ''}',
              days: _int(q['diasQuieto']),
              lastActivity: _date(q['ultimaActividad']),
              written: _date(q['escrito']),
            ),
        ],
        back: [
          for (final q in (j['volvieron'] as List? ?? const []))
            (id: '${(q as Map)['id']}', name: '${q['nombre'] ?? ''}', lastActivity: _date(q['ultimaActividad'])),
        ],
        days: _int(j['dias']),
      );

  final List<({String id, String name, String phone, int days, DateTime? lastActivity, DateTime? written})> quiet;
  final List<({String id, String name, DateTime? lastActivity})> back;
  final int days;
}

/// Lee "Nombre 300 123 4567" por línea (o separados por coma) para agregar referidos.
List<PlanPerson> parsePeopleLines(String text) {
  final out = <PlanPerson>[];
  for (final raw in text.split(RegExp(r'[\n;]|,(?!\d)'))) {
    final line = raw.trim();
    if (line.isEmpty) continue;
    final m = RegExp(r'(\+?\d[\d\s().-]{6,}\d)').firstMatch(line);
    final phone = m == null ? '' : m.group(1)!.trim();
    final name = (m == null ? line : line.replaceFirst(m.group(1)!, ''))
        .replaceAll(RegExp(r'[-–:]+\s*$'), '')
        .replaceAll(RegExp(r'\s+'), ' ')
        .trim();
    if (name.isEmpty) continue;
    out.add(PlanPerson(name, phone));
  }
  return out;
}


/// Una próxima acción con fecha (y hora opcional) de un contacto.
class NextAction {
  const NextAction({
    this.id = '',
    required this.date,
    this.time = '',
    required this.text,
    this.sno = '',
    this.contactName = '',
    this.row = 0,
    this.phone = '',
    this.done = false,
    this.doneAt,
  });

  factory NextAction.fromJson(Map<String, dynamic> j) => NextAction(
        id: '${j['id'] ?? ''}',
        date: _date(j['fecha']) ?? DateTime.now(),
        time: '${j['hora'] ?? ''}',
        text: '${j['texto'] ?? ''}',
        sno: '${j['sno'] ?? ''}',
        contactName: '${j['contacto'] ?? ''}',
        row: _int(j['fila']),
        phone: '${j['telefono'] ?? ''}',
        done: j['hecha'] == true,
        doneAt: _date(j['hechaEl']),
      );

  final String id;
  final DateTime date;

  /// 'HH:mm' o ''.
  final String time;
  final String text;
  final String sno;
  final String contactName;
  final int row;
  final String phone;
  final bool done;
  final DateTime? doneAt;

  bool overdue(DateTime today) => !done && DateTime(date.year, date.month, date.day)
      .isBefore(DateTime(today.year, today.month, today.day));

  /// Fecha y hora juntas (la hora es opcional).
  DateTime get when {
    final m = RegExp(r'^(\d{1,2}):(\d{2})$').firstMatch(time);
    return m == null
        ? DateTime(date.year, date.month, date.day)
        : DateTime(date.year, date.month, date.day, int.parse(m.group(1)!), int.parse(m.group(2)!));
  }
}
