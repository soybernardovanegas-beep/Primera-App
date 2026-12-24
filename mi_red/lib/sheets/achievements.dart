import 'package:shared_preferences/shared_preferences.dart';

import 'sheets_models.dart';

/// Un reto con avance (por ejemplo, 100 llamadas esta semana).
class Challenge {
  const Challenge(this.emoji, this.title, this.current, this.target);

  final String emoji;
  final String title;
  final int current;
  final int target;

  bool get done => current >= target;
  double get progress => target == 0 ? 1 : (current / target).clamp(0, 1).toDouble();
}

/// Una insignia que se gana una vez.
class Insignia {
  const Insignia(this.id, this.emoji, this.title, this.description, this.unlocked);

  final String id;
  final String emoji;
  final String title;
  final String description;
  final bool unlocked;
}

/// La racha más larga de días cumpliendo la meta (days: de hoy hacia atrás).
int bestStreak(List<DayCount> days, DailyGoals goals) {
  var best = 0, run = 0;
  for (final d in days) {
    if (goals.metBy(d.contacts, d.conversations)) {
      run++;
      if (run > best) best = run;
    } else {
      run = 0;
    }
  }
  return best;
}

List<Challenge> challengesFor(AchievementsData d, DailyGoals goals) {
  final streak = goals.streak(d.days);
  return [
    Challenge('🔥', '7 días seguidos con la meta', streak, 7),
    Challenge('🏆', '30 días seguidos con la meta', streak, 30),
    Challenge('📞', '100 llamadas esta semana', d.week.calls, 100),
    Challenge('💬', '20 conversaciones esta semana', d.week.conversations, 20),
    Challenge('🎥', '5 presentaciones este mes', d.month.presentations, 5),
    Challenge('🤝', '2 inscritos este mes', d.month.enrolled, 2),
  ];
}

List<Insignia> badgesFor(AchievementsData d, DailyGoals goals) {
  final t = d.total;
  final best = bestStreak(d.days, goals);
  return [
    Insignia('primer_contacto', '👋', 'Primer contacto', 'Registraste tu primera llamada o WhatsApp', t.contacts >= 1),
    Insignia('cien', '💯', '100 contactos', 'Cien llamadas y WhatsApp registrados', t.contacts >= 100),
    Insignia('mil', '🚀', '1.000 contactos', 'Mil contactos: ¡constancia pura!', t.contacts >= 1000),
    Insignia('primera_cita', '📅', 'Primera cita', 'Alguien agendó contigo', t.appointments >= 1),
    Insignia('primera_presentacion', '🎥', 'Primera presentación', 'Alguien vio la presentación', t.presentations >= 1),
    Insignia('primer_inscrito', '🤝', 'Primer inscrito', 'Tu primera persona en el equipo', t.enrolled >= 1),
    Insignia('cinco_inscritos', '🌟', '5 inscritos', 'Tu equipo está creciendo', t.enrolled >= 5),
    Insignia('primera_venta', '☕', 'Primera venta', 'Registraste tu primera venta', t.salesCount >= 1),
    Insignia('racha7', '🔥', 'Racha de 7 días', 'Una semana completa cumpliendo la meta', best >= 7),
    Insignia('racha30', '🏆', 'Racha de 30 días', 'Un mes entero cumpliendo la meta', best >= 30),
  ];
}

/// Recuerda las insignias ya celebradas para avisar solo de las nuevas.
class BadgesStore {
  BadgesStore._();

  static const _key = 'sheets_logros';

  /// Devuelve las insignias ganadas que aún no se habían celebrado y las guarda.
  static Future<List<Insignia>> takeNew(List<Insignia> badges) async {
    final prefs = await SharedPreferences.getInstance();
    final seen = (prefs.getStringList(_key) ?? const []).toSet();
    final fresh = badges.where((b) => b.unlocked && !seen.contains(b.id)).toList();
    if (fresh.isNotEmpty) {
      await prefs.setStringList(_key, {...seen, ...fresh.map((b) => b.id)}.toList());
    }
    return fresh;
  }
}
