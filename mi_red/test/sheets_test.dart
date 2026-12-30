import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:mi_red/sheets/actions_widgets.dart';
import 'package:mi_red/sheets/call_session_screen.dart';
import 'package:mi_red/sheets/followups_screen.dart';
import 'package:mi_red/widgets/common.dart' show timeLabel;
import 'package:mi_red/sheets/clients_screens.dart';
import 'package:mi_red/sheets/events_screen.dart';
import 'package:mi_red/sheets/partners_screens.dart';
import 'package:mi_red/sheets/team_screens.dart';
import 'package:mi_red/sheets/sheets_reminders.dart';
import 'package:excel/excel.dart';
import 'package:mi_red/sheets/achievements.dart';
import 'package:mi_red/sheets/report_pdf.dart';
import 'package:mi_red/sheets/sheets_extras.dart';
import 'package:mi_red/sheets/sheets_onboarding.dart';
import 'package:mi_red/sheets/sheets_offline.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:mi_red/sheets/sheets_api.dart';
import 'package:mi_red/sheets/sheets_models.dart';
import 'package:mi_red/sheets/sheets_widgets.dart';

Map<String, dynamic> _contacto([Map<String, dynamic> extra = const {}]) => {
      'fila': 15,
      'sno': '2012',
      'nombre': 'Lid Ferney Gal',
      'telefono': '+57 320 891 0379',
      'ciudad': 'Cartago',
      'segmento': 'Líder comunitario / político (Lid)',
      'calificacion': 'B',
      'prioridad': 120,
      'estado': 'No contesta',
      'ultimoContacto': '2026-12-21',
      'proximoSeguimiento': '2026-12-22',
      'notas': '21/12 Llamada: No contestó',
      'bloque': '2026-12-21',
      'ultimoCanal': 'Llamada',
      'llamadas': 2,
      'whatsapps': 1,
      'noContesto': 2,
      'fechasSinRespuesta': '20/12, 21/12',
      'fechaContesto': '',
      'numeroEquivocado': false,
      'proximoPaso': 'Volver a llamar o escribir por WhatsApp',
      'mensaje': 'Hola Ferney, ¿cómo estás?',
      ...extra,
    };

