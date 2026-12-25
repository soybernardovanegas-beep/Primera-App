import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:intl/intl.dart';
import 'package:share_plus/share_plus.dart';
import 'package:shared_preferences/shared_preferences.dart';

import '../widgets/common.dart';
import 'achievements.dart';
import 'progress_screen.dart' show GoalsStore;
import 'report_pdf.dart';
import 'sheet_contact_screen.dart';
import 'sheets_api.dart';
import 'sheets_models.dart';
import 'sheets_widgets.dart' show fillMessage;

const _segunda = 'Hola {nombre}, ¡tiempo sin saludarte! Hace unos meses te conté de mi negocio y entendí '
    'que no era el momento. ¿Cómo has estado? Si en algún momento quieres saber las novedades, aquí estoy.';

const _retomar = 'Hola {nombre}, ¿cómo vas? Hace unos días hablamos y no quería dejarte sin '
    'respuesta. ¿Sigues interesado? Tengo novedades para contarte.';

String _shortDate(DateTime d) => DateFormat("EEE d 'de' MMM", 'es').format(d);

// --- 5. Interesados por rescatar ---

class RescueScreen extends StatefulWidget {
  const RescueScreen({super.key, required this.api, this.situations = const {}, this.secondChance = false});

  final SheetsApi api;
  final Map<String, String> situations;

  /// true: "Segunda oportunidad" (no interesados hace 90 días o más).
  final bool secondChance;

  @override
  State<RescueScreen> createState() => _RescueScreenState();
}

class _RescueScreenState extends State<RescueScreen> {
  List<SheetContact>? _list;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final l = widget.secondChance ? await widget.api.secondChance() : await widget.api.rescue();
      if (mounted) setState(() => _list = l);
    } catch (e) {
      if (mounted) setState(() => _error = '$e');
    }
  }

  @override
  Widget build(BuildContext context) {
    final list = _list;
    return Scaffold(
      appBar: AppBar(title: Text(widget.secondChance ? 'Segunda oportunidad' : 'Interesados por rescatar')),
      body: list == null
          ? Center(child: _error == null ? const CircularProgressIndicator() : Text(_error!))
          : RefreshIndicator(
              onRefresh: _load,
              child: ListView(
                padding: const EdgeInsets.fromLTRB(16, 8, 16, 32),
                children: [
                  Text(widget.secondChance
                      ? 'Dijeron "no me interesa" hace 3 meses o más. Muchas veces no era el momento: un saludo '
                          'sin presión puede abrir la puerta. Si alguien no debe volver a salir, toca ⋮ → No volver a mostrar.'
                      : 'Dijeron "me interesa", agendaron o vieron la presentación, y llevan 14 días '
                          'o más sin que les escribas. Los más recientes van primero: son los más fáciles de retomar.'),
                  const SizedBox(height: 12),
                  if (list.isEmpty)
                    const EmptyState(icon: Icons.celebration_outlined, message: '¡Nadie por rescatar! Vas al día.'),
                  for (final c in list)
                    Card(
                      child: ListTile(
                        title: Text(c.name),
                        subtitle: Text([
                          'Hace ${c.daysWithoutContact ?? '?'} días',
                          if (c.status.isNotEmpty) c.status,
                          if (c.nextStep.isNotEmpty) c.nextStep,
                        ].join(' · ')),
                        onTap: () async {
                          await Navigator.of(context).push(MaterialPageRoute(
                              builder: (_) => SheetContactScreen(api: widget.api, contact: c)));
                          _load();
                        },
                        trailing: Row(mainAxisSize: MainAxisSize.min, children: [
                          IconButton(
                            tooltip: 'Escribirle',
                            icon: const Icon(Icons.chat_outlined, color: Color(0xFF2EBD85)),
                            onPressed: c.phone.isEmpty
                                ? null
                                : () => whatsappPhone(context, c.phone,
                                    text: fillMessage(
                                        widget.secondChance
                                            ? widget.situations['Segunda oportunidad'] ?? _segunda
                                            : widget.situations['Retomar'] ?? _retomar,
                                        c)),
                          ),
                          if (widget.secondChance)
                            PopupMenuButton<String>(
                              onSelected: (_) async {
                                try {
                                  await widget.api.setTags(c, {...c.tags, 'no volver'}.toList());
                                  if (!context.mounted) return;
                                  setState(() => _list = [...?_list]..remove(c));
                                  showSnack(context, '${c.name} ya no saldrá aquí');
                                } catch (e) {
                                  if (context.mounted) showSnack(context, '$e');
                                }
                              },
                              itemBuilder: (_) => const [
                                PopupMenuItem(value: 'no', child: Text('No volver a mostrar')),
                              ],
                            ),
                        ]),
                      ),
                    ),
                ],
              ),
            ),
    );
  }
}

