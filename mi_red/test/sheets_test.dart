import 'package:flutter_test/flutter_test.dart';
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
}
