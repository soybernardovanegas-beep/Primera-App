import 'package:flutter/material.dart';

import '../widgets/common.dart';
import 'clients_screens.dart' show QuietPartnersCard;
import 'sheets_api.dart';
import 'sheets_extras.dart' show formatCop;
import 'sheets_models.dart';
import 'sheets_native.dart';
import 'team_screens.dart';

final _pts = pointsFormat;
const _orange = Color(0xFFFFA726);
const _green = Color(0xFF2EBD85);

String _num(num v) => _pts.format(v);

String _shortDate(DateTime d) => appointmentLabel(d, withTime: false);

Future<DateTime?> _pickDate(BuildContext context, DateTime? initial, {DateTime? last}) {
  final now = DateTime.now();
  return showDatePicker(
    context: context,
    initialDate: initial ?? now,
    firstDate: DateTime(now.year - 2),
    lastDate: last ?? DateTime(now.year + 2),
  );
}

// ---------------------------------------------------------------------------
// Panel de socios
// ---------------------------------------------------------------------------

class PartnersScreen extends StatefulWidget {
  const PartnersScreen({super.key, required this.api});

  final SheetsApi api;

  @override
  State<PartnersScreen> createState() => _PartnersScreenState();
}

class _PartnersScreenState extends State<PartnersScreen> {
  PartnersOverview? _data;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final d = await widget.api.partners();
      if (mounted) {
        setState(() {
          _data = d;
          _error = null;
        });
      }
    } catch (e) {
      if (mounted) setState(() => _error = '$e');
    }
  }

  Future<void> _quickAdd() async {
    final saved = await showQuickPartnersSheet(context, widget.api);
    if (saved == true) _load();
  }

  Future<void> _newPartner() async {
    final saved = await showPartnerEditor(context, widget.api, partners: _data?.partners ?? const []);
    if (saved != null) _load();
  }

  @override
  Widget build(BuildContext context) {
    final d = _data;
    return Scaffold(
      appBar: AppBar(
        title: const Text('Socios'),
        actions: [
          IconButton(
            tooltip: 'Competencia del mes',
            onPressed: () =>
                Navigator.of(context).push(MaterialPageRoute(builder: (_) => CompetitionScreen(api: widget.api))),
            icon: const Icon(Icons.emoji_events_outlined),
          ),
          IconButton(
            tooltip: 'Plan de rango',
            onPressed: () =>
                Navigator.of(context).push(MaterialPageRoute(builder: (_) => RankPlanScreen(api: widget.api))),
            icon: const Icon(Icons.flag_outlined),
          ),
          IconButton(tooltip: 'Nuevo socio', onPressed: _newPartner, icon: const Icon(Icons.person_add_alt)),
        ],
      ),
      floatingActionButton: FloatingActionButton.extended(
        onPressed: _quickAdd,
        icon: const Icon(Icons.auto_awesome),
        label: const Text('Agregar con Gemini'),
      ),
      body: d == null
          ? Center(child: _error == null ? const CircularProgressIndicator() : Text(_error!))
          : RefreshIndicator(
              onRefresh: _load,
              child: ListView(
                padding: const EdgeInsets.fromLTRB(16, 8, 16, 96),
                children: [
                  _TeamCard(data: d),
                  QuietPartnersCard(
                    key: ValueKey(d),
                    api: widget.api,
                    onOpen: (id, name) async {
                      await Navigator.of(context).push(MaterialPageRoute(
                          builder: (_) => PartnerDetailScreen(api: widget.api, partnerId: id, name: name)));
                      _load();
                    },
                  ),
                  if (d.partners.isEmpty)
                    Padding(
                      padding: const EdgeInsets.only(top: 24),
                      child: Column(children: [
                        const EmptyState(
                          icon: Icons.groups_2_outlined,
                          message: 'Aún no tienes socios. Agrega a las personas de tu equipo con las que trabajas '
                              'directamente, o dile a Gemini algo como:\n\n"Agrega a Carlos, Andrea y Julián, '
                              'seguimientos de Andrés, se les presentó el 3 de enero"',
                        ),
                        OutlinedButton.icon(
                          onPressed: _newPartner,
                          icon: const Icon(Icons.person_add_alt),
                          label: const Text('Agregar un socio'),
                        ),
                      ]),
                    ),
                  // Los socios de tus socios se ven dentro de la ficha de quien los patrocina.
                  for (final p in d.partners.where((p) => p.direct))
                    _PartnerCard(
                      partner: p,
                      onTap: () async {
                        await Navigator.of(context).push(MaterialPageRoute(
                            builder: (_) => PartnerDetailScreen(api: widget.api, partnerId: p.id, name: p.name)));
                        _load();
                      },
                    ),
                ],
              ),
            ),
    );
  }
}

class _TeamCard extends StatelessWidget {
  const _TeamCard({required this.data});

  final PartnersOverview data;

  @override
  Widget build(BuildContext context) {
    final m = data.month;
    final prev = data.previousMonth;
    final arrow = m.points > prev.points ? ' ⬆️' : m.points < prev.points ? ' ⬇️' : '';
    return SectionCard(
      title: 'Producción del equipo este mes',
      icon: Icons.insights_outlined,
      child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Row(children: [
          _Stat(value: '${_num(m.points)}$arrow', label: 'puntos'),
          _Stat(value: formatCop(m.sales), label: 'en ventas'),
          _Stat(value: _num(m.signups), label: 'inscritos'),
        ]),
        const SizedBox(height: 8),
        Text('Mes pasado: ${_num(prev.points)} puntos · ${formatCop(prev.sales)} · ${_num(prev.signups)} inscritos',
            style: TextStyle(color: Theme.of(context).colorScheme.outline, fontSize: 12)),
        const SizedBox(height: 8),
        Wrap(spacing: 8, runSpacing: 4, children: [
          Pill(label: '👥 ${data.partners.length} socios'),
          Pill(label: '📋 ${data.active} prospectos en seguimiento'),
          if (data.dueToday > 0) Pill(label: '⏰ ${data.dueToday} para hoy', color: _orange),
        ]),
      ]),
    );
  }
}