// --- 6. Idea para el estado de WhatsApp ---

class StatusIdeaCard extends StatefulWidget {
  const StatusIdeaCard({super.key, required this.api});

  final SheetsApi api;

  @override
  State<StatusIdeaCard> createState() => _StatusIdeaCardState();
}

class _StatusIdeaCardState extends State<StatusIdeaCard> {
  StatusIdea? _idea;
  bool _loading = false;

  Future<void> _load({bool another = false}) async {
    setState(() => _loading = true);
    try {
      final i = await widget.api.statusIdea(another: another);
      if (mounted) setState(() => _idea = i);
    } catch (e) {
      if (mounted) showSnack(context, '$e');
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final idea = _idea;
    return SectionCard(
      title: 'Idea para tu estado de hoy',
      icon: Icons.lightbulb_outline,
      trailing: idea == null
          ? null
          : IconButton(
              tooltip: 'Otra idea',
              icon: const Icon(Icons.refresh),
              onPressed: _loading ? null : () => _load(another: true),
            ),
      child: idea == null
          ? Align(
              alignment: Alignment.centerLeft,
              child: TextButton.icon(
                onPressed: _loading ? null : _load,
                icon: _loading
                    ? const SizedBox(width: 16, height: 16, child: CircularProgressIndicator(strokeWidth: 2))
                    : const Icon(Icons.auto_awesome),
                label: const Text('Ver la idea de Gemini'),
              ),
            )
          : Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                Text('Tema: ${idea.topic}', style: TextStyle(color: Theme.of(context).colorScheme.outline)),
                const SizedBox(height: 6),
                SelectableText(idea.text),
                const SizedBox(height: 8),
                Wrap(spacing: 8, children: [
                  OutlinedButton.icon(
                    onPressed: () async {
                      await Clipboard.setData(ClipboardData(text: idea.text));
                      if (context.mounted) showSnack(context, 'Copiado. Pégalo en tu estado de WhatsApp.');
                    },
                    icon: const Icon(Icons.copy),
                    label: const Text('Copiar'),
                  ),
                  FilledButton.tonalIcon(
                    onPressed: () => SharePlus.instance.share(ShareParams(text: idea.text)),
                    icon: const Icon(Icons.share_outlined),
                    label: const Text('Compartir'),
                  ),
                ]),
              ],
            ),
    );
  }
}

// --- 7. Plan de arranque de los inscritos ---

class StartupScreen extends StatefulWidget {
  const StartupScreen({super.key, required this.api, this.initial});

  final SheetsApi api;
  final List<StartupPlan>? initial;

  @override
  State<StartupScreen> createState() => _StartupScreenState();
}

class _StartupScreenState extends State<StartupScreen> {
  late List<StartupPlan>? _plans = widget.initial;
  String? _error;
  bool _saving = false;

  @override
  void initState() {
    super.initState();
    if (_plans == null) _load();
  }

  Future<void> _load() async {
    try {
      final p = await widget.api.startup();
      if (mounted) setState(() => _plans = p);
    } catch (e) {
      if (mounted) setState(() => _error = '$e');
    }
  }

