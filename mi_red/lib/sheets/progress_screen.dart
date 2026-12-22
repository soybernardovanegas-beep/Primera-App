import 'package:flutter/material.dart';
import 'package:shared_preferences/shared_preferences.dart';

import '../widgets/common.dart';
import 'sheets_api.dart';
import 'sheets_models.dart';
import 'today_screen.dart' show sheetsErrorView;

/// Metas diarias guardadas en el teléfono.
class GoalsStore {
  static const _contactsKey = 'sheets_meta_contactos';
  static const _conversationsKey = 'sheets_meta_conversaciones';

  static Future<DailyGoals> load() async {
    final prefs = await SharedPreferences.getInstance();
    return DailyGoals(
      contacts: prefs.getInt(_contactsKey) ?? 25,
      conversations: prefs.getInt(_conversationsKey) ?? 5,
    );
  }

  static Future<void> save(DailyGoals g) async {
    final prefs = await SharedPreferences.getInstance();
    await prefs.setInt(_contactsKey, g.contacts);
    await prefs.setInt(_conversationsKey, g.conversations);
  }
}

/// Avance: metas y racha, embudo, conversión y mejores horas.
class ProgressScreen extends StatefulWidget {
  const ProgressScreen({super.key, required this.api, required this.onOpenLog});

  final SheetsApi api;
  final VoidCallback onOpenLog;

  @override
  State<ProgressScreen> createState() => _ProgressScreenState();
}

class _ProgressScreenState extends State<ProgressScreen> {
  ProgressData? _data;
  DailyGoals _goals = const DailyGoals();
  String? _error;
  bool _loading = true;

  @override
  void initState() {
    super.initState();
    GoalsStore.load().then((g) {
      if (mounted) setState(() => _goals = g);
    });
    _load();
  }

  Future<void> _load() async {
    setState(() => _loading = true);
    try {
      final d = await widget.api.progress();
      if (!mounted) return;
      setState(() {
        _data = d;
        _error = null;
        _loading = false;
      });
    } catch (e) {
      if (!mounted) return;
      setState(() {
        _error = '$e';
        _loading = false;
      });
    }
  }