class _Stat extends StatelessWidget {
  const _Stat({required this.value, required this.label});

  final String value;
  final String label;

  @override
  Widget build(BuildContext context) => Expanded(
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          FittedBox(
            fit: BoxFit.scaleDown,
            alignment: Alignment.centerLeft,
            child: Text(value, style: Theme.of(context).textTheme.titleLarge),
          ),
          Text(label, style: TextStyle(color: Theme.of(context).colorScheme.outline)),
        ]),
      );
}

class _GoalBar extends StatelessWidget {
  const _GoalBar({required this.partner});

  final Partner partner;

  @override
  Widget build(BuildContext context) {
    final s = partner.summary;
    if (partner.goal <= 0) {
      return Text('${_num(s.month.points)} puntos este mes (sin meta)',
          style: TextStyle(color: Theme.of(context).colorScheme.outline));
    }
    final pct = (s.goalPercent ?? 0).clamp(0, 999);
    return Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
      Text('${_num(s.month.points)} de ${_num(partner.goal)} puntos ($pct %)'),
      const SizedBox(height: 4),
      ClipRRect(
        borderRadius: BorderRadius.circular(4),
        child: LinearProgressIndicator(
          value: (pct / 100).clamp(0, 1).toDouble(),
          minHeight: 8,
          color: pct >= 100 ? _green : gold,
        ),
      ),
    ]);
  }
}

class _PartnerCard extends StatelessWidget {
  const _PartnerCard({required this.partner, required this.onTap});

  final Partner partner;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final s = partner.summary;
    return Card(
      child: InkWell(
        borderRadius: BorderRadius.circular(12),
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.all(16),
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Row(children: [
              Expanded(child: Text(partner.name, style: Theme.of(context).textTheme.titleMedium)),
              if (partner.rank.isNotEmpty) Pill(label: partner.rank),
              const Icon(Icons.chevron_right),
            ]),
            const SizedBox(height: 8),
            _GoalBar(partner: partner),
            const SizedBox(height: 8),
            Wrap(spacing: 6, runSpacing: 4, children: [
              Pill(label: '📋 ${s.active} en seguimiento'),
              if (s.dueToday > 0) Pill(label: '⏰ ${s.dueToday} para hoy', color: _orange),
              if (s.interested > 0) Pill(label: '⭐ ${s.interested} interesados', color: const Color(0xFF66BB6A)),
              if (s.signedUp > 0) Pill(label: '🎉 ${s.signedUp} inscritos', color: _green),
              if (s.month.sales > 0) Pill(label: '💰 ${formatCop(s.month.sales)}'),
              if (s.month.signups > 0) Pill(label: '✍️ ${_num(s.month.signups)} inscripciones', color: _green),
              if (s.teamTotal > 0)
                Pill(
                  label: '👥 ${s.teamTotal} en su equipo · ${_num(s.groupMonth.points)} pts del grupo',
                  color: const Color(0xFF42A5F5),
                ),
            ]),
            if ((s.daysIdle ?? 0) >= 7)
              Padding(
                padding: const EdgeInsets.only(top: 8),
                child: Text('Sin actividad registrada hace ${s.daysIdle} días: escríbele.',
                    style: const TextStyle(color: _orange)),
              )
            else if (s.lastActivity == null)
              Padding(
                padding: const EdgeInsets.only(top: 8),
                child: Text('Todavía no hay actividad registrada.',
                    style: TextStyle(color: Theme.of(context).colorScheme.outline)),
              ),
          ]),
        ),
      ),
    );
  }
}

// ---------------------------------------------------------------------------
// Ficha de un socio
// ---------------------------------------------------------------------------

class PartnerDetailScreen extends StatefulWidget {
  const PartnerDetailScreen({super.key, required this.api, required this.partnerId, required this.name});

  final SheetsApi api;
  final String partnerId;
  final String name;

  @override
  State<PartnerDetailScreen> createState() => _PartnerDetailScreenState();
}