  Future<void> _mark(StartupPlan p, int step, bool done) async {
    setState(() => _saving = true);
    try {
      final l = await widget.api.markStartup(p.sno, step, done);
      if (mounted) setState(() => _plans = l);
    } catch (e) {
      if (mounted) showSnack(context, '$e');
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final plans = _plans;
    final today = DateTime.now();
    final day = DateTime(today.year, today.month, today.day);
    return Scaffold(
      appBar: AppBar(title: const Text('Arranque de tu equipo')),
      body: plans == null
          ? Center(child: _error == null ? const CircularProgressIndicator() : Text(_error!))
          : RefreshIndicator(
              onRefresh: _load,
              child: ListView(
                padding: const EdgeInsets.fromLTRB(16, 8, 16, 32),
                children: [
                  if (_saving) const LinearProgressIndicator(minHeight: 2),
                  const Text('Los primeros 30 días de cada inscrito: bienvenida, primer pedido, su lista '
                      'de 100, primera presentación y primera venta. Marca cada paso cuando lo logre; '
                      'si se atrasa, te sale en Hoy.'),
                  const SizedBox(height: 12),
                  if (plans.isEmpty)
                    const EmptyState(
                      icon: Icons.rocket_launch_outlined,
                      message: 'Cuando registres a alguien como Inscrito (o una Inscripción en '
                          'Ingresos), aquí aparece su plan.',
                    ),
                  for (final p in plans)
                    Card(
                      child: Padding(
                        padding: const EdgeInsets.fromLTRB(16, 12, 8, 8),
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.stretch,
                          children: [
                            Row(children: [
                              Expanded(child: Text(p.name, style: Theme.of(context).textTheme.titleMedium)),
                              Pill(
                                label: p.complete ? '✅ Completo' : '${p.doneCount} de ${p.steps.length}',
                                color: p.overdue ? const Color(0xFFEF5350) : gold,
                              ),
                            ]),
                            Text('Inscrito el ${_shortDate(p.start)}',
                                style: TextStyle(color: Theme.of(context).colorScheme.outline)),
                            for (final (i, s) in p.steps.indexed)
                              CheckboxListTile(
                                dense: true,
                                contentPadding: EdgeInsets.zero,
                                value: s.done != null,
                                onChanged: _saving ? null : (v) => _mark(p, i, v ?? false),
                                title: Text(s.name),
                                subtitle: Text(
                                  s.done != null
                                      ? 'Hecho el ${_shortDate(s.done!)}'
                                      : s.due.isBefore(day)
                                          ? 'Atrasado: tocaba el ${_shortDate(s.due)}'
                                          : 'Para el ${_shortDate(s.due)}',
                                  style: TextStyle(
                                      color: s.done == null && s.due.isBefore(day) ? const Color(0xFFEF5350) : null),
                                ),
                              ),
                          ],
                        ),
                      ),
                    ),
                ],
              ),
            ),
    );
  }
}

// --- 8. Reporte del mes para el líder ---

Future<void> showMonthReportSheet(BuildContext context, SheetsApi api) => showModalBottomSheet(
      context: context,
      isScrollControlled: true,
      builder: (_) => _ReportSheet(api: api),
    );

class _ReportSheet extends StatefulWidget {
  const _ReportSheet({required this.api});

  final SheetsApi api;

  @override
  State<_ReportSheet> createState() => _ReportSheetState();
}

class _ReportSheetState extends State<_ReportSheet> {
  static const _nameKey = 'sheets_mi_nombre';
  final _name = TextEditingController();
  late final String _thisMonth = DateFormat('yyyy-MM').format(DateTime.now());
  late final String _lastMonth = DateFormat('yyyy-MM')
      .format(DateTime(DateTime.now().year, DateTime.now().month - 1, 1));
  late String _month = _thisMonth;
  bool _busy = false;

  @override
  void initState() {
    super.initState();
    SharedPreferences.getInstance().then((p) {
      if (mounted) _name.text = p.getString(_nameKey) ?? '';
    });
  }

  @override
  void dispose() {
    _name.dispose();
    super.dispose();
  }

  Future<void> _make() async {
    setState(() => _busy = true);
    try {
      final name = _name.text.trim();
      await (await SharedPreferences.getInstance()).setString(_nameKey, name);
      final r = await widget.api.monthReport(_month);
      await shareMonthReportPdf(r, name);
      if (mounted) Navigator.pop(context);
    } catch (e) {
      if (mounted) showSnack(context, '$e');
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: EdgeInsets.fromLTRB(16, 16, 16, 16 + MediaQuery.of(context).viewInsets.bottom),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Text('Reporte del mes', style: Theme.of(context).textTheme.titleLarge),
          const SizedBox(height: 4),
          const Text('Un PDF con tus números (contactos, conversaciones, presentaciones, inscritos '
              'y ventas) comparados con el mes anterior, para enviarlo a tu líder.'),
          const SizedBox(height: 12),
          SegmentedButton<String>(
            showSelectedIcon: false,
            segments: [
              ButtonSegment(value: _thisMonth, label: Text(monthLabel(_thisMonth))),
              ButtonSegment(value: _lastMonth, label: Text(monthLabel(_lastMonth))),
            ],
            selected: {_month},
            onSelectionChanged: (v) => setState(() => _month = v.first),
          ),
          const SizedBox(height: 12),
          TextField(
            controller: _name,
            textCapitalization: TextCapitalization.words,
            decoration: const InputDecoration(labelText: 'Tu nombre (sale en el reporte)'),
          ),
          const SizedBox(height: 16),
          FilledButton.icon(
            onPressed: _busy ? null : _make,
            icon: _busy
                ? const SizedBox(width: 16, height: 16, child: CircularProgressIndicator(strokeWidth: 2))
                : const Icon(Icons.picture_as_pdf_outlined),
            label: const Text('Crear PDF y compartir'),
          ),
        ],
      ),
    );
  }
}

// --- 9. Retos y logros ---

class AchievementsScreen extends StatefulWidget {
  const AchievementsScreen({super.key, required this.api});

  final SheetsApi api;