void main() {
  test('lee un contacto de la hoja', () {
    final c = SheetContact.fromJson(_contacto());
    expect(c.sno, '2012');
    expect(c.priority, 120);
    expect(c.noAnswerCount, 2);
    expect(c.noAnswerDates, '20/12, 21/12');
    expect(c.answeredOn, isNull);
    expect(c.nextFollowUp, DateTime(2026, 12, 22));
    expect(c.contactedOn(DateTime(2026, 12, 21)), isTrue);
    expect(c.contactedOn(DateTime(2026, 12, 22)), isFalse);
  });

  test('datos de Hoy: cuenta los contactados del bloque', () {
    final data = TodayData.fromJson({
      'hoy': '2026-12-22',
      'tamanoBloque': 25,
      'bloque': [
        _contacto({'ultimoContacto': '2026-12-22'}),
        _contacto({'sno': '7', 'ultimoContacto': ''}),
      ],
      'seguimientos': [_contacto()],
      'estadisticas': {'llamadas': 3, 'contestaron': 1, 'bloqueAsignado': 2},
    });
    expect(data.block, hasLength(2));
    expect(data.doneInBlock, 1);
    expect(data.followUps.single.name, 'Lid Ferney Gal');
    expect(data.stats.calls, 3);
    expect(data.stats.assigned, 2);
  });

  test('respuesta correcta de la hoja', () {
    expect(SheetsApi.decodeResponse(200, '{"ok":true,"datos":{"hoja":"x"}}'),
        {'hoja': 'x'});
  });

  test('errores de la hoja en español', () {
    expect(
      () => SheetsApi.decodeResponse(200, '{"ok":false,"error":"Token inválido"}'),
      throwsA(isA<SheetsException>()
          .having((e) => e.message, 'message', contains('token no coincide'))),
    );
    expect(
      () => SheetsApi.decodeResponse(200, '<html>Inicia sesión</html>'),
      throwsA(isA<SheetsException>()
          .having((e) => e.message, 'message', contains('Cualquier persona'))),
    );
    expect(
      () => SheetsApi.decodeResponse(500, ''),
      throwsA(isA<SheetsException>()),
    );
  });

  test('solo acepta la dirección de una aplicación web de Apps Script', () {
    expect(
        SheetsConnection.validateUrl(
            'https://script.google.com/macros/s/AKfycbx123/exec'),
        isNull);
    expect(SheetsConnection.validateUrl('https://docs.google.com/spreadsheets/d/1'),
        isNotNull);
    expect(
        SheetsConnection.validateUrl('https://script.google.com/macros/s/AK/dev'),
        contains('/exec'));
  });

  test('fecha en formato de la hoja', () {
    expect(isoDate(DateTime(2026, 1, 5)), '2026-01-05');
  });

  group('mejoras', () {
    setUpAll(() => initializeDateFormatting('es'));
    test('racha: días seguidos cumpliendo la meta; hoy aún no cuenta en contra', () {
      const g = DailyGoals(contacts: 10, conversations: 2);
      DayCount d(int i, int c, int t) => DayCount(DateTime(2026, 12, 22 - i), c, t);
      expect(g.streak([d(0, 3, 0), d(1, 12, 2), d(2, 10, 3), d(3, 5, 5)]), 2);
      expect(g.streak([d(0, 10, 2), d(1, 12, 2), d(2, 0, 0)]), 2);
      expect(g.streak([d(0, 0, 0), d(1, 0, 0)]), 0);
    });

    test('mejores horas en texto', () {
      expect(const BestHours(from: 18, to: 20, rate: 0.5, calls: 10).label, '6 a 8 p. m.');
      expect(const BestHours(from: 11, to: 13, rate: 0.5, calls: 10).label, '11 a. m. a 1 p. m.');
      expect(const BestHours(from: 9, to: 11, rate: 0.5, calls: 10).label, '9 a 11 a. m.');
    });

    test('avance desde la hoja', () {
      final p = ProgressData.fromJson({
        'embudo': {
          'pendientes': 7,
          'etapas': [
            {'etapa': 'Contactados', 'contactos': 20},
            {'etapa': 'Respondieron', 'contactos': 6},
          ],
        },
        'conversion': {'llamadas': 100, 'contestaron': 30, 'interesadosLlamada': 4},
        'horario': {
          'porHora': [
            {'hora': 18, 'llamadas': 10, 'contestaron': 5},
          ],
          'mejor': {'desde': 18, 'hasta': 20, 'tasa': 0.5, 'llamadas': 10},
        },
        'dias': [
          {'fecha': '2026-12-22', 'contactos': 3, 'conversaciones': 1},
        ],
      });
      expect(p.pending, 7);
      expect(p.stages.map((s) => s.count), [20, 6]);
      expect(p.answered, 30);
      expect(p.bestHours!.label, '6 a 8 p. m.');
      expect(p.callsByHour.single.answered, 5);
      expect(p.days.single.contacts, 3);
    });

    test('contacto con cita, sugerencia y hora', () {
      final c = SheetContact.fromJson({
        'fila': 5, 'sno': '9', 'nombre': 'Ana Ruiz', 'cita': '2026-12-24 18:30',
        'primerNombre': 'Ana', 'sugerencia': '3 llamadas sin respuesta: prueba por WhatsApp.',
        'contestaAEstaHora': true,
      });
      expect(c.appointment, DateTime(2026, 12, 24, 18, 30));
      expect(c.answersAtThisHour, isTrue);
      expect(fillMessage('Hola {nombre}, ¿seguimos el {cita}?', c), startsWith('Hola Ana, ¿seguimos el '));
      expect(fillMessage('{cita}', SheetContact.fromJson({'nombre': 'Luis'})), 'la fecha que acordamos');
    });

    test('Hoy trae citas, mensajes por situación y mejores horas', () {
      final t = TodayData.fromJson({
        'hoy': '2026-12-22',
        'citas': [
          {'nombre': 'Ana', 'cita': '2026-12-24 18:30'},
        ],
        'mensajesSituacion': {'No contestó': 'Hola {nombre}'},
        'mejorHorario': {'desde': 18, 'hasta': 20, 'tasa': 0.4, 'llamadas': 8},
      });
      expect(t.appointments.single.name, 'Ana');
      expect(t.situations['No contestó'], 'Hola {nombre}');
      expect(t.bestHours!.from, 18);
    });
  });

  group('mejoras 2', () {
    setUpAll(() => initializeDateFormatting('es'));

    test('nota de Gemini', () {
      final n = NoteSuggestion.fromJson({
        'resultado': 'contesto', 'estado': 'Interesado', 'nota': 'Le interesa',
        'proximaFecha': '2026-12-25', 'proximoPaso': 'Llamar',
      });
      expect(n.result, ContactResult.answered);
      expect(n.nextDate, DateTime(2026, 12, 25));
      expect(NoteSuggestion.fromJson({'resultado': ''}).result, isNull);
    });

    test('evento, invitados y mensaje', () {
      final e = SheetEvent.fromJson({
        'id': 'E1', 'nombre': 'Presentación', 'fecha': '2026-12-26 19:00', 'lugar': 'zoom.us/j/1',
        'cuenta': {'total': 3, 'Invitado': 2, 'Asistió': 1},
      });
      expect(e.at, DateTime(2026, 12, 26, 19));
      expect(e.counts['Confirmó'], 0);
      expect(e.counts['total'], 3);
      final msg = fillEventMessage('Hola {nombre}, te invito a {evento}. {lugar} ¿Vienes?', e, 'Ana María');
      expect(msg, 'Hola Ana, te invito a Presentación. Es en: zoom.us/j/1. ¿Vienes?');
      final g = EventGuest.fromJson({'sno': '5', 'nombre': 'Ana', 'estado': 'Confirmó', 'contacto': null});
      expect(g.contact, isNull);
      expect(g.status, 'Confirmó');
    });

    test('limpieza', () {
      final d = CleanupData.fromJson({
        'total': {'duplicados': 1, 'sinFormato': 2},
        'duplicados': [
          {'clave': '3201112233', 'contactos': [{'sno': '1', 'nombre': 'A'}, {'sno': '2', 'nombre': 'B'}]},
        ],
        'sinFormato': [{'sno': '3', 'telefono': '3201112233', 'corregido': '+57 320 111 2233'}],
        'incompletos': [], 'sinNombre': [],
      });
      expect(d.totals['sinFormato'], 2);
      expect(d.duplicates.single.contacts.map((c) => c.sno), ['1', '2']);
      expect(d.noCountryCode.single.fixed, '+57 320 111 2233');
    });

    test('sin internet se guarda y luego se envía una sola vez', () async {
      SharedPreferences.setMockInitialValues({});
      var online = false;
      final sent = <Map<String, dynamic>>[];
      final client = MockClient((req) async {
        if (!online) throw http.ClientException('sin red');
        final body = jsonDecode(req.body) as Map<String, dynamic>;
        sent.add(body);
        return http.Response(
            jsonEncode({'ok': true, 'datos': {'contacto': {'sno': '7', 'nombre': 'Ana'}}}), 200);
      });
      final api = SheetsApi(const SheetsConnection(url: 'https://x', token: 't'), client: client);
      final c = SheetContact.fromJson({'sno': '7', 'fila': 9, 'nombre': 'Ana'});
      await expectLater(
          api.log(c, whatsapp: false, result: ContactResult.noAnswer), throwsA(isA<QueuedOffline>()));
      final queued = await OfflineQueue.load();
      expect(queued.single.action, 'registrar');
      expect(queued.single.label, 'Llamada a Ana');
      expect(SheetsApi.pendingCount.value, 1);
      expect(queued.single.data['fechaOriginal'], isoDate(DateTime.now()));
      online = true;
      expect(await api.sendPending(), 1);
      expect(sent.single['idUnico'], queued.single.id);
      expect(sent.single['accion'], 'registrar');
      expect(await OfflineQueue.load(), isEmpty);
      expect(SheetsApi.pendingCount.value, 0);
      // Si la hoja lo rechaza, queda marcado y no se reintenta solo.
      await OfflineQueue.add(PendingAction(
          id: 'x1', action: 'registrar', data: const {}, label: 'L', createdAt: DateTime.now()));
      final rejecting = SheetsApi(const SheetsConnection(url: 'https://x', token: 't'),
          client: MockClient((_) async =>
              http.Response(jsonEncode({'ok': false, 'error': 'No se encontró el contacto'}), 200)));
      expect(await rejecting.sendPending(), 0);
      expect((await OfflineQueue.load()).single.error, 'No se encontró el contacto');
    });

    test('copia pendiente del contacto', () {
      final c = SheetContact.fromJson({'sno': '7', 'nombre': 'Ana', 'estado': 'Pendiente'});
      final p = c.pendingSync(DateTime(2026, 12, 23));
      expect(p.contactedOn(DateTime(2026, 12, 23)), isTrue);
      expect(p.nextStep, startsWith('Pendiente de enviar'));
    });
  });

  group('mejoras 3', () {
    setUpAll(() => initializeDateFormatting('es'));

    test('contacto con cumpleaños, etiquetas y secuencia', () {
      final c = SheetContact.fromJson({
        'sno': '1', 'nombre': 'Ana', 'cumple': '23/12', 'etiquetas': ['café', 'salud'],
        'secuencia': '2026-12-20', 'diasCumple': 0,
      });
      expect(c.isBirthdayOn(DateTime(2026, 12, 23)), isTrue);
      expect(c.isBirthdayOn(DateTime(2026, 12, 24)), isFalse);
      expect(c.tags, ['café', 'salud']);
      expect(c.sequenceStart, DateTime(2026, 12, 20));
      expect(c.pendingSync(DateTime(2026, 12, 23)).tags, ['café', 'salud']);
      expect(birthdayLabel('05/03'), '5 de marzo');
      final t = TodayData.fromJson({
        'hoy': '2026-12-23', 'tamanoBloque': 25, 'bloque': [], 'seguimientos': [],
        'estadisticas': {}, 'cumpleanos': [{'sno': '1', 'nombre': 'Ana', 'cumple': '23/12', 'diasCumple': 0}],
      });
      expect(t.birthdays.single.daysToBirthday, 0);
    });

    test('pesos y mensaje de producto', () {
      expect(formatCop(1250000), '\$ 1.250.000');
      expect(formatCop(85000), '\$ 85.000');
      const p = Product(row: 2, name: 'Café Ganoderma', price: 85000, benefits: 'Energía natural',
          photo: 'https://x/f.jpg', active: true);
      expect(productMessage(p, 'Ana'),
          'Hola Ana, te comparto *Café Ganoderma* (\$ 85.000).\n\nEnergía natural\n\nhttps://x/f.jpg\n\n¿Te gustaría probarlo?');
      expect(productMessage(p, '').startsWith('Hola, te comparto'), isTrue);
    });

    test('ventas', () {
      final d = SalesData.fromJson({
        'resumen': {'mes': '2026-12', 'ventas': 150000, 'comisiones': 30000, 'inscripciones': 1, 'numeroVentas': 2},
        'meses': [{'mes': '2026-11', 'ventas': 10}],
        'meta': 1000000, 'rango': {'nombre': 'Platino', 'volumen': 500000},
        'recientes': [{'fecha': '2026-12-10', 'tipo': 'Venta', 'valor': 50000, 'producto': 'Café'}],
      });
      expect(d.current.income, 180000);
      expect(d.nextRank, 'Platino');
      expect(d.recent.single.value, 50000);
    });

    test('plan de la semana', () {
      // Miércoles 23/12/2026; meta 20 por día, lunes a sábado (120).
      final p = WeekPlan.build(
        today: DateTime(2026, 12, 23, 10),
        dailyGoal: 20,
        doneByDay: {'2026-12-21': 20, '2026-12-22': 10, '2026-12-23': 5},
      );
      expect(p.weeklyGoal, 120);
      expect(p.done, 35);
      expect(p.behindBy, 10);
      expect(p.perDayFromToday, 23); // (120 - 30) / 4 días = 22,5 → 23
      expect(p.days[6].target, 0); // domingo libre
      expect(p.days[2].isToday, isTrue);
      final listo = WeekPlan.build(today: DateTime(2026, 12, 26), dailyGoal: 10,
          doneByDay: {'2026-12-21': 60}, workDays: 6);
      expect(listo.perDayFromToday, 0);
    });
  });

  group('mejoras 4', () {
    test('contactos del celular → formato de la hoja', () {
      expect(formatPhoneCo('320 111 2233'), '+57 320 111 2233');
      expect(formatPhoneCo('+1 555 1234'), '+1 555 1234');
      final list = cleanPhoneContacts(const [
        PhoneContact(name: 'Ana', phones: ['3201112233', '6012223344']),
        PhoneContact(name: 'Ana repetida', phones: ['+57 320 111 2233']),
        PhoneContact(name: 'Sin número', phones: []),
        PhoneContact(name: '', phones: ['3157778899'], email: 'x@y.co'),
      ]);
      expect(list.map((c) => c.name), ['Ana', '']);
      final rows = sheetRows(list, DateTime(2026, 12, 24));
      expect(rows.first.length, sheetHeader.length);
      expect(rows.first[4], 'Ana');
      expect(rows.first[5], '+57 320 111 2233');
      expect(rows.first[6], '6012223344');
      expect(rows.first[13], 'https://wa.me/573201112233');
      expect(rows.first[14], '1');
      expect(rows.last[4], '+57 315 777 8899');
      expect(rows.last[9], 'x@y.co');
      expect(list.first.toSheet('Amigos'), {
        'nombre': 'Ana', 'telefono': '3201112233', 'otros': ['6012223344'], 'segmento': 'Amigos',
      });
      final xlsx = Excel.decodeBytes(buildContactsXlsx(list, DateTime(2026, 12, 24)));
      final sheet = xlsx.tables['Contactos calificados']!;
      expect(sheet.maxRows, 3);
      expect(sheet.rows.first[4]!.value.toString(), 'Nombre');
      expect(sheet.rows[1][5]!.value.toString(), '+57 320 111 2233');
    });

    test('hoy con rescatar y arranque; plan de arranque', () {
      final t = TodayData.fromJson({
        'hoy': '2026-12-24', 'tamanoBloque': 25, 'bloque': [], 'seguimientos': [], 'estadisticas': {},
        'rescatar': 3, 'arranque': [{'sno': '7', 'nombre': 'Ana', 'paso': 'Primer pedido', 'atraso': 2}],
      });
      expect(t.rescueCount, 3);
      expect(t.startupDue.single.step, 'Primer pedido');
      final p = StartupPlan.fromJson({
        'sno': '7', 'nombre': 'Ana', 'inicio': '2026-12-10', 'vencido': true,
        'pasos': [
          {'nombre': 'Bienvenida', 'vence': '2026-12-10', 'hecho': '2026-12-10'},
          {'nombre': 'Primer pedido', 'vence': '2026-12-12', 'hecho': ''},
        ],
        'siguiente': {'nombre': 'Primer pedido', 'atraso': 12},
      });
      expect(p.doneCount, 1);
      expect(p.complete, isFalse);
      expect(p.nextName, 'Primer pedido');
      expect(p.delay, 12);
      expect(SheetContact.fromJson({'sno': '1', 'diasSinContacto': 20}).daysWithoutContact, 20);
    });

    test('retos e insignias', () {
      const goals = DailyGoals(contacts: 10, conversations: 2);
      final d = AchievementsData.fromJson({
        'total': {'contactos': 150, 'inscritos': 1, 'numeroVentas': 0, 'presentaciones': 2, 'citas': 1},
        'semana': {'llamadas': 40, 'conversaciones': 25},
        'mes': {'presentaciones': 2, 'inscritos': 1},
        'dias': [
          {'fecha': '2026-12-24', 'contactos': 3, 'conversaciones': 0},
          for (var i = 23; i >= 15; i--) {'fecha': '2026-12-$i', 'contactos': 12, 'conversaciones': 3},
          {'fecha': '2026-12-14', 'contactos': 0, 'conversaciones': 0},
        ],
      });
      expect(goals.streak(d.days), 9);
      expect(bestStreak(d.days, goals), 9);
      final ch = challengesFor(d, goals);
      expect(ch.first.done, isTrue);
      expect(ch[2].current, 40);
      expect(ch[3].done, isTrue);
      final unlocked = {for (final b in badgesFor(d, goals)) if (b.unlocked) b.id};
      expect(unlocked, {'primer_contacto', 'cien', 'primera_cita', 'primera_presentacion', 'primer_inscrito', 'racha7'});
    });

    test('reporte del mes en PDF', () async {
      final r = MonthReport.fromJson({
        'mes': '2026-12', 'hoja': 'lista',
        'actual': {'contactos': 120, 'conversaciones': 30, 'presentaciones': 4, 'inscritos': 1, 'ventas': 170000, 'comisiones': 20000},
        'anterior': {'contactos': 80},
      });
      expect(monthLabel('2026-12'), 'diciembre de 2026');
      final rows = reportRows(r);
      expect(rows.first, ['Contactos (llamadas + WhatsApp)', '120', '80']);
      expect(rows.firstWhere((x) => x[0] == 'Ventas')[1], '\$ 170.000');
      expect(reportText(r, 'Laura'), contains('4 presentaciones, 1 inscritos'));
      final pdf = await buildMonthReportPdf(r, name: 'Laura Ñandú');
      expect(String.fromCharCodes(pdf.take(4)), '%PDF');
    });
  });

  group('mejoras 5', () {
    test('hoy con videos y segunda oportunidad; termómetro y preguntas', () {
      final t = TodayData.fromJson({
        'hoy': '2026-12-24', 'tamanoBloque': 25, 'bloque': [], 'seguimientos': [], 'estadisticas': {},
        'segundaOportunidad': 4,
        'videos': [{'sno': '63', 'nombre': 'Ana', 'cuando': '2026-12-24 19:46', 'veces': 2}],
      });
      expect(t.secondChanceCount, 4);
      expect(t.videosOpened.single.when, DateTime(2026, 12, 24, 19, 46));
      expect(t.videosOpened.single.times, 2);
      final th = ThermometerData.fromJson({
        'cuenta': {'caliente': 1, 'tibio': 2, 'frío': 3},
        'contactos': [{'sno': '1', 'nombre': 'Ana', 'temperatura': 72}],
      });
      expect([th.hot, th.warm, th.cold], [1, 2, 3]);
      expect(th.contacts.single.temperature, 72);
      expect(temperatureLevel(72), 'caliente');
      expect(temperatureLevel(30), 'tibio');
      expect(temperatureEmoji(10), '❄️');
      final a = AskResult.fromJson({'explicacion': 'x', 'fuente': 'registros', 'total': 2, 'registros': 5, 'contactos': []});
      expect(a.byRecords, isTrue);
      expect(a.records, 5);
    });

    test('enlace del video y duración de la llamada', () {
      expect(SheetsApi.videoUrlFor('https://script.google.com/macros/s/ABC/exec', 'a1b2c3'),
          'https://script.google.com/macros/s/ABC/exec?v=a1b2c3');
      expect(callSuggestion(const Duration(seconds: 20)).answered, isFalse);
      expect(callSuggestion(const Duration(seconds: 20)).note, '');
      final s = callSuggestion(const Duration(minutes: 4, seconds: 10));
      expect(s.answered, isTrue);
      expect(s.note, 'Llamada de 4 min');
      expect(callSuggestion(const Duration(seconds: 50)).note, 'Llamada de 1 min');
    });
  });

  group('socios', () {
    setUpAll(() => initializeDateFormatting('es'));

    final panel = {
      'hoy': '2026-12-24',
      'mes': '2026-12',
      'socios': [
        {
          'id': 'S1', 'nombre': 'Andrés Gómez', 'telefono': '+57 300 123 4567', 'rango': 'Plata', 'meta': 200,
          'resumen': {
            'seguimientos': 3, 'activos': 3, 'paraHoy': 2, 'interesados': 1, 'inscritos': 0,
            'mes': {'puntos': 120, 'ventas': 450000, 'unidades': 3, 'inscripciones': 1, 'registros': 3},
            'mesAnterior': {'puntos': 80, 'ventas': 0, 'unidades': 0, 'inscripciones': 0, 'registros': 1},
            'avanceMeta': 60, 'ultimaActividad': '2026-12-20', 'diasSinActividad': 4,
          },
        },
      ],
      'totales': {
        'mes': {'puntos': 120, 'ventas': 450000, 'unidades': 3, 'inscripciones': 1, 'registros': 3},
        'mesAnterior': {'puntos': 80, 'ventas': 0, 'unidades': 0, 'inscripciones': 0, 'registros': 1},
        'paraHoy': 2, 'activos': 3,
      },
    };
    final detalle = {
      'hoy': '2026-12-24',
      'socio': panel['socios'] is List ? (panel['socios'] as List).first : null,
      'seguimientos': [
        {'id': 'F1', 'socioId': 'S1', 'socio': 'Andrés Gómez', 'nombre': 'Carlos', 'telefono': '+57 300 111 2233',
          'presentacion': '2026-12-20', 'estado': 'Presentado', 'proximoPaso': 'Presentación día 3: compartir un testimonio',
          'proximo': '2026-12-23', 'notas': '20/12 Presentación'},
        {'id': 'F2', 'socioId': 'S1', 'socio': 'Andrés Gómez', 'nombre': 'Andrea', 'estado': 'Inscrito', 'proximo': ''},
      ],
      'produccion': [
        {'fecha': '2026-12-10', 'tipo': 'Venta', 'cantidad': 3, 'valor': 450000, 'notas': ''},
      ],
      'meses': [
        for (final m in ['2026-07', '2026-08', '2026-09', '2026-10', '2026-11', '2026-12'])
          {'mes': m, 'puntos': m == '2026-12' ? 120 : 50, 'ventas': 0, 'unidades': 0, 'inscripciones': 0, 'registros': 1},
      ],
    };

    SheetsApi fakeApi(List<Map<String, dynamic>> sent) => SheetsApi(
          const SheetsConnection(url: 'https://x', token: 't'),
          client: MockClient((req) async {
            final body = jsonDecode(req.body) as Map<String, dynamic>;
            sent.add(body);
            final datos = switch (body['accion']) {
              'socios' => panel,
              'socio' => detalle,
              'interpretarSocios' => {
                  'acciones': [
                    {'tipo': 'seguimientos', 'socioTexto': 'Andrés', 'socioId': 'S1', 'socioNombre': 'Andrés Gómez',
                      'socioNuevo': false, 'opciones': [],
                      'personas': [{'nombre': 'Carlos', 'telefono': ''}, {'nombre': 'Julián', 'telefono': ''}],
                      'fecha': '2027-01-03', 'estado': 'Presentado', 'nota': ''},
                    {'tipo': 'produccion', 'socioTexto': 'Pedro', 'socioId': '', 'socioNombre': '', 'socioNuevo': false,
                      'opciones': [], 'produccionTipo': 'Puntos', 'cantidad': 150, 'valor': 0, 'fecha': '2026-12-24'},
                  ],
                  'avisos': ['No dijiste de qué socio es la producción: elige el socio.'],
                  'socios': [{'id': 'S1', 'nombre': 'Andrés Gómez'}],
                },
              'aplicarPlanSocios' => {'socios': 0, 'seguimientos': 2, 'produccion': 1},
              _ => {'ok': true},
            };
            return http.Response(jsonEncode({'ok': true, 'datos': datos}), 200);
          }),
        );

    test('modelos del panel y la ficha', () {
      final o = PartnersOverview.fromJson(panel);
      expect(o.partners.single.summary.goalPercent, 60);
      expect(o.month.sales, 450000);
      expect(o.dueToday, 2);
      final d = PartnerDetail.fromJson(detalle);
      expect(d.followUps.first.dueOn(d.today), isTrue);
      expect(d.followUps.last.closed, isTrue);
      expect(d.followUps.last.dueOn(d.today), isFalse);
      expect(d.months.length, 6);
      expect(d.months.last.month, '2026-12');
      expect(TodayData.fromJson({'hoy': '2026-12-24', 'seguimientosSocios': 4}).partnerFollowUpsDue, 4);
    });

    test('el plan de Gemini se puede corregir antes de guardarlo', () async {
      final sent = <Map<String, dynamic>>[];
      final api = fakeApi(sent);
      final plan = await api.interpretPartners('agrega a carlos y julian de andres');
      expect(plan.actions.first.needsPartner, isFalse);
      expect(plan.actions.last.needsPartner, isTrue);
      plan.actions.last
        ..partnerId = 'S1'
        ..partnerName = 'Andrés Gómez';
      plan.actions.first.people.removeLast();
      final r = await api.applyPartnerPlan(plan.actions);
      expect(r['seguimientos'], 2);
      final enviado = sent.last['acciones'] as List;
      expect((enviado.first as Map)['personas'], [{'nombre': 'Carlos', 'telefono': ''}]);
      expect((enviado.first as Map)['fecha'], '2027-01-03');
      expect((enviado.last as Map)['socioId'], 'S1');
    });

    testWidgets('panel, ficha del socio y agregar con Gemini', (tester) async {
      tester.view.physicalSize = const Size(1080, 2400);
      tester.view.devicePixelRatio = 2.5;
      addTearDown(tester.view.reset);
      final sent = <Map<String, dynamic>>[];
      final api = fakeApi(sent);
      await tester.pumpWidget(MaterialApp(home: PartnersScreen(api: api)));
      await tester.runAsync(() => Future<void>.delayed(const Duration(milliseconds: 50)));
      await tester.pumpAndSettle();
      expect(find.text('Andrés Gómez'), findsOneWidget);
      expect(find.textContaining('120 de 200 puntos'), findsOneWidget);
      expect(find.textContaining('2 para hoy'), findsWidgets);

      await tester.tap(find.text('Andrés Gómez'));
      await tester.runAsync(() => Future<void>.delayed(const Duration(milliseconds: 50)));
      await tester.pumpAndSettle();
      expect(find.text('Carlos'), findsOneWidget);
      expect(find.text('Inscrito'), findsOneWidget);
      await tester.tap(find.text('Producción'));
      await tester.pumpAndSettle();
      expect(find.text('Puntos por mes'), findsOneWidget);
      await tester.pageBack();
      await tester.runAsync(() => Future<void>.delayed(const Duration(milliseconds: 50)));
      await tester.pumpAndSettle();

      await tester.tap(find.text('Agregar con Gemini'));
      await tester.pumpAndSettle();
      await tester.enterText(find.byType(TextField), 'agrega a carlos y julian de andres, pedro hizo 150 puntos');
      await tester.tap(find.text('Revisar'));
      await tester.runAsync(() => Future<void>.delayed(const Duration(milliseconds: 50)));
      await tester.pumpAndSettle();
      expect(find.textContaining('No dijiste de qué socio'), findsOneWidget);
      expect(find.text('Elige el socio'), findsOneWidget);
      // Sin socio no deja guardar.
      await tester.tap(find.text('Guardar todo'));
      await tester.pump();
      expect(sent.where((b) => b['accion'] == 'aplicarPlanSocios'), isEmpty);
    });
  });

  group('mejoras 8', () {
    setUpAll(() => initializeDateFormatting('es'));

    SheetsApi fake(List<Map<String, dynamic>> sent, Object? Function(Map<String, dynamic>) reply) => SheetsApi(
          const SheetsConnection(url: 'https://x', token: 't'),
          client: MockClient((req) async {
            final body = jsonDecode(req.body) as Map<String, dynamic>;
            sent.add(body);
            return http.Response.bytes(utf8.encode(jsonEncode({'ok': true, 'datos': reply(body)})), 200,
                headers: {'content-type': 'application/json; charset=utf-8'});
          }),
        );

    Future<void> settle(WidgetTester tester) async {
      await tester.runAsync(() => Future<void>.delayed(const Duration(milliseconds: 50)));
      await tester.pumpAndSettle();
    }

    void bigScreen(WidgetTester tester) {
      tester.view.physicalSize = const Size(1080, 2400);
      tester.view.devicePixelRatio = 2.5;
      addTearDown(tester.view.reset);
    }

    test('citas por confirmar, mensaje y aviso del día anterior', () {
      final t = TodayData.fromJson({
        'hoy': '2026-12-24',
        'mensajeConfirmarCita': 'Hola {nombre}, ¿confirmamos {cuando} a las {hora}?',
        'citas': [
          {'sno': '1', 'nombre': 'Ana Ruiz', 'primerNombre': 'Ana', 'cita': '2026-12-25 19:00'},
          {'sno': '2', 'nombre': 'Beto', 'cita': '2026-12-25 10:00', 'citaConfirmada': true},
          {'sno': '3', 'nombre': 'Caro', 'cita': '2026-12-24 08:00'},
          {'sno': '4', 'nombre': 'Dani', 'cita': '2026-12-28 08:00'},
          {'sno': '5', 'nombre': 'Eva', 'cita': '2026-12-24 20:00'},
        ],
        'recompras': [
          {'clave': 's:7', 'nombre': 'Ana Ruiz', 'ultima': '2026-11-20', 'dias': 34, 'producto': 'Café', 'telefono': '+57 300', 'mensaje': 'Hola Ana'},
        ],
      });
      final list = t.appointmentsToConfirm(DateTime(2026, 12, 24, 9));
      expect(list.map((c) => c.name), ['Ana Ruiz', 'Eva']);
      final m = confirmMessage(t.confirmTemplate, list.first, t.today).replaceAll(RegExp(r'[\u00a0\u202f]'), ' ');
      expect(m, 'Hola Ana, ¿confirmamos de mañana a las 7:00 p. m.?');
      expect(confirmMessage('', list.last, t.today), contains('de hoy'));
      expect(t.repurchases.single.lastSaleIso, '2026-11-20');
      expect(t.repurchases.single.days, 34);
      expect(SheetsReminders.dayBeforeReminder(DateTime(2026, 12, 26, 19), DateTime(2026, 12, 24, 9)), DateTime(2026, 12, 25, 18));
      expect(SheetsReminders.dayBeforeReminder(DateTime(2026, 12, 25, 19), DateTime(2026, 12, 24, 19)), isNull);
      final n = NoteSuggestion.fromJson({'resultado': 'contesto', 'estado': 'Agendado', 'cita': '2026-12-29 19:00'});
      expect(n.appointment, DateTime(2026, 12, 29, 19));
    });

    test('ranking y texto de la competencia', () {
      final rows = [
        for (final r in [
          {'id': 'S1', 'nombre': 'Andrés', 'puntos': 120, 'inscritos': 0, 'seguimientos': 3},
          {'id': 'S2', 'nombre': 'Pedro', 'puntos': 80, 'inscritos': 2, 'seguimientos': 5},
          {'id': 'S3', 'nombre': 'Luisa', 'puntos': 0, 'inscritos': 0, 'seguimientos': 0},
        ])
          CompetitionRow.fromJson(r),
      ];
      expect(competitionRanking(rows, CompetitionCategory.points).map((r) => r.name), ['Andrés', 'Pedro']);
      expect(competitionRanking(rows, CompetitionCategory.signups).map((r) => r.name), ['Pedro']);
      final text = competitionText('2026-12', CompetitionCategory.followUps,
          competitionRanking(rows, CompetitionCategory.followUps));
      expect(text, contains('🥇 Pedro: 5 seguimientos'));
      expect(text, contains('🥈 Andrés: 3 seguimientos'));
      expect(text, isNot(contains('Luisa')));
    });

    test('socio con patrocinador y plan de Gemini con "entró con"', () {
      final p = Partner.fromJson({'id': 'S2', 'nombre': 'Pedro', 'socioDe': 'S1', 'socioDeNombre': 'Andrés',
        'resumen': {'equipo': 1, 'equipoTotal': 2, 'mesGrupo': {'puntos': 200}}});
      expect(p.direct, isFalse);
      expect(p.summary.teamTotal, 2);
      expect(p.summary.groupMonth.points, 200);
      final a = PartnerPlanAction.fromJson({'tipo': 'socio', 'nombre': 'Luisa', 'socioDe': '', 'socioDeNombre': 'Pedro',
        'socioDeNuevo': true, 'id': ''});
      final j = a.toJson(isoDate);
      expect(j['socioDeNombre'], 'Pedro');
      expect(j['socioDeNuevo'], isTrue);
    });

    testWidgets('competencia: cambia de categoría', (tester) async {
      bigScreen(tester);
      final sent = <Map<String, dynamic>>[];
      final api = fake(sent, (b) => {
            'mes': '2026-12',
            'socios': [
              {'id': 'S1', 'nombre': 'Andrés', 'puntos': 120, 'inscritos': 0, 'seguimientos': 3},
              {'id': 'S2', 'nombre': 'Pedro', 'puntos': 80, 'inscritos': 2, 'seguimientos': 5},
            ],
          });
      await tester.pumpWidget(MaterialApp(home: CompetitionScreen(api: api, now: DateTime(2026, 12, 24))));
      await settle(tester);
      expect(sent.single['accion'], 'competencia');
      expect(sent.single['mes'], '2026-12');
      expect(find.text('120 pts'), findsOneWidget);
      await tester.tap(find.text('Inscritos'));
      await tester.pumpAndSettle();
      expect(find.text('2 inscritos'), findsOneWidget);
      expect(find.text('Andrés'), findsNothing);
      await tester.tap(find.text('Mes pasado'));
      await settle(tester);
      expect(sent.last['mes'], '2026-11');
    });

    testWidgets('plan de rango', (tester) async {
      bigScreen(tester);
      final sent = <Map<String, dynamic>>[];
      final api = fake(sent, (b) => {
            'rango': 'Plata',
            'requisitos': {'personal': 100, 'grupo': 500, 'activos': 2, 'umbral': 100},
            'plan': {
              'personal': 60, 'grupo': 260, 'activos': 1, 'diasRestantes': 7, 'semanasRestantes': 1,
              'faltan': {'personal': 40, 'grupo': 240, 'activos': 1}, 'porSemana': {'personal': 40, 'grupo': 240},
              'cumple': false,
              'aportes': [{'nombre': 'Andrés', 'puntos': 120, 'porcentaje': 46, 'directo': true}],
              'cercaDeActivo': [{'nombre': 'Marta', 'puntos': 60, 'faltan': 40}],
            },
            'misPuntos': [{'fecha': '2026-12-20', 'cantidad': 60, 'notas': 'pedido'}],
          });
      await tester.pumpWidget(MaterialApp(home: RankPlanScreen(api: api)));
      await settle(tester);
      expect(find.text('Rumbo a Plata'), findsOneWidget);
      expect(find.text('60 de 100 pts'), findsOneWidget);
      expect(find.text('1 de 2 socios'), findsOneWidget);
      expect(find.textContaining('Faltan 240 pts'), findsOneWidget);
      expect(find.text('Marta'), findsOneWidget);
    });

    Finder selectable(String text) =>
        find.byWidgetPredicate((w) => w is SelectableText && w.data == text);

    testWidgets('me dijo…: responde y guarda la que sirvió', (tester) async {
      bigScreen(tester);
      final sent = <Map<String, dynamic>>[];
      final api = fake(sent, (b) => switch (b['accion']) {
            'objeciones' => [{'fila': 2, 'objecion': 'Eso es pirámide', 'respuesta': 'Te entiendo…', 'veces': 4}],
            'responderObjecion' => {
                'respuestas': ['Te entiendo, Ana. ¿Qué te preocupa?', 'Claro.', '¿Y si lo vemos juntos?'],
                'parecidas': [],
              },
            _ => {'ok': true},
          });
      final c = SheetContact.fromJson({'sno': '7', 'fila': 9, 'nombre': 'Ana Ruiz', 'primerNombre': 'Ana', 'telefono': '+57 300 111 2233'});
      await tester.pumpWidget(MaterialApp(home: ObjectionsScreen(api: api, contact: c)));
      await settle(tester);
      expect(find.text('Me dijo Ana…'), findsOneWidget);
      expect(selectable('Te entiendo…'), findsOneWidget);
      await tester.enterText(find.byType(TextField), 'no tengo plata');
      await tester.tap(find.text('¿Qué le respondo?'));
      await settle(tester);
      expect(sent.last['sno'], '7');
      expect(selectable('Te entiendo, Ana. ¿Qué te preocupa?'), findsOneWidget);
      await tester.tap(find.text('Me sirvió').first);
      await settle(tester);
      final g = sent.firstWhere((b) => b['accion'] == 'guardarObjecion');
      expect(g['objecion'], 'no tengo plata');
      expect(g['respuesta'], 'Te entiendo, Ana. ¿Qué te preocupa?');
      expect(find.text('Guardada'), findsOneWidget);
    });

    testWidgets('tarjetas de Hoy: confirmar cita y recompra', (tester) async {
      bigScreen(tester);
      final sent = <Map<String, dynamic>>[];
      final api = fake(sent, (b) => b['accion'] == 'confirmarCita'
          ? {'contacto': {'sno': '1', 'nombre': 'Ana Ruiz', 'citaConfirmada': true}}
          : {'ok': true});
      final data = TodayData.fromJson({
        'hoy': '2026-12-24',
        'citas': [{'sno': '1', 'fila': 3, 'nombre': 'Ana Ruiz', 'cita': '2026-12-25 19:00'}],
        'recompras': [{'clave': 'n:jorge', 'nombre': 'Don Jorge', 'ultima': '2026-11-28', 'dias': 26, 'producto': 'Cocoa'}],
      });
      var reloads = 0;
      await tester.pumpWidget(MaterialApp(
        home: Scaffold(
          body: ListView(children: [
            ConfirmAppointmentsCard(api: api, data: data, onChanged: () => reloads++, now: DateTime(2026, 12, 24, 9)),
            RepurchaseCard(api: api, items: data.repurchases, onChanged: () => reloads++),
          ]),
        ),
      ));
      expect(find.text('Confirma tus citas'), findsOneWidget);
      expect(find.text('Don Jorge'), findsOneWidget);
      expect(find.textContaining('Cocoa · hace 26 días'), findsOneWidget);
      await tester.tap(find.text('Confirmó'));
      await settle(tester);
      expect(sent.last['accion'], 'confirmarCita');
      expect(sent.last['sno'], '1');
      await tester.tap(find.byType(PopupMenuButton<String>));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Ya compró / no quiere'));
      await settle(tester);
      expect(sent.last['accion'], 'recompra');
      expect(sent.last['clave'], 'n:jorge');
      expect(sent.last['ultima'], '2026-11-28');
      expect(sent.last['accion'] == 'recompra' ? sent.last['dias'] : null, 5);
      expect(reloads, 2);
    });

    testWidgets('el panel muestra solo los socios directos', (tester) async {
      bigScreen(tester);
      final api = fake([], (b) => {
            'hoy': '2026-12-24',
            'socios': [
              {'id': 'S1', 'nombre': 'Andrés', 'resumen': {'equipoTotal': 1, 'mesGrupo': {'puntos': 200}}},
              {'id': 'S2', 'nombre': 'Pedro', 'socioDe': 'S1', 'socioDeNombre': 'Andrés', 'resumen': {}},
            ],
            'totales': {},
          });
      await tester.pumpWidget(MaterialApp(home: PartnersScreen(api: api)));
      await settle(tester);
      expect(find.text('Andrés'), findsOneWidget);
      expect(find.text('Pedro'), findsNothing);
      expect(find.textContaining('1 en su equipo · 200 pts del grupo'), findsOneWidget);
    });
  });

  group('mejoras 9', () {
    setUpAll(() => initializeDateFormatting('es'));

    SheetsApi fake(List<Map<String, dynamic>> sent, Object? Function(Map<String, dynamic>) reply) => SheetsApi(
          const SheetsConnection(url: 'https://x', token: 't'),
          client: MockClient((req) async {
            final body = jsonDecode(req.body) as Map<String, dynamic>;
            sent.add(body);
            return http.Response.bytes(utf8.encode(jsonEncode({'ok': true, 'datos': reply(body)})), 200,
                headers: {'content-type': 'application/json; charset=utf-8'});
          }),
        );

    Future<void> settle(WidgetTester tester) async {
      await tester.runAsync(() => Future<void>.delayed(const Duration(milliseconds: 50)));
      await tester.pumpAndSettle();
    }

    void bigScreen(WidgetTester tester) {
      tester.view.physicalSize = const Size(1080, 2400);
      tester.view.devicePixelRatio = 2.5;
      addTearDown(tester.view.reset);
    }

    test('nombres y teléfonos para referidos', () {
      final p = parsePeopleLines('Rita Ruiz 300 111 2233\nSaúl\n, \n Marta - +57 310 555 6677; Luis, Ana 3201234567');
      expect(p.map((x) => '${x.name}|${x.phone}'),
          ['Rita Ruiz|300 111 2233', 'Saúl|', 'Marta|+57 310 555 6677', 'Luis|', 'Ana|3201234567']);
    });

    test('Hoy trae clientes, inventario bajo y socios quietos; texto del testimonio', () {
      final t = TodayData.fromJson({
        'hoy': '2026-12-24',
        'postVenta': [
          {'clave': 's:7|2026-12-20', 'nombre': 'Ana', 'sno': '7', 'fila': 9, 'producto': 'Café', 'fecha': '2026-12-20', 'dias': 4},
        ],
        'pedirReferidos': [
          {'clave': 'n:jorge|2026-12-10', 'nombre': 'Jorge', 'tipo': 'Inscripción', 'dias': 14},
        ],
        'inventarioBajo': [
          {'producto': 'Café 3 en 1', 'cantidad': 1, 'minimo': 2},
        ],
        'sociosQuietos': 2,
      });
      expect(t.postSale.single.row, 9);
      expect(t.postSale.single.date, DateTime(2026, 12, 20));
      expect(t.askReferrals.single.type, 'Inscripción');
      expect(t.lowStock.single.low, isTrue);
      expect(t.quietPartners, 2);
      expect(const Testimonial(who: 'Rosa', text: 'Ya no me canso', link: 'https://y').shareText,
          '"Ya no me canso" — Rosa\nhttps://y');
      expect(const Testimonial(who: 'Rosa', link: 'https://y').shareText, 'Testimonio de Rosa\nhttps://y');
    });

    test('segmento que más funciona y mensaje del viaje', () {
      final list = [
        const SegmentFunnel(segment: 'Mamá', interestRate: 20, signupRate: 8),
        const SegmentFunnel(segment: 'Deportista', interestRate: 30, signupRate: 2),
        const SegmentFunnel(segment: 'Familia', interestRate: 5, signupRate: 0),
        const SegmentFunnel(segment: 'Nuevo', interestRate: 90, signupRate: 50, fewData: true),
      ];
      final i = segmentInsight(list);
      expect(i.best!.segment, 'Mamá');
      expect(i.worst!.segment, 'Familia');
      expect(segmentInsight([list.last]).best, isNull);
      final c = SheetContact.fromJson({'sno': '1', 'nombre': 'Laura Gómez', 'primerNombre': 'Laura'});
      final today = DateTime(2026, 12, 24);
      expect(travelMessage('Hola {nombre}, voy a {ciudad} {fecha}', c, 'Cartago', DateTime(2026, 12, 25), today),
          'Hola Laura, voy a Cartago mañana');
      expect(travelMessage('{fecha}', c, 'X', null, today), 'en estos días');
      expect(travelMessage('{fecha}', c, 'X', DateTime(2026, 12, 28), today), 'el lunes 28 de diciembre');
    });

    testWidgets('tarjeta de clientes: le fue bien y referidos', (tester) async {
      bigScreen(tester);
      final sent = <Map<String, dynamic>>[];
      final api = fake(sent, (b) => switch (b['accion']) {
            'agregarReferidos' => {
                'agregados': [
                  {'sno': '20', 'nombre': 'Rita Ruiz'},
                  {'sno': '21', 'nombre': 'Saúl'},
                ],
                'errores': [],
              },
            _ => {'ok': true},
          });
      final data = TodayData.fromJson({
        'hoy': '2026-12-24',
        'postVenta': [
          {'clave': 's:7|2026-12-20', 'nombre': 'Ana', 'sno': '7', 'fila': 9, 'producto': 'Café', 'dias': 4, 'telefono': '+57 300', 'mensaje': 'Hola Ana'},
        ],
        'pedirReferidos': [
          {'clave': 's:8|2026-12-10', 'nombre': 'Jorge', 'sno': '8', 'fila': 10, 'tipo': 'Venta', 'producto': 'Cocoa', 'dias': 14},
        ],
      });
      var reloads = 0;
      await tester.pumpWidget(MaterialApp(
        home: Scaffold(body: ListView(children: [ClientNoticesCard(api: api, data: data, onChanged: () => reloads++)])),
      ));
      expect(find.text('¿Cómo le fue?'), findsOneWidget);
      expect(find.text('Café · compró hace 4 días'), findsOneWidget);
      expect(find.text('Cocoa · hace 14 días'), findsOneWidget);

      await tester.tap(find.byTooltip('¿Cómo le fue?'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Le fue bien ⭐'));
      await settle(tester);
      expect(sent.last['accion'], 'marcarCliente');
      expect(sent.last['lista'], 'postventa');
      expect(sent.last['resultado'], 'bien');
      expect(sent.last['clave'], 's:7|2026-12-20');
      expect(find.textContaining('le fue bien'), findsOneWidget);
      await tester.tap(find.text('Ahora no'));
      await tester.pumpAndSettle();
      expect(reloads, 1);

      await tester.tap(find.byTooltip('Referidos'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Me dio referidos'));
      await tester.pumpAndSettle();
      expect(find.text('Referidos de Jorge'), findsOneWidget);
      await tester.enterText(find.byType(TextField), 'Rita Ruiz 300 111 2233\nSaúl');
      await tester.pump();
      await tester.tap(find.text('Agregar 2'));
      await settle(tester);
      final add = sent.firstWhere((b) => b['accion'] == 'agregarReferidos');
      expect(add['sno'], '8');
      expect(add['personas'], [
        {'nombre': 'Rita Ruiz', 'telefono': '300 111 2233'},
        {'nombre': 'Saúl', 'telefono': ''},
      ]);
      expect(sent.last['accion'], 'marcarCliente');
      expect(sent.last['lista'], 'referidos');
      expect(sent.last['resultado'], 'pedido');
      expect(reloads, 2);
    });

    testWidgets('inventario: llegó pedido y aviso de que se acaba', (tester) async {
      bigScreen(tester);
      final sent = <Map<String, dynamic>>[];
      final api = fake(sent, (b) => switch (b['accion']) {
            'inventario' => {
                'items': [
                  {'producto': 'Café 3 en 1', 'cantidad': 1, 'minimo': 2, 'bajo': true},
                  {'producto': 'Cocoa', 'cantidad': 8, 'minimo': 2, 'bajo': false},
                ],
                'sugeridos': ['Té verde'],
              },
            'ajustarInventario' => {'producto': 'Cocoa', 'cantidad': 7, 'minimo': 2, 'bajo': false},
            _ => {'ok': true},
          });
      await tester.pumpWidget(MaterialApp(home: InventoryScreen(api: api)));
      await settle(tester);
      expect(find.textContaining('Quedan 1 · aviso en 2'), findsOneWidget);
      expect(find.byIcon(Icons.warning_amber_rounded), findsOneWidget);
      expect(find.text('Té verde'), findsOneWidget);
      await tester.tap(find.byTooltip('Una menos').last);
      await settle(tester);
      final adj = sent.firstWhere((b) => b['accion'] == 'ajustarInventario');
      expect(adj['producto'], 'Cocoa');
      expect(adj['cambio'], -1);
      expect(adj.containsKey('cantidad'), isFalse);
    });

    testWidgets('modo viaje: elige ciudad y avisa', (tester) async {
      bigScreen(tester);
      final sent = <Map<String, dynamic>>[];
      final api = fake(sent, (b) => switch (b['accion']) {
            'ciudades' => [
                {'ciudad': 'Cartago', 'total': 4},
                {'ciudad': 'Pereira', 'total': 1},
              ],
            'viaje' => {
                'total': 2,
                'contactos': [
                  {'sno': '1', 'fila': 2, 'nombre': 'Laura', 'estado': 'Interesado', 'telefono': '+57 300'},
                  {'sno': '2', 'fila': 3, 'nombre': 'Ana', 'estado': 'Pendiente'},
                ],
              },
            _ => {},
          });
      await tester.pumpWidget(MaterialApp(home: TravelScreen(api: api, now: DateTime(2026, 12, 24))));
      await settle(tester);
      await tester.tap(find.text('Cartago (4)'));
      await settle(tester);
      expect(sent.last['accion'], 'viaje');
      expect(sent.last['ciudad'], 'Cartago');
      expect(find.text('Viaje a Cartago'), findsOneWidget);
      expect(find.textContaining('2 contactos, los más prometedores primero'), findsOneWidget);
      expect(find.text('Interesado'), findsOneWidget);
      expect(find.byTooltip('Avisarle por WhatsApp'), findsOneWidget);
    });

    testWidgets('qué contacto te funciona y socios quietos', (tester) async {
      bigScreen(tester);
      final api = fake([], (b) => switch (b['accion']) {
            'segmentos' => {
                'segmentos': [
                  {'segmento': 'Mamá', 'total': 30, 'contactados': 20, 'contestaron': 10, 'interesados': 4, 'inscritos': 2,
                    'tasaContesto': 50, 'tasaInteres': 20, 'tasaInscrito': 10},
                  {'segmento': 'Familia', 'total': 15, 'contactados': 12, 'contestaron': 3, 'interesados': 1, 'inscritos': 0,
                    'tasaContesto': 25, 'tasaInteres': 8, 'tasaInscrito': 0},
                ],
              },
            'sociosQuietos' => {
                'quietos': [
                  {'id': 'S1', 'nombre': 'Andrés', 'diasQuieto': 40, 'escrito': '2026-12-20'},
                  {'id': 'S2', 'nombre': 'Pedro', 'diasQuieto': 35},
                ],
                'volvieron': [
                  {'id': 'S3', 'nombre': 'Luisa'},
                ],
                'dias': 30,
              },
            _ => {},
          });
      await tester.pumpWidget(MaterialApp(home: SegmentsScreen(api: api)));
      await settle(tester);
      expect(find.textContaining('Te funciona más "Mamá"'), findsOneWidget);
      expect(find.textContaining('El que menos: "Familia"'), findsOneWidget);

      await tester.pumpWidget(MaterialApp(
        home: Scaffold(body: ListView(children: [QuietPartnersCard(api: api, onOpen: (_, _) {})])),
      ));
      await settle(tester);
      expect(find.text('Socios quietos'), findsOneWidget);
      expect(find.text('¡Volvió a moverse después de tu mensaje!'), findsOneWidget);
      expect(find.textContaining('aún quieto (40 días)'), findsOneWidget);
      expect(find.text('35 días sin moverse'), findsOneWidget);
      expect(find.text('Otra vez'), findsOneWidget);
      expect(find.text('Escribirle'), findsOneWidget);
    });
  });

  group('próximas acciones', () {
    setUpAll(() => initializeDateFormatting('es'));

    SheetsApi fake(List<Map<String, dynamic>> sent, Object? Function(Map<String, dynamic>) reply) => SheetsApi(
          const SheetsConnection(url: 'https://x', token: 't'),
          client: MockClient((req) async {
            final body = jsonDecode(req.body) as Map<String, dynamic>;
            sent.add(body);
            return http.Response.bytes(utf8.encode(jsonEncode({'ok': true, 'datos': reply(body)})), 200,
                headers: {'content-type': 'application/json; charset=utf-8'});
          }),
        );

    Future<void> settle(WidgetTester tester) async {
      await tester.runAsync(() => Future<void>.delayed(const Duration(milliseconds: 50)));
      await tester.pumpAndSettle();
    }

    String clean(String s) => s.replaceAll(RegExp(r'[\u00a0\u202f]'), ' ');

    test('cuándo toca cada acción', () {
      final today = DateTime(2026, 12, 24);
      NextAction a(String f, [String h = '']) => NextAction.fromJson({'id': 'A', 'fecha': f, 'hora': h, 'texto': 'x'});
      expect(actionWhen(a('2026-12-24'), today), 'Hoy');
      expect(clean(actionWhen(a('2026-12-25', '19:30'), today)), 'Mañana · ${clean(timeLabel(DateTime(2026, 12, 25, 19, 30)))}');
      expect(actionWhen(a('2026-12-23'), today), 'Atrasada: Ayer');
      expect(actionWhen(a('2026-12-21'), today), startsWith('Atrasada: lun'));
      expect(a('2026-12-23').overdue(today), isTrue);
      expect(a('2026-12-24').overdue(today), isFalse);
      expect(a('2026-12-25', '07:05').when, DateTime(2026, 12, 25, 7, 5));
      final t = TodayData.fromJson({
        'hoy': '2026-12-24',
        'acciones': [
          {'id': 'A1', 'fecha': '2026-12-24', 'texto': 'Llamar', 'sno': '7', 'contacto': 'Laura', 'telefono': '+57 300'},
        ],
      });
      expect(t.actions.single.contactName, 'Laura');
    });

    testWidgets('en la ficha: agregar una acción con fecha y marcarla hecha', (tester) async {
      tester.view.physicalSize = const Size(1080, 2400);
      tester.view.devicePixelRatio = 2.5;
      addTearDown(tester.view.reset);
      final sent = <Map<String, dynamic>>[];
      var created = false;
      final api = fake(sent, (b) => switch (b['accion']) {
            'acciones' => {
                'pendientes': [
                  {'id': 'A1', 'fecha': '2026-12-23', 'texto': 'Enviarle el video', 'sno': '7', 'fila': 9},
                  if (created) {'id': 'A2', 'fecha': '2026-12-27', 'texto': 'Llamar', 'sno': '7', 'fila': 9},
                ],
                'hechas': [],
              },
            'guardarAccion' => () {
                created = true;
                return {'accion': {'id': 'A2', 'fecha': b['fecha'], 'hora': b['hora'], 'texto': b['texto'], 'sno': '7'}};
              }(),
            _ => {'ok': true},
          });
      final c = SheetContact.fromJson({'sno': '7', 'fila': 9, 'nombre': 'Laura Gómez', 'primerNombre': 'Laura'});
      var changes = 0;
      await tester.pumpWidget(MaterialApp(
        home: Scaffold(
          body: ListView(children: [
            ContactActionsCard(api: api, contact: c, now: DateTime(2026, 12, 24, 10), onChanged: () => changes++),
          ]),
        ),
      ));
      await settle(tester);
      expect(sent.first['accion'], 'acciones');
      expect(sent.first['sno'], '7');
      expect(find.text('Enviarle el video'), findsOneWidget);
      expect(find.text('Atrasada: Ayer'), findsOneWidget);

      await tester.tap(find.text('Agregar acción'));
      await tester.pumpAndSettle();
      expect(find.text('Próxima acción con Laura'), findsOneWidget);
      await tester.tap(find.widgetWithText(ChoiceChip, 'Llamar'));
      await tester.tap(find.widgetWithText(ChoiceChip, 'En 3 días'));
      await tester.pump();
      await tester.tap(find.text('Guardar'));
      await settle(tester);
      final save = sent.firstWhere((b) => b['accion'] == 'guardarAccion');
      expect(save['texto'], 'Llamar');
      expect(save['fecha'], '2026-12-27');
      expect(save['hora'], '');
      expect(save['sno'], '7');
      expect(save['fila'], 9);
      expect(find.text('Llamar'), findsOneWidget);

      await tester.tap(find.byType(Checkbox).first);
      await settle(tester);
      final done = sent.lastWhere((b) => b['accion'] == 'hacerAccion');
      expect(done['id'], 'A1');
      expect(done['hecha'], isTrue);
      expect(changes, 1);

      await tester.tap(find.byTooltip('Opciones de la acción').first);
      await tester.pumpAndSettle();
      await tester.tap(find.text('Pasar a mañana'));
      await settle(tester);
      final moved = sent.lastWhere((b) => b['accion'] == 'guardarAccion');
      expect(moved['id'], 'A1');
      expect(moved['fecha'], '2026-12-25');
      expect(moved.containsKey('sno'), isFalse);
    });

    testWidgets('Hoy muestra las acciones con el nombre del contacto', (tester) async {
      final api = fake([], (b) => {'ok': true});
      final t = TodayData.fromJson({
        'hoy': '2026-12-24',
        'acciones': [
          {'id': 'A1', 'fecha': '2026-12-22', 'texto': 'Llamar', 'sno': '7', 'contacto': 'Laura', 'telefono': '+57 300'},
          {'id': 'A2', 'fecha': '2026-12-24', 'hora': '18:00', 'texto': 'Enviar video', 'sno': '8', 'contacto': 'Ana'},
        ],
      });
      await tester.pumpWidget(MaterialApp(
        home: Scaffold(
          body: ListView(children: [
            TodayActionsCard(api: api, actions: t.actions, today: t.today, onChanged: () {}, onOpenContact: (_) {}),
          ]),
        ),
      ));
      expect(find.text('Tus acciones de hoy'), findsOneWidget);
      expect(find.text('1 atrasada'), findsOneWidget);
      expect(find.text('Laura: Llamar'), findsOneWidget);
      expect(find.text('Ana: Enviar video'), findsOneWidget);
      expect(find.byTooltip('WhatsApp'), findsOneWidget);
    });
  });

  testWidgets('sesión de llamadas: borrar un contacto pasa al siguiente', (tester) async {
    final sent = <Map<String, dynamic>>[];
    final api = SheetsApi(
      const SheetsConnection(url: 'https://x', token: 't'),
      client: MockClient((req) async {
        sent.add(jsonDecode(req.body) as Map<String, dynamic>);
        return http.Response.bytes(utf8.encode(jsonEncode({'ok': true, 'datos': {'ok': true}})), 200,
            headers: {'content-type': 'application/json; charset=utf-8'});
      }),
    );
    final list = [
      SheetContact.fromJson({'sno': '1', 'fila': 2, 'nombre': 'Laura', 'telefono': '+57 300'}),
      SheetContact.fromJson({'sno': '2', 'fila': 3, 'nombre': 'Ana', 'telefono': '+57 301'}),
    ];
    await tester.pumpWidget(MaterialApp(home: CallSessionScreen(api: api, contacts: list)));
    expect(find.text('1 de 2'), findsOneWidget);
    await tester.tap(find.byTooltip('Borrar contacto'));
    await tester.pumpAndSettle();
    expect(find.text('¿Borrar a Laura?'), findsOneWidget);
    await tester.tap(find.text('Borrar'));
    await tester.runAsync(() => Future<void>.delayed(const Duration(milliseconds: 50)));
    await tester.pumpAndSettle();
    expect(sent.single['accion'], 'borrar');
    expect(sent.single['sno'], '1');
    expect(sent.single['fila'], 2);
    expect(find.text('Ana'), findsOneWidget);
    expect(find.text('1 de 1'), findsOneWidget);
  });

  group('sesión sigue donde quedó y seguimientos aparte', () {
    setUpAll(() => initializeDateFormatting('es'));
    setUp(() => SharedPreferences.setMockInitialValues({}));

    final today = DateTime(2026, 12, 29);
    SheetContact c(String sno, String name, {String last = '', String status = 'Pendiente', String answered = '', String notes = ''}) =>
        SheetContact.fromJson({
          'sno': sno, 'fila': int.parse(sno) + 1, 'nombre': name, 'telefono': '+57 30$sno',
          'ultimoContacto': last, 'estado': status, 'fechaContesto': answered, 'notas': notes,
        });

    test('quita los ya marcados hoy y deja de últimos los saltados', () async {
      final list = [c('1', 'A', last: '2026-12-29'), c('2', 'B'), c('3', 'C'), c('4', 'D', last: '2026-12-20'), c('5', 'E')];
      expect(SessionMemory.order(list, today, done: {'3'}, skipped: {'2'}).map((x) => x.name), ['D', 'E', 'B']);
      await SessionMemory.markDone(today, '5');
      await SessionMemory.markSkipped(today, '4');
      final m = await SessionMemory.load(today);
      expect(m.done, {'5'});
      expect(m.skipped, {'4'});
      // Al día siguiente empieza de cero.
      final next = await SessionMemory.load(today.add(const Duration(days: 1)));
      expect(next.done, isEmpty);
      expect(hasAnswered(c('9', 'X', status: 'Respondió')), isTrue);
      expect(hasAnswered(c('9', 'X', answered: '2026-12-04')), isTrue);
      expect(hasAnswered(c('9', 'X')), isFalse);
      expect(lastNote(c('9', 'X', notes: 'uno\n\n04/12 dos  \n')), '04/12 dos');
    });

    testWidgets('saltar queda guardado para la próxima sesión', (tester) async {
      final api = SheetsApi(const SheetsConnection(url: 'https://x', token: 't'),
          client: MockClient((req) async => http.Response('{}', 200)));
      await tester.pumpWidget(MaterialApp(
        home: CallSessionScreen(api: api, contacts: [c('1', 'Laura'), c('2', 'Ana')], today: today),
      ));
      await tester.tap(find.text('Saltar'));
      await tester.runAsync(() => Future<void>.delayed(const Duration(milliseconds: 50)));
      await tester.pumpAndSettle();
      expect(find.text('Ana'), findsOneWidget);
      final m = await tester.runAsync(() => SessionMemory.load(today));
      expect(m!.skipped, {'1'});
    });

    testWidgets('el panel de seguimientos separa a los que contestaron', (tester) async {
      tester.view.physicalSize = const Size(1080, 2400);
      tester.view.devicePixelRatio = 2.5;
      addTearDown(tester.view.reset);
      final api = SheetsApi(const SheetsConnection(url: 'https://x', token: 't'),
          client: MockClient((req) async => http.Response('{}', 200)));
      final data = TodayData.fromJson({
        'hoy': '2026-12-29',
        'seguimientos': [
          {'sno': '1', 'nombre': 'Gabriel', 'estado': 'Respondió', 'fechaContesto': '2026-12-04',
            'proximoPaso': 'Preguntar si quiere la presentación', 'notas': '07/12 Le expliqué; aún sin leer'},
          {'sno': '2', 'nombre': 'Rita', 'estado': 'Pendiente', 'noContesto': 2},
          {'sno': '3', 'nombre': 'Ya llamado', 'estado': 'Respondió', 'ultimoContacto': '2026-12-29'},
        ],
      });
      await tester.pumpWidget(MaterialApp(home: FollowUpsScreen(api: api, initial: data)));
      await tester.runAsync(() => Future<void>.delayed(const Duration(milliseconds: 50)));
      await tester.pumpAndSettle();
      expect(find.text('Llamar seguimientos (2)'), findsOneWidget);
      expect(find.text('Contestaron (1)'), findsOneWidget);
      expect(find.text('Aún sin respuesta (1)'), findsOneWidget);
      expect(find.text('07/12 Le expliqué; aún sin leer'), findsOneWidget);
      expect(find.textContaining('Preguntar si quiere la presentación'), findsOneWidget);
      expect(find.text('Ya llamado'), findsNothing);
    });
  });
}