class _PartnerDetailScreenState extends State<PartnerDetailScreen> {
  PartnerDetail? _data;
  String? _error;
  List<Partner> _partners = const [];

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    widget.api.partners().then((o) {
      if (mounted) _partners = o.partners;
    }).catchError((_) {});
    try {
      final d = await widget.api.partner(widget.partnerId);
      if (mounted) {
        setState(() {
          _data = d;
          _error = null;
        });
      }
    } catch (e) {
      if (mounted) setState(() => _error = '$e');
    }
  }

  Future<void> _addFollowUps() async {
    final ok = await showDialog<bool>(
      context: context,
      builder: (_) => _AddFollowUpsDialog(api: widget.api, partnerId: widget.partnerId, partnerName: widget.name),
    );
    if (ok == true) _load();
  }

  Future<void> _addProduction() async {
    final ok = await showDialog<bool>(
      context: context,
      builder: (_) => _ProductionDialog(api: widget.api, partnerId: widget.partnerId),
    );
    if (ok == true) _load();
  }

  @override
  Widget build(BuildContext context) {
    final d = _data;
    final p = d?.partner;
    return DefaultTabController(
      length: 3,
      child: Scaffold(
        appBar: AppBar(
          title: Text(p?.name ?? widget.name),
          actions: [
            if (p != null && p.phone.isNotEmpty) ...[
              IconButton(
                tooltip: 'WhatsApp',
                icon: const Icon(Icons.chat_outlined),
                onPressed: () => whatsappPhone(context, p.phone),
              ),
              IconButton(
                tooltip: 'Llamar',
                icon: const Icon(Icons.call_outlined),
                onPressed: () => callPhone(context, p.phone),
              ),
            ],
            if (p != null)
              IconButton(
                tooltip: 'Editar socio',
                icon: const Icon(Icons.edit_outlined),
                onPressed: () async {
                  final saved = await showPartnerEditor(context, widget.api, partner: p, partners: _partners);
                  if (saved != null) _load();
                },
              ),
          ],
          bottom: TabBar(tabs: [
            Tab(text: 'Seguimientos${d == null ? '' : ' (${d.followUps.where((f) => !f.closed).length})'}'),
            const Tab(text: 'Producción'),
            Tab(text: 'Equipo${d == null || d.team.isEmpty ? '' : ' (${d.team.length})'}'),
          ]),
        ),
        body: d == null
            ? Center(child: _error == null ? const CircularProgressIndicator() : Text(_error!))
            : TabBarView(children: [
                RefreshIndicator(
                  onRefresh: _load,
                  child: ListView(
                    padding: const EdgeInsets.fromLTRB(16, 12, 16, 32),
                    children: [
                      Row(children: [
                        Expanded(
                          child: FilledButton.icon(
                            onPressed: _addFollowUps,
                            icon: const Icon(Icons.person_add_alt),
                            label: const Text('Agregar'),
                          ),
                        ),
                        const SizedBox(width: 8),
                        Expanded(
                          child: OutlinedButton.icon(
                            onPressed: () async {
                              final saved = await showQuickPartnersSheet(context, widget.api,
                                  hint: 'Agrega a Carlos y Andrea, seguimientos de ${d.partner.name.split(' ').first}, presentados hoy');
                              if (saved == true) _load();
                            },
                            icon: const Icon(Icons.auto_awesome),
                            label: const Text('Con Gemini'),
                          ),
                        ),
                      ]),
                      const SizedBox(height: 12),
                      if (d.followUps.isEmpty)
                        const EmptyState(icon: Icons.checklist, message: 'Este socio aún no tiene seguimientos.'),
                      for (final f in d.followUps)
                        _FollowUpTile(
                          followUp: f,
                          today: d.today,
                          onTap: () async {
                            final changed = await showFollowUpSheet(context, widget.api, f);
                            if (changed == true) _load();
                          },
                        ),
                    ],
                  ),
                ),
                RefreshIndicator(
                  onRefresh: _load,
                  child: ListView(
                    padding: const EdgeInsets.fromLTRB(16, 12, 16, 32),
                    children: [
                      _GoalBar(partner: d.partner),
                      const SizedBox(height: 12),
                      FilledButton.icon(
                        onPressed: _addProduction,
                        icon: const Icon(Icons.add_chart),
                        label: const Text('Registrar producción'),
                      ),
                      const SizedBox(height: 12),
                      SectionCard(
                        title: 'Puntos por mes',
                        icon: Icons.bar_chart,
                        child: _MonthsChart(months: d.months, goal: d.partner.goal),
                      ),
                      SectionCard(
                        title: 'Este mes',
                        icon: Icons.calendar_month_outlined,
                        child: Row(children: [
                          _Stat(value: _num(d.partner.summary.month.points), label: 'puntos'),
                          _Stat(value: formatCop(d.partner.summary.month.sales), label: 'ventas'),
                          _Stat(value: _num(d.partner.summary.month.signups), label: 'inscritos'),
                        ]),
                      ),
                      if (d.production.isEmpty)
                        const EmptyState(icon: Icons.add_chart, message: 'Aún no hay producción registrada.'),
                      for (final e in d.production)
                        ListTile(
                          contentPadding: EdgeInsets.zero,
                          leading: Text(e.type == 'Puntos' ? '⭐' : e.type == 'Venta' ? '💰' : '✍️',
                              style: const TextStyle(fontSize: 22)),
                          title: Text(e.type == 'Puntos'
                              ? '${_num(e.quantity)} puntos'
                              : e.type == 'Venta'
                                  ? '${formatCop(e.value)}${e.quantity > 0 ? ' · ${_num(e.quantity)} und.' : ''}'
                                  : '${_num(e.quantity)} ${e.quantity == 1 ? 'inscripción' : 'inscripciones'}'),
                          subtitle: Text([_shortDate(e.date), if (e.notes.isNotEmpty) e.notes].join(' · ')),
                        ),
                    ],
                  ),
                ),
                RefreshIndicator(
                  onRefresh: _load,
                  child: ListView(
                    padding: const EdgeInsets.fromLTRB(16, 12, 16, 32),
                    children: [
                      if (d.partner.sponsorName.isNotEmpty)
                        Padding(
                          padding: const EdgeInsets.only(bottom: 8),
                          child: Text('Entró con ${d.partner.sponsorName}.',
                              style: TextStyle(color: Theme.of(context).colorScheme.outline)),
                        ),
                      if (d.team.isNotEmpty)
                        SectionCard(
                          title: 'Producción del grupo este mes',
                          icon: Icons.groups_2_outlined,
                          child: Row(children: [
                            _Stat(value: _num(d.partner.summary.groupMonth.points), label: 'puntos'),
                            _Stat(value: formatCop(d.partner.summary.groupMonth.sales), label: 'ventas'),
                            _Stat(value: '${d.partner.summary.teamTotal}', label: 'en su equipo'),
                          ]),
                        ),
                      FilledButton.icon(
                        onPressed: () async {
                          final saved = await showPartnerEditor(context, widget.api,
                              sponsor: d.partner, partners: _partners);
                          if (saved != null) _load();
                        },
                        icon: const Icon(Icons.person_add_alt),
                        label: Text('Agregar socio de ${d.partner.name.split(' ').first}'),
                      ),
                      const SizedBox(height: 12),
                      if (d.team.isEmpty)
                        EmptyState(
                          icon: Icons.account_tree_outlined,
                          message: 'Aquí verás a los socios que entren con ${d.partner.name.split(' ').first} '
                              '(tu segunda generación) y su producción.',
                        ),
                      for (final t in d.team)
                        _PartnerCard(
                          partner: t,
                          onTap: () async {
                            await Navigator.of(context).push(MaterialPageRoute(
                                builder: (_) => PartnerDetailScreen(api: widget.api, partnerId: t.id, name: t.name)));
                            _load();
                          },
                        ),
                    ],
                  ),
                ),
              ]),
      ),
    );
  }
}

