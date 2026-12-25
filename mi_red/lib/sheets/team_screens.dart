import 'dart:io';
import 'dart:ui' as ui;

import 'package:flutter/material.dart';
import 'package:flutter/rendering.dart';
import 'package:flutter/services.dart';
import 'package:intl/intl.dart';
import 'package:path_provider/path_provider.dart';
import 'package:share_plus/share_plus.dart';

import '../widgets/common.dart';
import 'report_pdf.dart' show monthLabel;
import 'sheets_api.dart';
import 'sheets_models.dart';
import 'sheets_native.dart';

const _green = Color(0xFF2EBD85);
const _orange = Color(0xFFFFA726);

String _n(num v) => pointsFormat.format(v);

String _month(DateTime d) => '${d.year}-${d.month.toString().padLeft(2, '0')}';

// ---------------------------------------------------------------------------
// Competencia del mes
// ---------------------------------------------------------------------------

String competitionValue(CompetitionRow r, CompetitionCategory c) => switch (c) {
      CompetitionCategory.points => '${_n(r.points)} pts',
      CompetitionCategory.signups => '${_n(r.signups)} ${r.signups == 1 ? 'inscrito' : 'inscritos'}',
      CompetitionCategory.followUps => '${r.followUps} ${r.followUps == 1 ? 'seguimiento' : 'seguimientos'}',
    };

/// Texto para compartir el ranking en el grupo del equipo.
String competitionText(String month, CompetitionCategory c, List<CompetitionRow> ranking) {
  const medals = ['🥇', '🥈', '🥉'];
  final title = switch (c) {
    CompetitionCategory.points => 'puntos',
    CompetitionCategory.signups => 'inscritos',
    CompetitionCategory.followUps => 'seguimientos',
  };
  return [
    '🏆 Competencia de ${monthLabel(month)}: $title',
    for (final (i, r) in ranking.take(10).indexed)
      '${i < 3 ? medals[i] : '${i + 1}.'} ${r.name}: ${competitionValue(r, c)}',
    '',
    '¡Vamos equipo! 💪',
  ].join('\n');
}

class CompetitionScreen extends StatefulWidget {
  const CompetitionScreen({super.key, required this.api, this.now});

  final SheetsApi api;
  final DateTime? now;

  @override
  State<CompetitionScreen> createState() => _CompetitionScreenState();
}

