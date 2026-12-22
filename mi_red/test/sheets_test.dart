import 'package:flutter_test/flutter_test.dart';
import 'package:mi_red/sheets/sheets_api.dart';
import 'package:mi_red/sheets/sheets_models.dart';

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
}