class _MonthsChart extends StatelessWidget {
  const _MonthsChart({required this.months, required this.goal});

  final List<PartnerProduction> months;
  final num goal;

  static const _names = ['ene', 'feb', 'mar', 'abr', 'may', 'jun', 'jul', 'ago', 'sep', 'oct', 'nov', 'dic'];

  @override
  Widget build(BuildContext context) {
    final top = [goal, ...months.map((m) => m.points)].fold<num>(1, (a, b) => b > a ? b : a);
    return SizedBox(
      height: 140,
      child: Row(crossAxisAlignment: CrossAxisAlignment.end, children: [
        for (final m in months)
          Expanded(
            child: Padding(
              padding: const EdgeInsets.symmetric(horizontal: 4),
              child: Column(mainAxisAlignment: MainAxisAlignment.end, children: [
                Text(m.points > 0 ? _num(m.points) : '', style: const TextStyle(fontSize: 11)),
                const SizedBox(height: 2),
                Container(
                  height: 90 * (m.points / top).toDouble(),
                  decoration: BoxDecoration(
                    color: goal > 0 && m.points >= goal ? _green : gold,
                    borderRadius: const BorderRadius.vertical(top: Radius.circular(4)),
                  ),
                ),
                const SizedBox(height: 4),
                Text(
                  m.month.length >= 7 ? _names[(int.tryParse(m.month.substring(5, 7)) ?? 1) - 1] : '',
                  style: TextStyle(fontSize: 11, color: Theme.of(context).colorScheme.outline),
                ),
              ]),
            ),
          ),
      ]),
    );
  }
}

Color _statusColor(String s) => switch (s) {
      'Interesado' => const Color(0xFF66BB6A),
      'Inscrito' => _green,
      'No interesado' => const Color(0xFF9E9E9E),
      'Presentado' => const Color(0xFF42A5F5),
      _ => gold,
    };

class _FollowUpTile extends StatelessWidget {
  const _FollowUpTile({required this.followUp, required this.today, required this.onTap});

  final PartnerFollowUp followUp;
  final DateTime today;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final f = followUp;
    final due = f.dueOn(today);
    return Card(
      child: ListTile(
        onTap: onTap,
        title: Row(children: [
          Expanded(child: Text(f.name)),
          Pill(label: f.status, color: _statusColor(f.status)),
        ]),
        subtitle: Text([
          if (f.nextStep.isNotEmpty) f.nextStep,
          if (f.next != null && !f.closed) (due ? '⏰ ' : '') + _shortDate(f.next!),
          if (f.presentation != null) 'presentación ${_shortDate(f.presentation!)}',
        ].join(' · '), style: due ? const TextStyle(color: _orange) : null),
        trailing: f.phone.isEmpty
            ? null
            : IconButton(
                tooltip: 'WhatsApp',
                icon: const Icon(Icons.chat_outlined, color: _green),
                onPressed: () => whatsappPhone(context, f.phone),
              ),
      ),
    );
  }
}

/// Cambiar el estado, el próximo paso o anotar algo de un seguimiento.
Future<bool?> showFollowUpSheet(BuildContext context, SheetsApi api, PartnerFollowUp f) =>
    showModalBottomSheet<bool>(
      context: context,
      isScrollControlled: true,
      builder: (_) => _FollowUpSheet(api: api, followUp: f),
    );

class _FollowUpSheet extends StatefulWidget {
  const _FollowUpSheet({required this.api, required this.followUp});

  final SheetsApi api;
  final PartnerFollowUp followUp;

  @override
  State<_FollowUpSheet> createState() => _FollowUpSheetState();
}

class _FollowUpSheetState extends State<_FollowUpSheet> {
  late String _status = widget.followUp.status;
  late DateTime? _next = widget.followUp.next;
  late final _step = TextEditingController(text: widget.followUp.nextStep);
  late final _phone = TextEditingController(text: widget.followUp.phone);
  final _note = TextEditingController();
  bool _saving = false;

  @override
  void dispose() {
    _step.dispose();
    _phone.dispose();
    _note.dispose();
    super.dispose();
  }