class _CompetitionScreenState extends State<CompetitionScreen> {
  final _boardKey = GlobalKey();
  late final DateTime _now = widget.now ?? DateTime.now();
  late String _monthValue = _month(_now);
  CompetitionCategory _cat = CompetitionCategory.points;
  List<CompetitionRow>? _rows;
  String? _error;
  bool _sharing = false;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    setState(() {
      _rows = null;
      _error = null;
    });
    try {
      final r = await widget.api.competition(month: _monthValue);
      if (mounted) setState(() => _rows = r.rows);
    } catch (e) {
      if (mounted) setState(() => _error = '$e');
    }
  }

  Future<void> _share(List<CompetitionRow> ranking) async {
    setState(() => _sharing = true);
    final text = competitionText(_monthValue, _cat, ranking);
    try {
      final boundary = _boardKey.currentContext!.findRenderObject()! as RenderRepaintBoundary;
      final image = await boundary.toImage(pixelRatio: 3);
      final bytes = await image.toByteData(format: ui.ImageByteFormat.png);
      final dir = await getTemporaryDirectory();
      final file = File('${dir.path}/competencia_$_monthValue.png');
      await file.writeAsBytes(bytes!.buffer.asUint8List());
      await SharePlus.instance.share(ShareParams(files: [XFile(file.path, mimeType: 'image/png')], text: text));
    } catch (_) {
      // Sin imagen (por ejemplo en pruebas): comparte solo el texto.
      await SharePlus.instance.share(ShareParams(text: text));
    } finally {
      if (mounted) setState(() => _sharing = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final thisMonth = _month(_now);
    final lastMonth = _month(DateTime(_now.year, _now.month - 1));
    final rows = _rows;
    final ranking = rows == null ? const <CompetitionRow>[] : competitionRanking(rows, _cat);
    final theme = Theme.of(context);
    return Scaffold(
      appBar: AppBar(
        title: const Text('Competencia del equipo'),
        actions: [
          IconButton(
            tooltip: 'Compartir',
            onPressed: ranking.isEmpty || _sharing ? null : () => _share(ranking),
            icon: const Icon(Icons.share_outlined),
          ),
        ],
      ),
      body: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          SegmentedButton<String>(
            showSelectedIcon: false,
            segments: [
              ButtonSegment(value: thisMonth, label: const Text('Este mes')),
              ButtonSegment(value: lastMonth, label: const Text('Mes pasado')),
            ],
            selected: {_monthValue},
            onSelectionChanged: (v) {
              _monthValue = v.first;
              _load();
            },
          ),
          const SizedBox(height: 8),
          SegmentedButton<CompetitionCategory>(
            showSelectedIcon: false,
            segments: const [
              ButtonSegment(value: CompetitionCategory.points, label: Text('Puntos')),
              ButtonSegment(value: CompetitionCategory.signups, label: Text('Inscritos')),
              ButtonSegment(value: CompetitionCategory.followUps, label: Text('Seguimientos')),
            ],
            selected: {_cat},
            onSelectionChanged: (v) => setState(() => _cat = v.first),
          ),
          const SizedBox(height: 16),
          if (rows == null)
            Center(child: _error == null ? const CircularProgressIndicator() : Text(_error!))
          else
            RepaintBoundary(
              key: _boardKey,
              child: Container(
                padding: const EdgeInsets.all(16),
                decoration: BoxDecoration(
                  color: theme.colorScheme.surfaceContainerHighest,
                  borderRadius: BorderRadius.circular(16),
                ),
                child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
                  Text('🏆 ${monthLabel(_monthValue)}', style: theme.textTheme.titleLarge, textAlign: TextAlign.center),
                  Text(
                    switch (_cat) {
                      CompetitionCategory.points => 'Puntos del mes',
                      CompetitionCategory.signups => 'Inscritos del mes',
                      CompetitionCategory.followUps => 'Seguimientos trabajados',
                    },
                    textAlign: TextAlign.center,
                    style: TextStyle(color: theme.colorScheme.outline),
                  ),
                  const SizedBox(height: 12),
                  if (ranking.isEmpty)
                    const Padding(
                      padding: EdgeInsets.all(16),
                      child: Text('Aún nadie suma en esta categoría. ¡El primero se lleva el oro! 🥇',
                          textAlign: TextAlign.center),
                    ),
                  for (final (i, r) in ranking.indexed)
                    Padding(
                      padding: const EdgeInsets.symmetric(vertical: 4),
                      child: Row(children: [
                        SizedBox(
                          width: 36,
                          child: Text(i < 3 ? ['🥇', '🥈', '🥉'][i] : '${i + 1}.',
                              style: TextStyle(fontSize: i < 3 ? 24 : 16), textAlign: TextAlign.center),
                        ),
                        const SizedBox(width: 8),
                        Expanded(
                          child: Text(r.name,
                              style: TextStyle(fontWeight: i < 3 ? FontWeight.bold : FontWeight.normal)),
                        ),
                        Text(competitionValue(r, _cat), style: const TextStyle(fontWeight: FontWeight.bold)),
                      ]),
                    ),
                  const SizedBox(height: 8),
                  Text('Mi Red · ¡Vamos equipo! 💪',
                      textAlign: TextAlign.center, style: TextStyle(color: theme.colorScheme.outline, fontSize: 12)),
                ]),
              ),
            ),
          const SizedBox(height: 12),
          if (ranking.isNotEmpty)
            FilledButton.icon(
              onPressed: _sharing ? null : () => _share(ranking),
              icon: const Icon(Icons.share_outlined),
              label: const Text('Compartir en el grupo del equipo'),
            ),
          const SizedBox(height: 8),
          Text(
            'Los puntos e inscripciones salen de la producción que registras de cada socio. Los seguimientos son '
            'los prospectos de cada socio que se agregaron o se movieron en el mes.',
            style: TextStyle(color: theme.colorScheme.outline, fontSize: 12),
          ),
        ],
      ),
    );
  }
}

// ---------------------------------------------------------------------------
// Plan para el siguiente rango
// ---------------------------------------------------------------------------

class RankPlanScreen extends StatefulWidget {
  const RankPlanScreen({super.key, required this.api});

  final SheetsApi api;

  @override
  State<RankPlanScreen> createState() => _RankPlanScreenState();
}