  @override
  State<AchievementsScreen> createState() => _AchievementsScreenState();
}

class _AchievementsScreenState extends State<AchievementsScreen> {
  AchievementsData? _data;
  DailyGoals _goals = const DailyGoals();
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final goals = await GoalsStore.load();
      final d = await widget.api.achievements();
      if (!mounted) return;
      setState(() {
        _goals = goals;
        _data = d;
      });
      final fresh = await BadgesStore.takeNew(badgesFor(d, goals));
      if (fresh.isNotEmpty && mounted) _celebrate(fresh);
    } catch (e) {
      if (mounted) setState(() => _error = '$e');
    }
  }

  void _celebrate(List<Insignia> fresh) => showDialog<void>(
        context: context,
        builder: (context) => AlertDialog(
          title: Text(fresh.length == 1 ? '¡Nuevo logro! 🎉' : '¡${fresh.length} logros nuevos! 🎉'),
          content: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              for (final b in fresh)
                ListTile(
                  contentPadding: EdgeInsets.zero,
                  leading: Text(b.emoji, style: const TextStyle(fontSize: 28)),
                  title: Text(b.title),
                  subtitle: Text(b.description),
                ),
            ],
          ),
          actions: [FilledButton(onPressed: () => Navigator.pop(context), child: const Text('¡Vamos!'))],
        ),
      );

  @override
  Widget build(BuildContext context) {
    final d = _data;
    final theme = Theme.of(context);
    return Scaffold(
      appBar: AppBar(title: const Text('Retos y logros')),
      body: d == null
          ? Center(child: _error == null ? const CircularProgressIndicator() : Text(_error!))
          : RefreshIndicator(
              onRefresh: _load,
              child: ListView(
                padding: const EdgeInsets.fromLTRB(16, 8, 16, 32),
                children: [
                  Card(
                    child: Padding(
                      padding: const EdgeInsets.all(16),
                      child: Row(children: [
                        const Text('🔥', style: TextStyle(fontSize: 36)),
                        const SizedBox(width: 12),
                        Expanded(
                          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                            Text('Racha: ${_goals.streak(d.days)} días', style: theme.textTheme.titleLarge),
                            Text('Tu mejor racha: ${bestStreak(d.days, _goals)} días · '
                                'Meta diaria: ${_goals.contacts} contactos'),
                          ]),
                        ),
                      ]),
                    ),
                  ),
                  SectionCard(
                    title: 'Retos',
                    icon: Icons.flag_circle_outlined,
                    child: Column(children: [
                      for (final c in challengesFor(d, _goals))
                        Padding(
                          padding: const EdgeInsets.only(bottom: 12),
                          child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
                            Row(children: [
                              Text(c.emoji, style: const TextStyle(fontSize: 18)),
                              const SizedBox(width: 8),
                              Expanded(child: Text(c.title)),
                              Text(c.done ? '✅' : '${c.current > c.target ? c.target : c.current} de ${c.target}',
                                  style: const TextStyle(fontWeight: FontWeight.w600)),
                            ]),
                            const SizedBox(height: 4),
                            ClipRRect(
                              borderRadius: BorderRadius.circular(4),
                              child: LinearProgressIndicator(
                                value: c.progress,
                                minHeight: 8,
                                color: c.done ? const Color(0xFF2EBD85) : gold,
                                backgroundColor: theme.colorScheme.outlineVariant,
                              ),
                            ),
                          ]),
                        ),
                    ]),
                  ),
                  SectionCard(
                    title: 'Insignias',
                    icon: Icons.military_tech_outlined,
                    child: GridView.count(
                      crossAxisCount: 3,
                      shrinkWrap: true,
                      physics: const NeverScrollableScrollPhysics(),
                      childAspectRatio: 0.9,
                      children: [
                        for (final b in badgesFor(d, _goals))
                          Tooltip(
                            message: b.description,
                            child: Opacity(
                              opacity: b.unlocked ? 1 : 0.3,
                              child: Column(mainAxisAlignment: MainAxisAlignment.center, children: [
                                Text(b.unlocked ? b.emoji : '🔒', style: const TextStyle(fontSize: 32)),
                                const SizedBox(height: 4),
                                Text(b.title, textAlign: TextAlign.center, style: theme.textTheme.bodySmall),
                              ]),
                            ),
                          ),
                      ],
                    ),
                  ),
                  Text('En total: ${d.total.contacts} contactos, ${d.total.presentations} presentaciones, '
                      '${d.total.enrolled} inscritos y ${d.total.salesCount} ventas.',
                      style: TextStyle(color: theme.colorScheme.outline)),
                ],
              ),
            ),
    );
  }
}