  Future<void> _save() async {
    setState(() => _saving = true);
    final f = widget.followUp;
    final closing = (_status == 'Inscrito' || _status == 'No interesado') && !f.closed;
    try {
      await widget.api.updatePartnerFollowUp(
        f.id,
        status: _status,
        nextStep: closing ? null : _step.text.trim(),
        next: closing ? null : _next,
        clearNext: !closing && _next == null && f.next != null,
        note: _note.text.trim(),
        phone: _phone.text.trim() == f.phone ? null : _phone.text.trim(),
      );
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
    final f = widget.followUp;
    return Padding(
      padding: EdgeInsets.fromLTRB(16, 16, 16, 16 + MediaQuery.of(context).viewInsets.bottom),
      child: SingleChildScrollView(
        child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, mainAxisSize: MainAxisSize.min, children: [
          Text(f.name, style: Theme.of(context).textTheme.titleLarge),
          Text('Seguimiento de ${f.partner}', style: TextStyle(color: Theme.of(context).colorScheme.outline)),
          const SizedBox(height: 12),
          Wrap(spacing: 6, runSpacing: 6, children: [
            for (final s in partnerFollowUpStatuses)
              ChoiceChip(label: Text(s), selected: _status == s, onSelected: (_) => setState(() => _status = s)),
          ]),
          const SizedBox(height: 12),
          TextField(controller: _step, decoration: const InputDecoration(labelText: 'Próximo paso')),
          const SizedBox(height: 8),
          Row(children: [
            Expanded(
              child: OutlinedButton.icon(
                onPressed: () async {
                  final d = await _pickDate(context, _next);
                  if (d != null) setState(() => _next = d);
                },
                icon: const Icon(Icons.event_outlined),
                label: Text(_next == null ? 'Sin fecha de seguimiento' : 'Seguimiento: ${_shortDate(_next!)}'),
              ),
            ),
            if (_next != null)
              IconButton(tooltip: 'Quitar fecha', onPressed: () => setState(() => _next = null), icon: const Icon(Icons.close)),
          ]),
          const SizedBox(height: 8),
          TextField(
            controller: _phone,
            keyboardType: TextInputType.phone,
            decoration: const InputDecoration(labelText: 'Teléfono (opcional)'),
          ),
          const SizedBox(height: 8),
          TextField(
            controller: _note,
            minLines: 1,
            maxLines: 3,
            decoration: const InputDecoration(labelText: 'Anotar algo (opcional)'),
          ),
          if (f.notes.isNotEmpty) ...[
            const SizedBox(height: 12),
            Text(f.notes, style: TextStyle(color: Theme.of(context).colorScheme.outline, fontSize: 12)),
          ],
          const SizedBox(height: 16),
          FilledButton(onPressed: _saving ? null : _save, child: Text(_saving ? 'Guardando…' : 'Guardar')),
        ]),
      ),
    );
  }
}

class _AddFollowUpsDialog extends StatefulWidget {
  const _AddFollowUpsDialog({required this.api, required this.partnerId, required this.partnerName});

  final SheetsApi api;
  final String partnerId;
  final String partnerName;

  @override
  State<_AddFollowUpsDialog> createState() => _AddFollowUpsDialogState();
}

class _AddFollowUpsDialogState extends State<_AddFollowUpsDialog> {
  final _names = TextEditingController();
  DateTime? _presentation = DateTime.now();
  bool _saving = false;

  @override
  void dispose() {
    _names.dispose();
    super.dispose();
  }

  Future<void> _save() async {
    final people = _names.text
        .split(RegExp(r'[,\n;]|\by\b'))
        .map((n) => n.trim())
        .where((n) => n.isNotEmpty)
        .map((n) => PlanPerson(n))
        .toList();
    if (people.isEmpty) return;
    setState(() => _saving = true);
    try {
      final n = await widget.api.addPartnerFollowUps(widget.partnerId, people, presentation: _presentation);
      if (!mounted) return;
      showSnack(context, '$n ${n == 1 ? 'seguimiento agregado' : 'seguimientos agregados'} a ${widget.partnerName}');
      Navigator.pop(context, true);
    } catch (e) {
      if (mounted) {
        setState(() => _saving = false);
        showSnack(context, '$e');
      }
    }
  }

  @override
  Widget build(BuildContext context) => AlertDialog(
        title: Text('Seguimientos de ${widget.partnerName.split(' ').first}'),
        content: Column(mainAxisSize: MainAxisSize.min, children: [
          TextField(
            controller: _names,
            autofocus: true,
            minLines: 2,
            maxLines: 4,
            textCapitalization: TextCapitalization.words,
            decoration: const InputDecoration(labelText: 'Nombres', hintText: 'Carlos, Andrea, Julián'),
          ),
          const SizedBox(height: 8),
          OutlinedButton.icon(
            onPressed: () async {
              final d = await _pickDate(context, _presentation, last: DateTime.now().add(const Duration(days: 60)));
              if (d != null) setState(() => _presentation = d);
            },
            icon: const Icon(Icons.event_outlined),
            label: Text(_presentation == null ? 'Sin presentación' : 'Presentación: ${_shortDate(_presentation!)}'),
          ),
          if (_presentation != null)
            TextButton(onPressed: () => setState(() => _presentation = null), child: const Text('Aún no se les presenta')),
        ]),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Cancelar')),
          FilledButton(onPressed: _saving ? null : _save, child: const Text('Agregar')),
        ],
      );
}

class _ProductionDialog extends StatefulWidget {
  const _ProductionDialog({required this.api, required this.partnerId});

  final SheetsApi api;
  final String partnerId;

  @override
  State<_ProductionDialog> createState() => _ProductionDialogState();
}

class _ProductionDialogState extends State<_ProductionDialog> {
  String _type = 'Puntos';
  final _qty = TextEditingController();
  final _value = TextEditingController();
  final _note = TextEditingController();
  DateTime _date = DateTime.now();
  bool _saving = false;

  @override
  void dispose() {
    _qty.dispose();
    _value.dispose();
    _note.dispose();
    super.dispose();
  }

  num _parse(String s) => num.tryParse(s.replaceAll(RegExp(r'[^\d]'), '')) ?? 0;

  Future<void> _save() async {
    setState(() => _saving = true);
    try {
      await widget.api.addPartnerProduction(widget.partnerId,
          type: _type, quantity: _parse(_qty.text), value: _parse(_value.text), date: _date, note: _note.text.trim());
      if (mounted) Navigator.pop(context, true);
    } catch (e) {
      if (mounted) {
        setState(() => _saving = false);
        showSnack(context, '$e');
      }
    }
  }