class _RankPlanScreenState extends State<RankPlanScreen> {
  RankPlan? _plan;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final p = await widget.api.rankPlan();
      if (mounted) {
        setState(() {
          _plan = p;
          _error = null;
        });
      }
    } catch (e) {
      if (mounted) setState(() => _error = '$e');
    }
  }

  Future<void> _editRequirements() async {
    final p = _plan;
    final saved = await showDialog<bool>(
      context: context,
      builder: (_) => _RequirementsDialog(api: widget.api, rank: p?.rank ?? '', req: p?.requirements ?? const RankRequirements()),
    );
    if (saved == true) _load();
  }

  Future<void> _addPoints() async {
    final ctrl = TextEditingController();
    final note = TextEditingController();
    final ok = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('Mis puntos'),
        content: Column(mainAxisSize: MainAxisSize.min, children: [
          TextField(
            controller: ctrl,
            autofocus: true,
            keyboardType: TextInputType.number,
            decoration: const InputDecoration(labelText: 'Puntos que sumaste'),
          ),
          TextField(controller: note, decoration: const InputDecoration(labelText: 'Nota (opcional)')),
        ]),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx, false), child: const Text('Cancelar')),
          FilledButton(onPressed: () => Navigator.pop(ctx, true), child: const Text('Guardar')),
        ],
      ),
    );
    final points = num.tryParse(ctrl.text.replaceAll(RegExp(r'[^\d]'), '')) ?? 0;
    ctrl.dispose();
    final noteText = note.text.trim();
    note.dispose();
    if (ok != true || points <= 0) return;
    try {
      await widget.api.addMyPoints(points, note: noteText);
      _load();
    } catch (e) {
      if (mounted) showSnack(context, '$e');
    }
  }

  Widget _progress(String label, num have, num need, {String unit = 'pts', num weekly = 0}) {
    final theme = Theme.of(context);
    final done = have >= need;
    return Padding(
      padding: const EdgeInsets.only(bottom: 14),
      child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Row(children: [
          Expanded(child: Text(label, style: theme.textTheme.titleSmall)),
          Text('${_n(have)} de ${_n(need)} $unit${done ? ' ✅' : ''}'),
        ]),
        const SizedBox(height: 4),
        ClipRRect(
          borderRadius: BorderRadius.circular(4),
          child: LinearProgressIndicator(
            value: need <= 0 ? 0 : (have / need).clamp(0, 1).toDouble(),
            minHeight: 10,
            color: done ? _green : gold,
          ),
        ),
        if (!done)
          Padding(
            padding: const EdgeInsets.only(top: 4),
            child: Text(
              'Faltan ${_n(need - have)} $unit${weekly > 0 ? ' · unos ${_n(weekly)} por semana' : ''}',
              style: const TextStyle(color: _orange),
            ),
          ),
      ]),
    );
  }

  @override
  Widget build(BuildContext context) {
    final p = _plan;
    final theme = Theme.of(context);
    return Scaffold(
      appBar: AppBar(
        title: const Text('Plan de rango'),
        actions: [
          IconButton(tooltip: 'Requisitos', onPressed: _editRequirements, icon: const Icon(Icons.tune)),
        ],
      ),
      floatingActionButton: p == null
          ? null
          : FloatingActionButton.extended(
              onPressed: _addPoints, icon: const Icon(Icons.add), label: const Text('Mis puntos')),
      body: p == null
          ? Center(child: _error == null ? const CircularProgressIndicator() : Text(_error!))
          : RefreshIndicator(
              onRefresh: _load,
              child: ListView(
                padding: const EdgeInsets.fromLTRB(16, 8, 16, 96),
                children: [
                  if (p.requirements.isEmpty)
                    SectionCard(
                      title: '¿Qué pide tu siguiente rango?',
                      icon: Icons.flag_outlined,
                      child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
                        const Text('Escribe los puntos personales, los puntos de grupo y los socios activos que pide '
                            'tu siguiente rango. Míralos en tu oficina virtual de Gano Excel.'),
                        const SizedBox(height: 12),
                        FilledButton(onPressed: _editRequirements, child: const Text('Escribir requisitos')),
                      ]),
                    )
                  else ...[
                    SectionCard(
                      title: p.rank.isEmpty ? 'Siguiente rango' : 'Rumbo a ${p.rank}',
                      icon: Icons.flag_outlined,
                      subtitle: p.met
                          ? '¡Este mes ya cumples lo que pide el rango! 🏆'
                          : 'Quedan ${p.daysLeft} ${p.daysLeft == 1 ? 'día' : 'días'} del mes '
                              '(${p.weeksLeft} ${p.weeksLeft == 1 ? 'semana' : 'semanas'}).',
                      child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
                        if (p.requirements.personal > 0)
                          _progress('Tus puntos personales', p.personal, p.requirements.personal, weekly: p.weeklyPersonal),
                        if (p.requirements.group > 0)
                          _progress('Puntos de grupo (tú + tu equipo)', p.group, p.requirements.group, weekly: p.weeklyGroup),
                        if (p.requirements.activePartners > 0)
                          _progress(
                            p.requirements.activeThreshold > 0
                                ? 'Socios directos activos (${_n(p.requirements.activeThreshold)}+ pts)'
                                : 'Socios directos activos',
                            p.active,
                            p.requirements.activePartners,
                            unit: 'socios',
                          ),
                      ]),
                    ),
                    if (p.nearActive.isNotEmpty)
                      SectionCard(
                        title: 'Cerca de quedar activos',
                        icon: Icons.trending_up,
                        subtitle: 'Ayúdales a llegar: cada uno cuenta para tu rango.',
                        child: Column(children: [
                          for (final a in p.nearActive)
                            ListTile(
                              dense: true,
                              contentPadding: EdgeInsets.zero,
                              title: Text(a.name),
                              subtitle: Text('${_n(a.points)} pts este mes'),
                              trailing: Text('faltan ${_n(a.missing)}', style: const TextStyle(color: _orange)),
                            ),
                        ]),
                      ),
                  ],
                  SectionCard(
                    title: 'Quién aporta al grupo',
                    icon: Icons.groups_2_outlined,
                    child: p.contributions.isEmpty
                        ? Text('Aún no hay puntos de tus socios este mes.', style: TextStyle(color: theme.colorScheme.outline))
                        : Column(children: [
                            for (final a in p.contributions)
                              Padding(
                                padding: const EdgeInsets.symmetric(vertical: 4),
                                child: Row(children: [
                                  Expanded(child: Text(a.direct ? a.name : '${a.name} (2.ª gen.)')),
                                  Text('${_n(a.points)} pts · ${a.percent} %'),
                                ]),
                              ),
                          ]),
                  ),
                  SectionCard(
                    title: 'Mis puntos este mes',
                    icon: Icons.person_outline,
                    child: p.myPoints.isEmpty
                        ? Text('Registra tus pedidos con "Mis puntos" para seguir tu avance.',
                            style: TextStyle(color: theme.colorScheme.outline))
                        : Column(children: [
                            for (final m in p.myPoints)
                              ListTile(
                                dense: true,
                                contentPadding: EdgeInsets.zero,
                                title: Text('${_n(m.points)} pts'),
                                subtitle: Text([appointmentLabel(m.date, withTime: false), if (m.note.isNotEmpty) m.note].join(' · ')),
                              ),
                          ]),
                  ),
                ],
              ),
            ),
    );
  }
}

