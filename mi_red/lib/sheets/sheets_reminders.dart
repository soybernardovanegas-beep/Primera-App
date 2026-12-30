import 'package:flutter/material.dart';
import 'package:intl/intl.dart';
import 'package:shared_preferences/shared_preferences.dart';

import '../services/notification_service.dart';
import 'progress_screen.dart' show GoalsStore;
import 'sheets_models.dart';

/// Recordatorios en el teléfono de Mi Red Sheets: uno diario con el bloque
/// y los seguimientos, y por cada cita uno el día anterior (6 p. m., para
/// pedir la confirmación) y otro 1 hora antes.
class SheetsReminders {
  static const _dailyKey = 'sheets_recordatorio_diario';
  static const _timeKey = 'sheets_recordatorio_minutos';
  static const _appointmentsKey = 'sheets_aviso_citas';
  static const _scheduledKey = 'sheets_avisos_citas_ids';

  static const _todayId = 910001;
  static const _dailyId = 910002;
  static const _weeklyId = 910003;

  static Future<({bool daily, TimeOfDay time, bool appointments})> load() async {
    final prefs = await SharedPreferences.getInstance();
    final minutes = prefs.getInt(_timeKey) ?? 8 * 60;
    return (
      daily: prefs.getBool(_dailyKey) ?? false,
      time: TimeOfDay(hour: minutes ~/ 60, minute: minutes % 60),
      appointments: prefs.getBool(_appointmentsKey) ?? false,
    );
  }

  static Future<void> save({bool? daily, TimeOfDay? time, bool? appointments}) async {
    final prefs = await SharedPreferences.getInstance();
    if (daily != null) await prefs.setBool(_dailyKey, daily);
    if (time != null) await prefs.setInt(_timeKey, time.hour * 60 + time.minute);
    if (appointments != null) await prefs.setBool(_appointmentsKey, appointments);
    if ((daily ?? false) || (appointments ?? false)) {
      await NotificationService.instance.requestPermission();
    }
  }

  /// Reprograma los avisos con los datos de "Hoy" (cada vez que se cargan).
  static Future<void> sync(TodayData data) async {
    final settings = await load();
    final n = NotificationService.instance;
    await n.cancelId(_todayId);
    await n.cancelId(_dailyId);
    if (settings.daily) {
      final now = DateTime.now();
      final at = DateTime(now.year, now.month, now.day, settings.time.hour, settings.time.minute);
      final pending = data.block.where((c) => !c.contactedOn(data.today)).length;
      final follow = data.followUps.where((c) => !c.contactedOn(data.today)).length;
      final birthdays = data.birthdays.where((c) => c.daysToBirthday == 0).toList();
      // Hoy, con los números reales (si la hora no ha pasado).
      await n.scheduleAt(
        id: _todayId,
        title: 'Mi Red: tu día',
        body: 'Tienes $pending en el bloque y $follow '
            '${follow == 1 ? 'seguimiento' : 'seguimientos'}.'
            '${birthdays.isEmpty ? '' : ' 🎂 Hoy cumple ${birthdays.map((c) => c.firstName.isEmpty ? c.name : c.firstName).join(', ')}.'}',
        when: at,
      );
      // Desde mañana, todos los días (el bloque se arma cada madrugada).
      await n.scheduleDaily(
        id: _dailyId,
        title: 'Mi Red: tu día',
        body: 'Tu bloque de ${data.blockSize} prospectos está listo. '
            'Abre Mi Red para ver tus seguimientos.',
        first: at.add(const Duration(days: 1)),
      );
      // Cada lunes, el plan de la semana.
      final goals = await GoalsStore.load();
      final days = await GoalsStore.workDays();
      final monday = DateTime(now.year, now.month, now.day)
          .add(Duration(days: 8 - now.weekday)); // el próximo lunes
      await n.scheduleWeekly(
        id: _weeklyId,
        title: 'Mi Red: plan de la semana',
        body: 'Meta: ${goals.contacts * days} contactos esta semana, '
            '${goals.contacts} por día. ¡Arranquemos!',
        first: DateTime(monday.year, monday.month, monday.day, settings.time.hour, settings.time.minute),
      );
    } else {
      await n.cancelId(_weeklyId);
    }
    await _syncAppointments(settings.appointments ? data.appointments : const []);
  }

  static int _idFor(SheetContact c) => 920000 + (int.tryParse(c.sno) ?? c.row) % 70000;
  static int _dayBeforeIdFor(SheetContact c) => 1000000 + (int.tryParse(c.sno) ?? c.row) % 70000;

  static Future<void> _syncAppointments(List<SheetContact> contacts) async {
    final prefs = await SharedPreferences.getInstance();
    final n = NotificationService.instance;
    for (final id in prefs.getStringList(_scheduledKey) ?? const <String>[]) {
      await n.cancelId(int.parse(id));
    }
    final ids = <String>[];
    for (final c in contacts.take(40)) {
      ids.addAll((await _scheduleAppointment(c)).map((i) => '$i'));
    }
    await prefs.setStringList(_scheduledKey, ids);
  }

  /// Hora del aviso del día anterior a una cita (6 p. m.), o null si ya pasó.
  static DateTime? dayBeforeReminder(DateTime appointment, DateTime now) {
    final d = DateTime(appointment.year, appointment.month, appointment.day - 1, 18);
    return d.isAfter(now) ? d : null;
  }

  static Future<List<int>> _scheduleAppointment(SheetContact c) async {
    final at = c.appointment;
    if (at == null) return const [];
    final ids = <int>[];
    final now = DateTime.now();
    final hour = DateFormat('h:mm a', 'es').format(at);
    final dayBefore = dayBeforeReminder(at, now);
    if (dayBefore != null && !c.appointmentConfirmed) {
      await NotificationService.instance.scheduleAt(
        id: _dayBeforeIdFor(c),
        title: 'Mañana tienes cita con ${c.name}',
        body: 'A las $hour. Escríbele para confirmar: abre Mi Red → Hoy.',
        when: dayBefore,
      );
      ids.add(_dayBeforeIdFor(c));
    }
    final when = at.subtract(const Duration(hours: 1));
    if (when.isAfter(now)) {
      await NotificationService.instance.scheduleAt(
        id: _idFor(c),
        title: 'Cita en 1 hora: ${c.name}',
        body: 'A las $hour'
            '${c.appointmentConfirmed ? ' · confirmada ✅' : ' · aún no ha confirmado'}'
            '${c.phone.isEmpty ? '' : ' · ${c.phone}'}',
        when: when,
      );
      ids.add(_idFor(c));
    }
    return ids;
  }

  /// Programa el aviso de una cita recién agendada.
  static Future<void> appointmentAdded(SheetContact c) async {
    if (!(await load()).appointments) return;
    final added = await _scheduleAppointment(c);
    if (added.isNotEmpty) {
      final prefs = await SharedPreferences.getInstance();
      final ids = {...prefs.getStringList(_scheduledKey) ?? const <String>[], ...added.map((i) => '$i')};
      await prefs.setStringList(_scheduledKey, ids.toList());
    }
  }
}