  @override
  Widget build(BuildContext context) => AlertDialog(
        title: const Text('Registrar producción'),
        content: SingleChildScrollView(
          child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.stretch, children: [
            SegmentedButton<String>(
              showSelectedIcon: false,
              segments: const [
                ButtonSegment(value: 'Puntos', label: Text('Puntos')),
                ButtonSegment(value: 'Venta', label: Text('Venta')),
                ButtonSegment(value: 'Inscripción', label: Text('Inscrip.')),
              ],
              selected: {_type},
              onSelectionChanged: (v) => setState(() => _type = v.first),
            ),
            const SizedBox(height: 12),
            TextField(
              controller: _qty,
              keyboardType: TextInputType.number,
              decoration: InputDecoration(
                labelText: _type == 'Puntos' ? 'Puntos' : _type == 'Venta' ? 'Unidades (opcional)' : 'Cuántas (1 si dejas vacío)',
              ),
            ),
            if (_type == 'Venta')
              TextField(
                controller: _value,
                keyboardType: TextInputType.number,
                decoration: const InputDecoration(labelText: 'Valor en pesos'),
              ),
            const SizedBox(height: 8),
            OutlinedButton.icon(
              onPressed: () async {
                final d = await _pickDate(context, _date, last: DateTime.now());
                if (d != null) setState(() => _date = d);
              },
              icon: const Icon(Icons.event_outlined),
              label: Text(_shortDate(_date)),
            ),
            TextField(controller: _note, decoration: const InputDecoration(labelText: 'Nota (opcional)')),
          ]),
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Cancelar')),
          FilledButton(onPressed: _saving ? null : _save, child: const Text('Guardar')),
        ],
      );
}

/// Crear o editar un socio. Devuelve el ID guardado (o null si se canceló).
///
/// [sponsor] deja elegido el patrocinador (al agregar un socio de un socio).
/// [partners] es la lista para elegir el patrocinador.
Future<String?> showPartnerEditor(
  BuildContext context,
  SheetsApi api, {
  Partner? partner,
  Partner? sponsor,
  List<Partner> partners = const [],
}) =>
    showDialog<String>(
      context: context,
      builder: (_) => _PartnerEditor(api: api, partner: partner, sponsor: sponsor, partners: partners),
    );

class _PartnerEditor extends StatefulWidget {
  const _PartnerEditor({required this.api, this.partner, this.sponsor, this.partners = const []});

  final SheetsApi api;
  final Partner? partner;
  final Partner? sponsor;
  final List<Partner> partners;

  @override
  State<_PartnerEditor> createState() => _PartnerEditorState();
}

class _PartnerEditorState extends State<_PartnerEditor> {
  late final _name = TextEditingController(text: widget.partner?.name ?? '');
  late final _phone = TextEditingController(text: widget.partner?.phone ?? '');
  late final _rank = TextEditingController(text: widget.partner?.rank ?? '');
  late final _goal = TextEditingController(
      text: (widget.partner?.goal ?? 0) > 0 ? '${widget.partner!.goal.round()}' : '');
  late final _notes = TextEditingController(text: widget.partner?.notes ?? '');
  late DateTime? _start = widget.partner?.start ?? DateTime.now();
  late bool _active = widget.partner?.active ?? true;
  late String _sponsor = widget.sponsor?.id ?? widget.partner?.sponsorId ?? '';
  bool _saving = false;

  /// Quiénes pueden ser patrocinadores: todos menos el mismo socio.
  List<({String id, String name})> get _sponsorOptions {
    final list = <String, String>{
      for (final p in widget.partners)
        if (p.id != widget.partner?.id) p.id: p.name,
      if (widget.sponsor != null) widget.sponsor!.id: widget.sponsor!.name,
      if (widget.partner != null && widget.partner!.sponsorId.isNotEmpty)
        widget.partner!.sponsorId: widget.partner!.sponsorName,
    };
    return [for (final e in list.entries) (id: e.key, name: e.value)];
  }

  @override
  void dispose() {
    for (final c in [_name, _phone, _rank, _goal, _notes]) {
      c.dispose();
    }
    super.dispose();
  }

  Future<void> _save() async {
    if (_name.text.trim().isEmpty) return;
    setState(() => _saving = true);
    try {
      final id = await widget.api.savePartner(
        id: widget.partner?.id,
        name: _name.text.trim(),
        phone: _phone.text.trim(),
        rank: _rank.text.trim(),
        goal: num.tryParse(_goal.text.replaceAll(RegExp(r'[^\d]'), '')) ?? 0,
        start: _start,
        notes: _notes.text.trim(),
        active: _active,
        sponsorId: _sponsor,
      );
      if (mounted) Navigator.pop(context, id);
    } catch (e) {
      if (mounted) {
        setState(() => _saving = false);
        showSnack(context, '$e');
      }
    }
  }

  @override
  Widget build(BuildContext context) => AlertDialog(
        title: Text(widget.partner == null ? 'Nuevo socio' : 'Editar socio'),
        content: SingleChildScrollView(
          child: Column(mainAxisSize: MainAxisSize.min, children: [
            TextField(
              controller: _name,
              autofocus: widget.partner == null,
              textCapitalization: TextCapitalization.words,
              decoration: const InputDecoration(labelText: 'Nombre'),
            ),
            TextField(controller: _phone, keyboardType: TextInputType.phone, decoration: const InputDecoration(labelText: 'Teléfono')),
            TextField(controller: _rank, decoration: const InputDecoration(labelText: 'Rango (opcional)')),
            TextField(
              controller: _goal,
              keyboardType: TextInputType.number,
              decoration: const InputDecoration(labelText: 'Meta de puntos del mes (opcional)'),
            ),
            const SizedBox(height: 8),
            OutlinedButton.icon(
              onPressed: () async {
                final d = await _pickDate(context, _start, last: DateTime.now());
                if (d != null) setState(() => _start = d);
              },
              icon: const Icon(Icons.event_outlined),
              label: Text(_start == null ? 'Fecha de inicio' : 'Inició: ${_shortDate(_start!)}'),
            ),
            TextField(controller: _notes, decoration: const InputDecoration(labelText: 'Notas (opcional)')),
            const SizedBox(height: 8),
            DropdownButtonFormField<String>(
              initialValue: _sponsor,
              isExpanded: true,
              decoration: const InputDecoration(labelText: 'Entró con'),
              items: [
                const DropdownMenuItem(value: '', child: Text('Contigo (socio directo)')),
                for (final o in _sponsorOptions) DropdownMenuItem(value: o.id, child: Text(o.name)),
              ],
              onChanged: (v) => setState(() => _sponsor = v ?? ''),
            ),
            if (widget.partner != null)
              SwitchListTile(
                contentPadding: EdgeInsets.zero,
                value: _active,
                onChanged: (v) => setState(() => _active = v),
                title: const Text('Activo en el panel'),
              ),
          ]),
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context), child: const Text('Cancelar')),
          FilledButton(onPressed: _saving ? null : _save, child: const Text('Guardar')),
        ],
      );
}