class _RequirementsDialog extends StatefulWidget {
  const _RequirementsDialog({required this.api, required this.rank, required this.req});

  final SheetsApi api;
  final String rank;
  final RankRequirements req;

  @override
  State<_RequirementsDialog> createState() => _RequirementsDialogState();
}

class _RequirementsDialogState extends State<_RequirementsDialog> {
  late final _rank = TextEditingController(text: widget.rank);
  late final _personal = TextEditingController(text: _t(widget.req.personal));
  late final _group = TextEditingController(text: _t(widget.req.group));
  late final _active = TextEditingController(text: _t(widget.req.activePartners));
  late final _threshold = TextEditingController(text: _t(widget.req.activeThreshold));
  bool _saving = false;

  static String _t(num v) => v > 0 ? '${v.round()}' : '';
  static num _p(TextEditingController c) => num.tryParse(c.text.replaceAll(RegExp(r'[^\d]'), '')) ?? 0;

  @override
  void dispose() {
    for (final c in [_rank, _personal, _group, _active, _threshold]) {
      c.dispose();
    }
    super.dispose();
  }

  Future<void> _save() async {
    setState(() => _saving = true);
    try {
      await widget.api.saveSetting('Siguiente rango', _rank.text.trim());
      await widget.api.saveSetting('Puntos personales para el siguiente rango', _p(_personal));
      await widget.api.saveSetting('Puntos de grupo para el siguiente rango', _p(_group));
      await widget.api.saveSetting('Socios activos para el siguiente rango', _p(_active));
      await widget.api.saveSetting('Puntos para contar un socio activo', _p(_threshold));
      if (mounted) Navigator.pop(context, true);
    } catch (e) {
      if (mounted) {
        setState(() => _saving = false);
        showSnack(context, '$e');
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    TextField num(TextEditingController c, String label) =>
        TextField(controller: c, keyboardType: TextInputType.number, decoration: InputDecoration(labelText: label));
    return AlertDialog(
      title: const Text('Requisitos del rango'),
      content: SingleChildScrollView(
        child: Column(mainAxisSize: MainAxisSize.min, children: [
          TextField(controller: _rank, decoration: const InputDecoration(labelText: 'Nombre del rango', hintText: 'Ej: Plata')),
          num(_personal, 'Puntos personales del mes'),
          num(_group, 'Puntos de grupo del mes'),
          num(_active, 'Socios directos activos'),
          num(_threshold, 'Puntos para que un socio cuente como activo'),
          const SizedBox(height: 8),
          Text('Deja en blanco lo que tu rango no pida.',
              style: TextStyle(color: Theme.of(context).colorScheme.outline, fontSize: 12)),
        ]),
      ),
      actions: [
        TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Cancelar')),
        FilledButton(onPressed: _saving ? null : _save, child: const Text('Guardar')),
      ],
    );
  }
}

// ---------------------------------------------------------------------------
// Objeciones: "Me dijo…"
// ---------------------------------------------------------------------------

class ObjectionsScreen extends StatefulWidget {
  const ObjectionsScreen({super.key, required this.api, this.contact});

  final SheetsApi api;

  /// Con quién estás hablando (opcional): Gemini adapta la respuesta.
  final SheetContact? contact;

  @override
  State<ObjectionsScreen> createState() => _ObjectionsScreenState();
}

class _ObjectionsScreenState extends State<ObjectionsScreen> {
  final _text = TextEditingController();
  List<SavedObjection> _saved = const [];
  ObjectionHelp? _help;
  String _asked = '';
  bool _busy = false;
  final Set<String> _savedNow = {};

  @override
  void initState() {
    super.initState();
    _loadSaved();
  }

  @override
  void dispose() {
    _text.dispose();
    super.dispose();
  }

  Future<void> _loadSaved() async {
    try {
      final s = await widget.api.objections();
      if (mounted) setState(() => _saved = s);
    } catch (_) {
      // Sin la lista guardada igual se puede preguntar.
    }
  }

  Future<void> _dictate() async {
    final t = await SheetsNative.dictate(prompt: '¿Qué te dijo?');
    if (t == null || !mounted) return;
    _text.text = t;
    await _ask();
  }

  Future<void> _ask() async {
    final t = _text.text.trim();
    if (t.isEmpty) return;
    FocusScope.of(context).unfocus();
    setState(() => _busy = true);
    try {
      final h = await widget.api.answerObjection(t, contact: widget.contact);
      if (mounted) {
        setState(() {
          _help = h;
          _asked = t;
          _savedNow.clear();
        });
      }
    } catch (e) {
      if (mounted) showSnack(context, '$e');
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _copy(String text) async {
    await Clipboard.setData(ClipboardData(text: text));
    if (mounted) showSnack(context, 'Copiada ✅');
  }

  Future<void> _save(String answer) async {
    try {
      await widget.api.saveObjection(_asked, answer);
      if (!mounted) return;
      setState(() => _savedNow.add(answer));
      showSnack(context, 'Guardada en tus respuestas ⭐');
      _loadSaved();
    } catch (e) {
      if (mounted) showSnack(context, '$e');
    }
  }

  Future<void> _useSaved(SavedObjection o) async {
    await _copy(o.answer);
    try {
      await widget.api.useObjection(o);
    } catch (_) {
      // Solo es el contador de usos.
    }
  }

  Widget _answerCard(String answer, {SavedObjection? saved}) {
    final c = widget.contact;
    return Card(
      child: Padding(
        padding: const EdgeInsets.fromLTRB(16, 12, 8, 4),
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          if (saved != null)
            Padding(
              padding: const EdgeInsets.only(bottom: 4),
              child: Text('⭐ "${saved.objection}" · usada ${saved.uses} ${saved.uses == 1 ? 'vez' : 'veces'}',
                  style: TextStyle(color: Theme.of(context).colorScheme.outline, fontSize: 12)),
            ),
          SelectableText(answer, style: const TextStyle(fontSize: 16)),
          Wrap(alignment: WrapAlignment.end, children: [
            TextButton.icon(
              onPressed: () => saved == null ? _copy(answer) : _useSaved(saved),
              icon: const Icon(Icons.copy, size: 18),
              label: const Text('Copiar'),
            ),
            if (c != null && c.phone.isNotEmpty)
              TextButton.icon(
                onPressed: () {
                  if (saved != null) widget.api.useObjection(saved).ignore();
                  whatsappPhone(context, c.phone, text: answer);
                },
                icon: const Icon(Icons.chat_outlined, size: 18, color: _green),
                label: const Text('WhatsApp'),
              ),
            if (saved == null)
              TextButton.icon(
                onPressed: _savedNow.contains(answer) ? null : () => _save(answer),
                icon: Icon(_savedNow.contains(answer) ? Icons.star : Icons.star_border, size: 18),
                label: Text(_savedNow.contains(answer) ? 'Guardada' : 'Me sirvió'),
              ),
          ]),
        ]),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final h = _help;
    final outline = Theme.of(context).colorScheme.outline;
    final filter = _text.text.trim().toLowerCase();
    final list = h != null
        ? const <SavedObjection>[]
        : _saved.where((o) => filter.isEmpty || '${o.objection} ${o.answer}'.toLowerCase().contains(filter)).toList();
    final who = widget.contact == null
        ? null
        : (widget.contact!.firstName.isEmpty ? widget.contact!.name : widget.contact!.firstName);
    return Scaffold(
      appBar: AppBar(title: Text(who == null ? 'Me dijo…' : 'Me dijo $who…')),
      body: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          TextField(
            controller: _text,
            minLines: 1,
            maxLines: 4,
            textCapitalization: TextCapitalization.sentences,
            onChanged: (_) => setState(() => _help = null),
            onSubmitted: (_) => _ask(),
            decoration: InputDecoration(
              hintText: 'Ej: no tengo plata, eso es pirámide, déjame pensarlo…',
              suffixIcon: IconButton(tooltip: 'Dictar', onPressed: _busy ? null : _dictate, icon: const Icon(Icons.mic_none)),
            ),
          ),
          const SizedBox(height: 8),
          FilledButton.icon(
            onPressed: _busy ? null : _ask,
            icon: _busy
                ? const SizedBox(width: 18, height: 18, child: CircularProgressIndicator(strokeWidth: 2))
                : const Icon(Icons.auto_awesome),
            label: const Text('¿Qué le respondo?'),
          ),
          const SizedBox(height: 16),
          if (h != null) ...[
            if (h.notice.isNotEmpty) Text(h.notice, style: const TextStyle(color: _orange)),
            if (h.similar.isNotEmpty) ...[
              Text('Tus respuestas guardadas', style: Theme.of(context).textTheme.titleSmall),
              for (final o in h.similar) _answerCard(o.answer, saved: o),
              const SizedBox(height: 8),
            ],
            if (h.answers.isNotEmpty) ...[
              Text('Ideas de Gemini', style: Theme.of(context).textTheme.titleSmall),
              for (final a in h.answers) _answerCard(a),
              Text('Toca "Me sirvió" en la que uses: queda guardada y la próxima vez sale primero.',
                  style: TextStyle(color: outline, fontSize: 12)),
            ],
          ] else ...[
            Text(_saved.isEmpty ? 'Aquí quedarán las respuestas que te sirvan.' : 'Tus respuestas guardadas',
                style: Theme.of(context).textTheme.titleSmall),
            for (final o in list) _answerCard(o.answer, saved: o),
          ],
        ],
      ),
    );
  }
}

// ---------------------------------------------------------------------------
// Tarjetas de Hoy: recompra y confirmar citas
// ---------------------------------------------------------------------------

/// Mensaje para confirmar una cita a partir de la plantilla de la hoja.
String confirmMessage(String template, SheetContact c, DateTime today) {
  final at = c.appointment!;
  final day = DateTime(at.year, at.month, at.day).difference(DateTime(today.year, today.month, today.day)).inDays;
  final first = c.firstName.isNotEmpty ? c.firstName : c.name.split(' ').first;
  final t = template.trim().isEmpty
      ? 'Hola {nombre} 😊 Te escribo para confirmar nuestra cita {cuando} a las {hora}. ¿Sigue en pie?'
      : template;
  return t
      .replaceAll('{nombre}', first)
      .replaceAll('{cuando}', day == 0 ? 'de hoy' : day == 1 ? 'de mañana' : 'del ${DateFormat("EEEE d", 'es').format(at)}')
      .replaceAll('{hora}', DateFormat('h:mm a', 'es').format(at));
}

class ConfirmAppointmentsCard extends StatelessWidget {
  const ConfirmAppointmentsCard({super.key, required this.api, required this.data, required this.onChanged, this.now});

  final SheetsApi api;
  final TodayData data;
  final VoidCallback onChanged;
  final DateTime? now;

  @override
  Widget build(BuildContext context) {
    final list = data.appointmentsToConfirm(now ?? DateTime.now());
    if (list.isEmpty) return const SizedBox.shrink();
    return SectionCard(
      title: 'Confirma tus citas',
      icon: Icons.event_available_outlined,
      subtitle: 'Escríbeles antes para que no te dejen esperando.',
      child: Column(children: [
        for (final c in list)
          ListTile(
            contentPadding: EdgeInsets.zero,
            title: Text(c.name),
            subtitle: Text(appointmentLabel(c.appointment!)),
            trailing: Wrap(children: [
              if (c.phone.isNotEmpty)
                IconButton(
                  tooltip: 'Pedir confirmación por WhatsApp',
                  icon: const Icon(Icons.chat_outlined, color: _green),
                  onPressed: () => whatsappPhone(context, c.phone, text: confirmMessage(data.confirmTemplate, c, data.today)),
                ),
              TextButton(
                onPressed: () async {
                  try {
                    await api.confirmAppointment(c);
                    if (context.mounted) showSnack(context, '${c.firstName.isEmpty ? c.name : c.firstName} confirmó ✅');
                    onChanged();
                  } catch (e) {
                    if (context.mounted) showSnack(context, '$e');
                  }
                },
                child: const Text('Confirmó'),
              ),
            ]),
          ),
      ]),
    );
  }
}

class RepurchaseCard extends StatelessWidget {
  const RepurchaseCard({super.key, required this.api, required this.items, required this.onChanged});

  final SheetsApi api;
  final List<Repurchase> items;
  final VoidCallback onChanged;

  Future<void> _mark(BuildContext context, Repurchase r, {required bool done, String? msg}) async {
    try {
      await api.markRepurchase(r, done: done);
      if (msg != null && context.mounted) showSnack(context, msg);
      onChanged();
    } catch (e) {
      if (context.mounted) showSnack(context, '$e');
    }
  }

  @override
  Widget build(BuildContext context) {
    if (items.isEmpty) return const SizedBox.shrink();
    return SectionCard(
      title: 'Les toca volver a comprar',
      icon: Icons.local_cafe_outlined,
      subtitle: 'Clientes cuya última compra ya debe estar por acabarse.',
      child: Column(children: [
        for (final r in items.take(8))
          ListTile(
            contentPadding: EdgeInsets.zero,
            title: Text(r.name),
            subtitle: Text([
              if (r.product.isNotEmpty) r.product,
              'hace ${r.days} días',
            ].join(' · ')),
            trailing: Wrap(children: [
              if (r.phone.isNotEmpty)
                IconButton(
                  tooltip: 'Escribirle por WhatsApp',
                  icon: const Icon(Icons.chat_outlined, color: _green),
                  onPressed: () async {
                    await whatsappPhone(context, r.phone, text: r.message);
                    if (context.mounted) {
                      await _mark(context, r, done: false, msg: 'Si no compra, te lo recuerdo en 5 días.');
                    }
                  },
                ),
              PopupMenuButton<String>(
                onSelected: (v) => _mark(context, r,
                    done: v == 'listo', msg: v == 'listo' ? 'Listo ✅' : 'Te lo recuerdo en 5 días'),
                itemBuilder: (_) => const [
                  PopupMenuItem(value: 'listo', child: Text('Ya compró / no quiere')),
                  PopupMenuItem(value: 'posponer', child: Text('Recordar en 5 días')),
                ],
              ),
            ]),
          ),
        if (items.length > 8)
          Text('Y ${items.length - 8} más.', style: TextStyle(color: Theme.of(context).colorScheme.outline)),
      ]),
    );
  }
}