  Future<void> _editGoals() async {
    final contacts = TextEditingController(text: '${_goals.contacts}');
    final talks = TextEditingController(text: '${_goals.conversations}');
    final ok = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Tu meta diaria'),
        content: Column(mainAxisSize: MainAxisSize.min, children: [
          TextField(
            controller: contacts,
            keyboardType: TextInputType.number,
            decoration: const InputDecoration(labelText: 'Contactos (llamadas + WhatsApp)'),
          ),
          const SizedBox(height: 12),
          TextField(
            controller: talks,
            keyboardType: TextInputType.number,
            decoration: const InputDecoration(labelText: 'Conversaciones (contestaron o respondieron)'),
          ),
        ]),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Cancelar')),
          FilledButton(onPressed: () => Navigator.pop(context, true), child: const Text('Guardar')),
        ],
      ),
    );
    if (ok != true) return;
    final g = DailyGoals(
      contacts: (int.tryParse(contacts.text.trim()) ?? _goals.contacts).clamp(1, 500),
      conversations: (int.tryParse(talks.text.trim()) ?? _goals.conversations).clamp(0, 500),
    );
    await GoalsStore.save(g);
    if (mounted) setState(() => _goals = g);
  }

  Widget _bar(String label, int value, int goal, Color color) {
    final theme = Theme.of(context);
    return Padding(
      padding: const EdgeInsets.only(bottom: 10),
      child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
        Row(children: [
          Expanded(child: Text(label)),
          Text('$value de $goal', style: TextStyle(color: color, fontWeight: FontWeight.w600)),
        ]),
        const SizedBox(height: 4),
        ClipRRect(
          borderRadius: BorderRadius.circular(4),
          child: LinearProgressIndicator(
            value: goal == 0 ? 1 : (value / goal).clamp(0, 1).toDouble(),
            minHeight: 10,
            color: color,
            backgroundColor: theme.colorScheme.outlineVariant,
          ),
        ),
      ]),
    );
  }

  static String _per100(int part, int total) =>
      total == 0 ? '—' : (part * 100 / total).round().toString();

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final d = _data;
    if (d == null) {
      return _loading
          ? const Center(child: CircularProgressIndicator())
          : sheetsErrorView(_error ?? 'Sin datos', _load);
    }
    final today = d.days.isEmpty ? const DayCount(null, 0, 0) : d.days.first;
    final streak = _goals.streak(d.days);
    final contacted = d.stages.isEmpty ? 0 : d.stages.first.count;
    final maxHour = d.callsByHour.fold<int>(0, (m, h) => h.calls > m ? h.calls : m);
    return RefreshIndicator(
      onRefresh: _load,
      child: ListView(
        padding: const EdgeInsets.fromLTRB(16, 8, 16, 32),
        children: [
          if (_loading) const LinearProgressIndicator(minHeight: 2),
          const ScreenHeader(title: 'Avance'),
          SectionCard(
            title: 'Meta de hoy',
            icon: Icons.flag_outlined,
            trailing: IconButton(
              tooltip: 'Cambiar meta',
              icon: const Icon(Icons.edit_outlined),
              onPressed: _editGoals,
            ),
            child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
              _bar('Contactos', today.contacts, _goals.contacts, gold),
              _bar('Conversaciones', today.conversations, _goals.conversations, const Color(0xFF2EBD85)),
              Text(
                streak == 0
                    ? 'Cumple la meta hoy para empezar tu racha.'
                    : '🔥 Racha: $streak ${streak == 1 ? 'día' : 'días'} seguidos cumpliendo la meta',
                style: theme.textTheme.titleSmall,
              ),
              const SizedBox(height: 8),
              _WeekDots(days: d.days.take(7).toList().reversed.toList(), goals: _goals),
            ]),
          ),
          SectionCard(
            title: 'Embudo',
            icon: Icons.filter_alt_outlined,
            child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
              for (final s in d.stages)
                Padding(
                  padding: const EdgeInsets.only(bottom: 8),
                  child: Row(children: [
                    SizedBox(width: 110, child: Text(s.name)),
                    Expanded(
                      child: ClipRRect(
                        borderRadius: BorderRadius.circular(4),
                        child: LinearProgressIndicator(
                          value: contacted == 0 ? 0 : s.count / contacted,
                          minHeight: 14,
                          color: gold,
                          backgroundColor: theme.colorScheme.outlineVariant,
                        ),
                      ),
                    ),
                    SizedBox(
                      width: 76,
                      child: Text(
                        '${s.count}${s == d.stages.first || contacted == 0 ? '' : ' · ${_per100(s.count, contacted)}%'}',
                        textAlign: TextAlign.end,
                      ),
                    ),
                  ]),
                ),
              Text('Calificados que aún no contactas: ${d.pending}',
                  style: TextStyle(color: theme.colorScheme.outline)),
            ]),
          ),
          SectionCard(
            title: 'Conversión (últimos 90 días)',
            icon: Icons.percent,
            child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Text(d.calls == 0
                  ? 'Aún no hay llamadas registradas desde la app.'
                  : 'De cada 100 llamadas, ${_per100(d.answered, d.calls)} contestan y '
                      '${_per100(d.interestedByCall, d.calls)} se interesan '
                      '(${d.calls} llamadas).'),
              const SizedBox(height: 8),
              Text(d.whatsapps == 0
                  ? 'Aún no hay WhatsApp registrados desde la app.'
                  : 'De cada 100 WhatsApp, ${_per100(d.replied, d.whatsapps)} responden y '
                      '${_per100(d.interestedByWhatsapp, d.whatsapps)} se interesan '
                      '(${d.whatsapps} WhatsApp).'),
            ]),
          ),
          SectionCard(
            title: 'Tus mejores horas',
            icon: Icons.schedule,
            child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
              Text(
                d.bestHours == null
                    ? 'Cuando registres más llamadas (al menos 5 en una franja) te diré '
                        'a qué horas te contestan más.'
                    : 'Te contestan más de ${d.bestHours!.label}: '
                        '${(d.bestHours!.rate * 100).round()}% de ${d.bestHours!.calls} llamadas.',
                style: theme.textTheme.titleSmall,
              ),
              const SizedBox(height: 8),
              for (final h in d.callsByHour.where((h) => h.calls > 0))
                Padding(
                  padding: const EdgeInsets.only(bottom: 4),
                  child: Row(children: [
                    SizedBox(
                      width: 64,
                      child: Text('${BestHours.hourLabel(h.hour)} ${BestHours.period(h.hour)}'),
                    ),
                    Expanded(
                      child: Stack(children: [
                        FractionallySizedBox(
                          widthFactor: maxHour == 0 ? 0 : h.calls / maxHour,
                          child: Container(height: 12, color: theme.colorScheme.outlineVariant),
                        ),
                        FractionallySizedBox(
                          widthFactor: maxHour == 0 ? 0 : h.answered / maxHour,
                          child: Container(height: 12, color: const Color(0xFF2EBD85)),
                        ),
                      ]),
                    ),
                    SizedBox(width: 56, child: Text('${h.answered}/${h.calls}', textAlign: TextAlign.end)),
                  ]),
                ),
            ]),
          ),
          Card(
            child: ListTile(
              leading: const Icon(Icons.auto_awesome_outlined, color: gold),
              title: const Text('Registro diario (Gemini)'),
              subtitle: const Text('El resumen de cada día y de la semana'),
              trailing: const Icon(Icons.chevron_right),
              onTap: widget.onOpenLog,
            ),
          ),
        ],
      ),
    );
  }
}

class _WeekDots extends StatelessWidget {
  const _WeekDots({required this.days, required this.goals});

  final List<DayCount> days;
  final DailyGoals goals;

  @override
  Widget build(BuildContext context) {
    const names = ['L', 'M', 'M', 'J', 'V', 'S', 'D'];
    return Row(
      mainAxisAlignment: MainAxisAlignment.spaceAround,
      children: [
        for (final d in days)
          Column(children: [
            Icon(
              goals.metBy(d.contacts, d.conversations) ? Icons.check_circle : Icons.circle_outlined,
              color: goals.metBy(d.contacts, d.conversations) ? const Color(0xFF2EBD85) : null,
            ),
            Text(d.date == null ? '' : names[d.date!.weekday - 1]),
          ]),
      ],
    );
  }
}