// ---------------------------------------------------------------------------
// Agregar rápido con Gemini
// ---------------------------------------------------------------------------

/// Escribe o dicta; Gemini lo convierte en acciones que revisas antes de guardar.
Future<bool?> showQuickPartnersSheet(BuildContext context, SheetsApi api, {String? hint}) =>
    showModalBottomSheet<bool>(
      context: context,
      isScrollControlled: true,
      useSafeArea: true,
      builder: (_) => _QuickPartnersSheet(api: api, hint: hint),
    );

class _QuickPartnersSheet extends StatefulWidget {
  const _QuickPartnersSheet({required this.api, this.hint});

  final SheetsApi api;
  final String? hint;

  @override
  State<_QuickPartnersSheet> createState() => _QuickPartnersSheetState();
}

class _QuickPartnersSheetState extends State<_QuickPartnersSheet> {
  static const _examples = [
    'Agrega a Carlos, Andrea y Julián, seguimientos de Andrés, se les presentó el 3 de enero',
    'Lucía hizo 180 puntos esta semana',
    'Andrés vendió 3 cajas por 450.000 ayer',
    'Nuevo socio: Pedro Gómez, meta 200 puntos',
  ];
  final _text = TextEditingController();
  PartnerPlan? _plan;
  bool _busy = false;

  @override
  void dispose() {
    _text.dispose();
    super.dispose();
  }

  Future<void> _dictate() async {
    final t = await SheetsNative.dictate(prompt: 'Di qué quieres agregar');
    if (t != null) setState(() => _text.text = _text.text.isEmpty ? t : '${_text.text} $t');
  }

  Future<void> _interpret() async {
    final t = _text.text.trim();
    if (t.isEmpty) return;
    FocusScope.of(context).unfocus();
    setState(() => _busy = true);
    try {
      final p = await widget.api.interpretPartners(t);
      if (mounted) setState(() => _plan = p);
    } catch (e) {
      if (mounted) showSnack(context, '$e');
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _apply() async {
    final plan = _plan!;
    final actions = plan.actions.where((a) => a.type != 'seguimientos' || a.people.isNotEmpty).toList();
    if (actions.any((a) => a.needsPartner)) {
      showSnack(context, 'Elige el socio de cada acción marcada en naranja.');
      return;
    }
    setState(() => _busy = true);
    try {
      final r = await widget.api.applyPartnerPlan(actions);
      if (!mounted) return;
      final parts = [
        if ((r['seguimientos'] ?? 0) > 0) '${r['seguimientos']} seguimientos',
        if ((r['produccion'] ?? 0) > 0) '${r['produccion']} registros de producción',
        if ((r['socios'] ?? 0) > 0) '${r['socios']} ${r['socios'] == 1 ? 'socio nuevo' : 'socios nuevos'}',
      ];
      showSnack(context, parts.isEmpty ? 'Nada que guardar' : 'Guardado: ${parts.join(', ')} ✅');
      Navigator.pop(context, true);
    } catch (e) {
      if (mounted) {
        setState(() => _busy = false);
        showSnack(context, '$e');
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final plan = _plan;
    final outline = Theme.of(context).colorScheme.outline;
    return Padding(
      padding: EdgeInsets.fromLTRB(16, 16, 16, 16 + MediaQuery.of(context).viewInsets.bottom),
      child: ListView(shrinkWrap: true, children: [
        Row(children: [
          const Icon(Icons.auto_awesome, color: gold),
          const SizedBox(width: 8),
          Expanded(child: Text('Agregar con Gemini', style: Theme.of(context).textTheme.titleLarge)),
          IconButton(onPressed: () => Navigator.pop(context), icon: const Icon(Icons.close)),
        ]),
        if (plan == null) ...[
          const SizedBox(height: 8),
          TextField(
            controller: _text,
            autofocus: true,
            minLines: 3,
            maxLines: 6,
            textCapitalization: TextCapitalization.sentences,
            decoration: InputDecoration(
              hintText: widget.hint ?? 'Ej.: agrega a Carlos, Andrea y Julián, seguimientos de Andrés, se les presentó el 3 de enero',
              suffixIcon: IconButton(tooltip: 'Dictar', onPressed: _busy ? null : _dictate, icon: const Icon(Icons.mic_none)),
            ),
          ),
          const SizedBox(height: 6),
          Text('Gemini solo recibe lo que escribes (los teléfonos no se le envían). Antes de guardar puedes revisar y corregir.',
              style: TextStyle(color: outline, fontSize: 12)),
          const SizedBox(height: 8),
          Wrap(spacing: 6, runSpacing: 6, children: [
            for (final e in _examples)
              ActionChip(label: Text(e, style: const TextStyle(fontSize: 12)), onPressed: () => setState(() => _text.text = e)),
          ]),
          const SizedBox(height: 12),
          FilledButton.icon(
            onPressed: _busy ? null : _interpret,
            icon: _busy
                ? const SizedBox(width: 18, height: 18, child: CircularProgressIndicator(strokeWidth: 2))
                : const Icon(Icons.auto_awesome),
            label: const Text('Revisar'),
          ),
        ] else ...[
          const SizedBox(height: 4),
          Text('"${_text.text.trim()}"', style: TextStyle(color: outline, fontStyle: FontStyle.italic)),
          const SizedBox(height: 8),
          for (final w in plan.warnings)
            Padding(
              padding: const EdgeInsets.only(bottom: 4),
              child: Text('⚠️ $w', style: const TextStyle(color: _orange)),
            ),
          for (final a in plan.actions) _PlanActionCard(action: a, partners: plan.partners, onChanged: () => setState(() {})),
          const SizedBox(height: 12),
          Row(children: [
            Expanded(
              child: OutlinedButton(
                onPressed: _busy ? null : () => setState(() => _plan = null),
                child: const Text('Corregir texto'),
              ),
            ),
            const SizedBox(width: 8),
            Expanded(
              child: FilledButton(
                onPressed: _busy ? null : _apply,
                child: Text(_busy ? 'Guardando…' : 'Guardar todo'),
              ),
            ),
          ]),
        ],
      ]),
    );
  }
}

class _PlanActionCard extends StatelessWidget {
  const _PlanActionCard({required this.action, required this.partners, required this.onChanged});

  final PartnerPlanAction action;
  final List<({String id, String name})> partners;
  final VoidCallback onChanged;

  Widget _partnerPicker(BuildContext context) {
    final a = action;
    const newValue = '__nuevo__';
    final options = {
      for (final p in partners) p.id: p.name,
      for (final o in a.options) o.id: o.name,
    };
    final value = a.partnerId.isNotEmpty ? a.partnerId : (a.newPartner ? newValue : null);
    return DropdownButtonFormField<String>(
      initialValue: value,
      isExpanded: true,
      decoration: InputDecoration(
        labelText: 'Socio',
        errorText: a.needsPartner ? 'Elige el socio' : null,
      ),
      items: [
        for (final e in options.entries) DropdownMenuItem(value: e.key, child: Text(e.value)),
        if (a.partnerText.isNotEmpty && a.options.isEmpty && !options.values.contains(a.partnerText))
          DropdownMenuItem(value: newValue, child: Text('Nuevo socio: ${a.partnerText}')),
      ],
      onChanged: (v) {
        if (v == newValue) {
          a.partnerId = '';
          a.newPartner = true;
          a.partnerName = a.partnerText;
        } else if (v != null) {
          a.partnerId = v;
          a.newPartner = false;
          a.partnerName = options[v] ?? '';
        }
        onChanged();
      },
    );
  }

  @override
  Widget build(BuildContext context) {
    final a = action;
    final outline = Theme.of(context).colorScheme.outline;
    return Card(
      shape: a.needsPartner
          ? RoundedRectangleBorder(borderRadius: BorderRadius.circular(12), side: const BorderSide(color: _orange))
          : null,
      child: Padding(
        padding: const EdgeInsets.all(12),
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: switch (a.type) {
          'seguimientos' => [
              const Text('📋 Seguimientos', style: TextStyle(fontWeight: FontWeight.bold)),
              _partnerPicker(context),
              const SizedBox(height: 8),
              Wrap(spacing: 6, runSpacing: 6, children: [
                for (final p in a.people)
                  InputChip(
                    label: Text(p.phone.isEmpty ? p.name : '${p.name} · ${p.phone}'),
                    onDeleted: () {
                      a.people.remove(p);
                      onChanged();
                    },
                  ),
              ]),
              const SizedBox(height: 4),
              Row(children: [
                Expanded(
                  child: TextButton.icon(
                    onPressed: () async {
                      final d = await _pickDate(context, a.date);
                      if (d != null) {
                        a.date = d;
                        if (a.status == 'En seguimiento') a.status = 'Presentado';
                        onChanged();
                      }
                    },
                    icon: const Icon(Icons.event_outlined),
                    label: Text(a.date == null ? 'Sin presentación' : 'Presentación: ${_shortDate(a.date!)}'),
                  ),
                ),
                DropdownButton<String>(
                  value: partnerFollowUpStatuses.contains(a.status) ? a.status : 'En seguimiento',
                  items: [for (final s in partnerFollowUpStatuses) DropdownMenuItem(value: s, child: Text(s))],
                  onChanged: (v) {
                    if (v != null) {
                      a.status = v;
                      onChanged();
                    }
                  },
                ),
              ]),
              if (a.note.isNotEmpty) Text(a.note, style: TextStyle(color: outline)),
            ],
          'produccion' => [
              Text(
                a.productionType == 'Puntos'
                    ? '⭐ ${_num(a.quantity)} puntos'
                    : a.productionType == 'Venta'
                        ? '💰 Venta de ${formatCop(a.value)}${a.quantity > 0 ? ' (${_num(a.quantity)} und.)' : ''}'
                        : '✍️ ${_num(a.quantity)} ${a.quantity == 1 ? 'inscripción' : 'inscripciones'}',
                style: const TextStyle(fontWeight: FontWeight.bold),
              ),
              _partnerPicker(context),
              TextButton.icon(
                onPressed: () async {
                  final d = await _pickDate(context, a.date, last: DateTime.now());
                  if (d != null) {
                    a.date = d;
                    onChanged();
                  }
                },
                icon: const Icon(Icons.event_outlined),
                label: Text(a.date == null ? 'Hoy' : _shortDate(a.date!)),
              ),
              if (a.note.isNotEmpty) Text(a.note, style: TextStyle(color: outline)),
            ],
          _ => [
              Text(a.existingId.isEmpty ? '👤 Nuevo socio: ${a.name}' : '👤 ${a.name}',
                  style: const TextStyle(fontWeight: FontWeight.bold)),
              if (a.sponsorName.isNotEmpty)
                Text('Entró con ${a.sponsorName}${a.newSponsor ? ' (socio nuevo)' : ''}'),
              Text([
                if (a.phone.isNotEmpty) a.phone,
                if (a.rank.isNotEmpty) a.rank,
                if (a.goal > 0) 'meta ${_num(a.goal)} puntos',
              ].join(' · '), style: TextStyle(color: outline)),
            ],
        }),
      ),
    );
  }
}
