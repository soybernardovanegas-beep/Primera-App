import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:intl/intl.dart';
import 'package:share_plus/share_plus.dart';

import '../widgets/common.dart';
import 'sheet_contact_screen.dart';
import 'sheets_api.dart';
import 'sheets_models.dart';
import 'sheets_native.dart';

const _green = Color(0xFF2EBD85);
const _orange = Color(0xFFFFA726);
const _red = Color(0xFFE57373);

String _day(DateTime d) => DateFormat("d 'de' MMM", 'es').format(d);

String _qty(num v) => v == v.roundToDouble() ? v.round().toString() : v.toString();

Future<void> _openContact(BuildContext context, SheetsApi api, SheetContact c) =>
    Navigator.of(context).push(MaterialPageRoute(builder: (_) => SheetContactScreen(api: api, contact: c)));

// ---------------------------------------------------------------------------
// "¿Cómo le fue?" y "Pide referidos" (tarjetas de Hoy)
// ---------------------------------------------------------------------------

class ClientNoticesCard extends StatelessWidget {
  const ClientNoticesCard({super.key, required this.api, required this.data, required this.onChanged});

  final SheetsApi api;
  final TodayData data;
  final VoidCallback onChanged;

  Future<bool> _mark(BuildContext context, ClientNotice n, String list, String result, {String? msg}) async {
    try {
      await api.markClient(n, list: list, result: result);
      if (msg != null && context.mounted) showSnack(context, msg);
      return true;
    } catch (e) {
      if (context.mounted) showSnack(context, '$e');
      return false;
    }
  }

  Future<void> _wentWell(BuildContext context, ClientNotice n) async {
    if (!await _mark(context, n, 'postventa', 'bien')) return;
    if (!context.mounted) return;
    final next = await showDialog<String>(
      context: context,
      builder: (context) => AlertDialog(
        title: Text('¡Qué bien que a ${n.name} le fue bien! ⭐'),
        content: const Text('Aprovecha: guarda lo que te dijo como testimonio o pídele referidos.'),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context), child: const Text('Ahora no')),
          TextButton(onPressed: () => Navigator.pop(context, 'referidos'), child: const Text('Agregar referidos')),
          FilledButton(onPressed: () => Navigator.pop(context, 'testimonio'), child: const Text('Guardar testimonio')),
        ],
      ),
    );
    if (!context.mounted) return;
    if (next == 'testimonio') {
      await showTestimonialEditor(context, api, initial: Testimonial(who: n.name));
    } else if (next == 'referidos') {
      await showAddReferrals(context, api, sno: n.sno, row: n.row, name: n.name);
    }
    onChanged();
  }

  @override
  Widget build(BuildContext context) {
    if (data.postSale.isEmpty && data.askReferrals.isEmpty) return const SizedBox.shrink();
    final muted = TextStyle(color: Theme.of(context).colorScheme.outline);
    return SectionCard(
      title: 'Tus clientes',
      icon: Icons.favorite_outline,
      subtitle: 'Pregunta cómo les fue y pide referidos a los que quedaron contentos.',
      child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        if (data.postSale.isNotEmpty) ...[
          Text('¿Cómo le fue?', style: Theme.of(context).textTheme.titleSmall),
          for (final n in data.postSale.take(6))
            ListTile(
              contentPadding: EdgeInsets.zero,
              title: Text(n.name),
              subtitle: Text([if (n.product.isNotEmpty) n.product, 'compró hace ${n.days} días'].join(' · ')),
              trailing: Wrap(children: [
                if (n.phone.isNotEmpty)
                  IconButton(
                    tooltip: 'Preguntarle por WhatsApp',
                    icon: const Icon(Icons.chat_outlined, color: _green),
                    onPressed: () => whatsappPhone(context, n.phone, text: n.message),
                  ),
                PopupMenuButton<String>(
                  tooltip: '¿Cómo le fue?',
                  onSelected: (v) async {
                    if (v == 'bien') return _wentWell(context, n);
                    final ok = await _mark(context, n, 'postventa', v,
                        msg: v == 'mal' ? 'Anotado. Escúchalo y busca cómo ayudarle 💪' : 'Listo ✅');
                    if (ok) onChanged();
                  },
                  itemBuilder: (_) => const [
                    PopupMenuItem(value: 'bien', child: Text('Le fue bien ⭐')),
                    PopupMenuItem(value: 'mal', child: Text('No le fue bien')),
                    PopupMenuItem(value: 'listo', child: Text('Listo, no preguntar')),
                  ],
                ),
              ]),
            ),
          if (data.postSale.length > 6) Text('Y ${data.postSale.length - 6} más.', style: muted),
        ],
        if (data.askReferrals.isNotEmpty) ...[
          if (data.postSale.isNotEmpty) const Divider(),
          Text('Pide referidos', style: Theme.of(context).textTheme.titleSmall),
          for (final n in data.askReferrals.take(6))
            ListTile(
              contentPadding: EdgeInsets.zero,
              title: Text(n.name),
              subtitle: Text([
                n.type == 'Inscripción' ? 'se inscribió' : (n.product.isNotEmpty ? n.product : 'compró'),
                'hace ${n.days} días',
              ].join(' · ')),
              trailing: Wrap(children: [
                if (n.phone.isNotEmpty)
                  IconButton(
                    tooltip: 'Pedirle referidos por WhatsApp',
                    icon: const Icon(Icons.chat_outlined, color: _green),
                    onPressed: () async {
                      await whatsappPhone(context, n.phone, text: n.message);
                      if (context.mounted && await _mark(context, n, 'referidos', 'pedido')) onChanged();
                    },
                  ),
                PopupMenuButton<String>(
                  tooltip: 'Referidos',
                  onSelected: (v) async {
                    if (v == 'agregar') {
                      final added = await showAddReferrals(context, api, sno: n.sno, row: n.row, name: n.name);
                      if (added > 0 && context.mounted) await _mark(context, n, 'referidos', 'pedido');
                      onChanged();
                      return;
                    }
                    final ok = await _mark(context, n, 'referidos', v == 'pedido' ? 'pedido' : 'listo', msg: 'Listo ✅');
                    if (ok) onChanged();
                  },
                  itemBuilder: (_) => const [
                    PopupMenuItem(value: 'agregar', child: Text('Me dio referidos')),
                    PopupMenuItem(value: 'pedido', child: Text('Ya se los pedí')),
                    PopupMenuItem(value: 'listo', child: Text('No pedirle')),
                  ],
                ),
              ]),
            ),
          if (data.askReferrals.length > 6) Text('Y ${data.askReferrals.length - 6} más.', style: muted),
        ],
      ]),
    );
  }
}

// ---------------------------------------------------------------------------
// Referidos
// ---------------------------------------------------------------------------

/// Agrega varios referidos de una persona. Devuelve cuántos se agregaron.
Future<int> showAddReferrals(BuildContext context, SheetsApi api, {String sno = '', int row = 0, String name = ''}) async {
  final added = await showDialog<int>(
    context: context,
    builder: (_) => _ReferralsDialog(api: api, sno: sno, row: row, name: name),
  );
  return added ?? 0;
}

class _ReferralsDialog extends StatefulWidget {
  const _ReferralsDialog({required this.api, required this.sno, required this.row, required this.name});

  final SheetsApi api;
  final String sno;
  final int row;
  final String name;

  @override
  State<_ReferralsDialog> createState() => _ReferralsDialogState();
}

class _ReferralsDialogState extends State<_ReferralsDialog> {
  final _text = TextEditingController();
  bool _saving = false;
  List<String> _errors = const [];

  @override
  void dispose() {
    _text.dispose();
    super.dispose();
  }

  Future<void> _dictate() async {
    final t = await SheetsNative.dictate(prompt: 'Dime los nombres y teléfonos');
    if (t == null || !mounted) return;
    setState(() => _text.text = _text.text.trim().isEmpty ? t : '${_text.text.trim()}\n$t');
  }

  Future<void> _save() async {
    final people = parsePeopleLines(_text.text);
    if (people.isEmpty) {
      showSnack(context, 'Escribe al menos un nombre');
      return;
    }
    setState(() => _saving = true);
    try {
      final r = await widget.api.addReferrals(people, sno: widget.sno, row: widget.row, name: widget.name);
      if (!mounted) return;
      if (r.errors.isEmpty) {
        showSnack(context, r.added.length == 1 ? '1 referido agregado 🙌' : '${r.added.length} referidos agregados 🙌');
        Navigator.pop(context, r.added.length);
      } else {
        setState(() {
          _errors = r.errors;
          _saving = false;
          _text.clear();
        });
        if (r.added.isNotEmpty) showSnack(context, 'Se agregaron ${r.added.length}');
      }
    } catch (e) {
      if (mounted) {
        setState(() => _saving = false);
        showSnack(context, '$e');
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final people = parsePeopleLines(_text.text);
    return AlertDialog(
      title: Text(widget.name.isEmpty ? 'Agregar referidos' : 'Referidos de ${widget.name}'),
      content: SingleChildScrollView(
        child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          TextField(
            controller: _text,
            minLines: 3,
            maxLines: 8,
            autofocus: true,
            onChanged: (_) => setState(() {}),
            decoration: InputDecoration(
              labelText: 'Un nombre y su teléfono por línea',
              hintText: 'Rita Ruiz 300 111 2233\nSaúl 310 555 6677',
              suffixIcon: IconButton(tooltip: 'Dictar', icon: const Icon(Icons.mic_none), onPressed: _dictate),
            ),
          ),
          const SizedBox(height: 8),
          if (people.isNotEmpty)
            Text(people.map((p) => p.phone.isEmpty ? p.name : '${p.name} (${p.phone})').join(' · '),
                style: Theme.of(context).textTheme.bodySmall),
          for (final e in _errors)
            Padding(
              padding: const EdgeInsets.only(top: 6),
              child: Text(e, style: const TextStyle(color: _red)),
            ),
        ]),
      ),
      actions: [
        TextButton(onPressed: _saving ? null : () => Navigator.pop(context), child: const Text('Cancelar')),
        FilledButton(
          onPressed: _saving ? null : _save,
          child: Text(people.length > 1 ? 'Agregar ${people.length}' : 'Agregar'),
        ),
      ],
    );
  }
}

class ReferralsScreen extends StatefulWidget {
  const ReferralsScreen({super.key, required this.api});

  final SheetsApi api;

  @override
  State<ReferralsScreen> createState() => _ReferralsScreenState();
}

class _ReferralsScreenState extends State<ReferralsScreen> {
  ({List<ReferralRank> ranking, int total, int signedUp})? _data;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final d = await widget.api.referrals();
      if (mounted) setState(() => _data = d);
    } catch (e) {
      if (mounted) setState(() => _error = '$e');
    }
  }

  @override
  Widget build(BuildContext context) {
    final d = _data;
    return Scaffold(
      appBar: AppBar(title: const Text('Referidos')),
      body: d == null
          ? Center(child: _error == null ? const CircularProgressIndicator() : Text(_error!))
          : RefreshIndicator(
              onRefresh: _load,
              child: ListView(padding: const EdgeInsets.all(16), children: [
                Row(children: [
                  _Stat(label: 'Referidos', value: '${d.total}'),
                  _Stat(label: 'Se inscribieron', value: '${d.signedUp}'),
                ]),
                const SizedBox(height: 12),
                if (d.ranking.isEmpty)
                  const EmptyState(
                    icon: Icons.diversity_3_outlined,
                    message: 'Aún no tienes referidos. Cuando un cliente quede contento, la app te avisa en Hoy '
                        'para que le pidas 2 o 3 nombres.',
                  )
                else
                  SectionCard(
                    title: 'Quién te trae más gente',
                    icon: Icons.emoji_events_outlined,
                    child: Column(children: [
                      for (final (i, r) in d.ranking.indexed)
                        ListTile(
                          contentPadding: EdgeInsets.zero,
                          leading: CircleAvatar(child: Text(i < 3 ? ['🥇', '🥈', '🥉'][i] : '${i + 1}')),
                          title: Text(r.name),
                          subtitle: Text([
                            r.total == 1 ? '1 referido' : '${r.total} referidos',
                            if (r.interested > 0) '${r.interested} interesados',
                            if (r.signedUp > 0) '${r.signedUp} inscritos',
                          ].join(' · ')),
                        ),
                    ]),
                  ),
              ]),
            ),
    );
  }
}

class _Stat extends StatelessWidget {
  const _Stat({required this.label, required this.value});

  final String label;
  final String value;

  @override
  Widget build(BuildContext context) => Expanded(
        child: Card(
          child: Padding(
            padding: const EdgeInsets.all(12),
            child: Column(children: [
              Text(value, style: Theme.of(context).textTheme.headlineSmall),
              Text(label, textAlign: TextAlign.center),
            ]),
          ),
        ),
      );
}

// ---------------------------------------------------------------------------
// Testimonios
// ---------------------------------------------------------------------------

/// Envía un testimonio: por WhatsApp al contacto si tiene número; si no, se comparte.
Future<void> sendTestimonial(BuildContext context, SheetsApi api, Testimonial t, {SheetContact? contact}) async {
  final text = contact != null && contact.firstName.isNotEmpty
      ? 'Hola ${contact.firstName} 😊 Mira lo que me contó ${t.who.isEmpty ? 'una clienta' : t.who}:\n\n${t.shareText}'
      : t.shareText;
  if (contact != null && contact.phone.isNotEmpty) {
    await whatsappPhone(context, contact.phone, text: text);
  } else {
    await SharePlus.instance.share(ShareParams(text: text));
  }
  try {
    await api.useTestimonial(t, contact: contact);
  } catch (_) {
    // Contar el envío no es crítico.
  }
}

/// Crea o edita un testimonio. Devuelve true si se guardó.
Future<bool> showTestimonialEditor(BuildContext context, SheetsApi api, {Testimonial initial = const Testimonial()}) async {
  final saved = await showModalBottomSheet<bool>(
    context: context,
    isScrollControlled: true,
    builder: (_) => _TestimonialForm(api: api, initial: initial),
  );
  return saved == true;
}

class _TestimonialForm extends StatefulWidget {
  const _TestimonialForm({required this.api, required this.initial});

  final SheetsApi api;
  final Testimonial initial;

  @override
  State<_TestimonialForm> createState() => _TestimonialFormState();
}

class _TestimonialFormState extends State<_TestimonialForm> {
  late final _who = TextEditingController(text: widget.initial.who);
  late final _benefit = TextEditingController(text: widget.initial.benefit);
  late final _for = TextEditingController(text: widget.initial.forWhom);
  late final _text = TextEditingController(text: widget.initial.text);
  late final _link = TextEditingController(text: widget.initial.link);
  bool _saving = false;

  @override
  void dispose() {
    for (final c in [_who, _benefit, _for, _text, _link]) {
      c.dispose();
    }
    super.dispose();
  }

  Future<void> _save() async {
    if (_text.text.trim().isEmpty && _link.text.trim().isEmpty) {
      showSnack(context, 'Escribe el testimonio o pega el enlace');
      return;
    }
    setState(() => _saving = true);
    try {
      await widget.api.saveTestimonial(Testimonial(
        id: widget.initial.id,
        who: _who.text.trim(),
        benefit: _benefit.text.trim(),
        forWhom: _for.text.trim(),
        text: _text.text.trim(),
        link: _link.text.trim(),
      ));
      if (!mounted) return;
      showSnack(context, 'Testimonio guardado ✅');
      Navigator.pop(context, true);
    } catch (e) {
      if (mounted) {
        setState(() => _saving = false);
        showSnack(context, '$e');
      }
    }
  }

  @override
  Widget build(BuildContext context) => Padding(
        padding: EdgeInsets.fromLTRB(16, 16, 16, 16 + MediaQuery.of(context).viewInsets.bottom),
        child: SingleChildScrollView(
          child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.stretch, children: [
            Text(widget.initial.id.isEmpty ? 'Nuevo testimonio' : 'Editar testimonio',
                style: Theme.of(context).textTheme.titleLarge),
            const SizedBox(height: 12),
            TextField(controller: _who, decoration: const InputDecoration(labelText: '¿Quién? (ej. Doña Rosa)')),
            const SizedBox(height: 8),
            TextField(controller: _benefit, decoration: const InputDecoration(labelText: 'Beneficio (ej. más energía)')),
            const SizedBox(height: 8),
            TextField(
              controller: _for,
              decoration: const InputDecoration(labelText: 'Le sirve a… (ej. mamás, deportistas)'),
            ),
            const SizedBox(height: 8),
            TextField(
              controller: _text,
              minLines: 2,
              maxLines: 6,
              decoration: InputDecoration(
                labelText: 'Lo que dijo, con sus palabras',
                suffixIcon: IconButton(
                  tooltip: 'Dictar',
                  icon: const Icon(Icons.mic_none),
                  onPressed: () async {
                    final t = await SheetsNative.dictate(prompt: '¿Qué te dijo?');
                    if (t != null && mounted) setState(() => _text.text = t);
                  },
                ),
              ),
            ),
            const SizedBox(height: 8),
            TextField(
              controller: _link,
              keyboardType: TextInputType.url,
              decoration: const InputDecoration(labelText: 'Enlace de la foto o el video (opcional)'),
            ),
            const SizedBox(height: 16),
            FilledButton(onPressed: _saving ? null : _save, child: const Text('Guardar')),
          ]),
        ),
      );
}

class TestimonialsScreen extends StatefulWidget {
  const TestimonialsScreen({super.key, required this.api, this.contact});

  final SheetsApi api;

  /// Si se da, arriba salen los testimonios que mejor le van y se le envían a él.
  final SheetContact? contact;

  @override
  State<TestimonialsScreen> createState() => _TestimonialsScreenState();
}

class _TestimonialsScreenState extends State<TestimonialsScreen> {
  List<Testimonial>? _all;
  List<Testimonial> _suggested = const [];
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final all = await widget.api.testimonials();
      final c = widget.contact;
      final s = c == null || all.isEmpty ? null : await widget.api.suggestTestimonials(c);
      if (mounted) {
        setState(() {
          _all = all;
          _suggested = s?.suggested ?? const [];
          _error = null;
        });
      }
    } catch (e) {
      if (mounted) setState(() => _error = '$e');
    }
  }

  Future<void> _add() async {
    if (await showTestimonialEditor(context, widget.api)) _load();
  }

  Widget _tile(Testimonial t, {bool suggested = false}) => Card(
        child: ListTile(
          leading: Icon(t.link.isNotEmpty ? Icons.play_circle_outline : Icons.format_quote,
              color: suggested ? _green : null),
          title: Text(t.text.isNotEmpty ? t.text : t.link, maxLines: 3, overflow: TextOverflow.ellipsis),
          subtitle: Text([
            if (t.who.isNotEmpty) t.who,
            if (t.benefit.isNotEmpty) t.benefit,
            if (t.forWhom.isNotEmpty) 'para ${t.forWhom}',
            if (t.uses > 0) 'enviado ${t.uses} ${t.uses == 1 ? 'vez' : 'veces'}',
          ].join(' · ')),
          onTap: () async {
            if (await showTestimonialEditor(context, widget.api, initial: t)) _load();
          },
          trailing: Wrap(children: [
            IconButton(
              tooltip: widget.contact != null ? 'Enviárselo' : 'Compartir',
              icon: Icon(widget.contact != null ? Icons.send_outlined : Icons.share_outlined, color: _green),
              onPressed: () async {
                await sendTestimonial(context, widget.api, t, contact: widget.contact);
                _load();
              },
            ),
            PopupMenuButton<String>(
              onSelected: (v) async {
                if (v == 'copiar') {
                  await Clipboard.setData(ClipboardData(text: t.shareText));
                  if (mounted) showSnack(context, 'Copiado');
                } else if (v == 'borrar') {
                  if (!await confirm(context, title: '¿Borrar este testimonio?')) return;
                  try {
                    await widget.api.deleteTestimonial(t);
                    _load();
                  } catch (e) {
                    if (mounted) showSnack(context, '$e');
                  }
                }
              },
              itemBuilder: (_) => const [
                PopupMenuItem(value: 'copiar', child: Text('Copiar')),
                PopupMenuItem(value: 'borrar', child: Text('Borrar')),
              ],
            ),
          ]),
        ),
      );

  @override
  Widget build(BuildContext context) {
    final all = _all;
    final c = widget.contact;
    final shown = {for (final t in _suggested) t.id};
    return Scaffold(
      appBar: AppBar(title: Text(c == null ? 'Testimonios' : 'Testimonio para ${c.firstName.isEmpty ? c.name : c.firstName}')),
      floatingActionButton: FloatingActionButton.extended(
        onPressed: _add,
        icon: const Icon(Icons.add),
        label: const Text('Nuevo testimonio'),
      ),
      body: all == null
          ? Center(child: _error == null ? const CircularProgressIndicator() : Text(_error!))
          : RefreshIndicator(
              onRefresh: _load,
              child: ListView(padding: const EdgeInsets.fromLTRB(16, 8, 16, 96), children: [
                if (all.isEmpty)
                  const EmptyState(
                    icon: Icons.format_quote,
                    message: 'Guarda aquí lo que te dicen tus clientes (con sus palabras) o el enlace de su foto o '
                        'video. Cuando le escribas a un prospecto, la app te sugiere el que mejor le va.',
                  ),
                if (_suggested.isNotEmpty) ...[
                  Text('Los que mejor le van', style: Theme.of(context).textTheme.titleSmall),
                  for (final t in _suggested) _tile(t, suggested: true),
                  const SizedBox(height: 12),
                  if (all.length > _suggested.length) Text('Todos', style: Theme.of(context).textTheme.titleSmall),
                ],
                for (final t in all.where((t) => !shown.contains(t.id))) _tile(t),
              ]),
            ),
    );
  }
}

// ---------------------------------------------------------------------------
// Inventario
// ---------------------------------------------------------------------------

/// Pide un número (unidades) en un diálogo.
Future<num?> _askNumber(BuildContext context, String title, {String label = 'Unidades', num? initial}) async {
  final ctrl = TextEditingController(text: initial == null ? '' : _qty(initial));
  final v = await showDialog<num>(
    context: context,
    builder: (context) => AlertDialog(
      title: Text(title),
      content: TextField(
        controller: ctrl,
        autofocus: true,
        keyboardType: const TextInputType.numberWithOptions(decimal: true),
        decoration: InputDecoration(labelText: label),
        onSubmitted: (t) => Navigator.pop(context, num.tryParse(t.replaceAll(',', '.'))),
      ),
      actions: [
        TextButton(onPressed: () => Navigator.pop(context), child: const Text('Cancelar')),
        FilledButton(
          onPressed: () => Navigator.pop(context, num.tryParse(ctrl.text.replaceAll(',', '.'))),
          child: const Text('Guardar'),
        ),
      ],
    ),
  );
  ctrl.dispose();
  return v;
}

class InventoryScreen extends StatefulWidget {
  const InventoryScreen({super.key, required this.api});

  final SheetsApi api;

  @override
  State<InventoryScreen> createState() => _InventoryScreenState();
}

class _InventoryScreenState extends State<InventoryScreen> {
  ({List<StockItem> items, List<String> suggested})? _data;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final d = await widget.api.inventory();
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

  Future<void> _adjust(String product, {num? change, num? quantity, num? minimum}) async {
    try {
      final r = await widget.api.adjustInventory(product, change: change, quantity: quantity, minimum: minimum);
      if (mounted && r.low) showSnack(context, 'Quedan ${_qty(r.quantity)} de ${r.product}: pide más 📦');
      _load();
    } catch (e) {
      if (mounted) showSnack(context, '$e');
    }
  }

  Future<void> _newProduct([String name = '']) async {
    final product = TextEditingController(text: name);
    final qty = TextEditingController();
    final min = TextEditingController(text: '2');
    final ok = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Producto del inventario'),
        content: Column(mainAxisSize: MainAxisSize.min, children: [
          TextField(controller: product, autofocus: name.isEmpty, decoration: const InputDecoration(labelText: 'Producto')),
          TextField(
            controller: qty,
            autofocus: name.isNotEmpty,
            keyboardType: TextInputType.number,
            decoration: const InputDecoration(labelText: '¿Cuántas unidades tienes?'),
          ),
          TextField(
            controller: min,
            keyboardType: TextInputType.number,
            decoration: const InputDecoration(labelText: 'Avisarme cuando queden'),
          ),
        ]),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Cancelar')),
          FilledButton(onPressed: () => Navigator.pop(context, true), child: const Text('Guardar')),
        ],
      ),
    );
    final p = product.text.trim();
    final q = num.tryParse(qty.text.trim()) ?? 0;
    final m = num.tryParse(min.text.trim()) ?? 2;
    for (final c in [product, qty, min]) {
      c.dispose();
    }
    if (ok == true && p.isNotEmpty) await _adjust(p, quantity: q, minimum: m);
  }

  @override
  Widget build(BuildContext context) {
    final d = _data;
    final muted = TextStyle(color: Theme.of(context).colorScheme.outline);
    return Scaffold(
      appBar: AppBar(title: const Text('Inventario')),
      floatingActionButton: FloatingActionButton.extended(
        onPressed: _newProduct,
        icon: const Icon(Icons.add),
        label: const Text('Agregar producto'),
      ),
      body: d == null
          ? Center(child: _error == null ? const CircularProgressIndicator() : Text(_error!))
          : RefreshIndicator(
              onRefresh: _load,
              child: ListView(padding: const EdgeInsets.fromLTRB(16, 8, 16, 96), children: [
                if (d.items.isEmpty)
                  const EmptyState(
                    icon: Icons.inventory_2_outlined,
                    message: 'Anota cuántas unidades tienes de cada producto. Cada venta las descuenta sola y '
                        'te aviso cuando se estén acabando.',
                  ),
                for (final i in d.items)
                  Card(
                    child: ListTile(
                      leading: Icon(i.low ? Icons.warning_amber_rounded : Icons.inventory_2_outlined,
                          color: i.low ? _orange : null),
                      title: Text(i.product),
                      subtitle: Text([
                        'Quedan ${_qty(i.quantity)}',
                        'aviso en ${_qty(i.minimum)}',
                        if (i.updated != null) 'actualizado ${_day(i.updated!)}',
                      ].join(' · ')),
                      onTap: () async {
                        final v = await _askNumber(context, '¿Cuántas unidades de ${i.product} tienes?',
                            initial: i.quantity);
                        if (v != null) await _adjust(i.product, quantity: v);
                      },
                      trailing: Wrap(children: [
                        IconButton(
                          tooltip: 'Una menos',
                          icon: const Icon(Icons.remove_circle_outline),
                          onPressed: i.quantity <= 0 ? null : () => _adjust(i.product, change: -1),
                        ),
                        PopupMenuButton<String>(
                          onSelected: (v) async {
                            if (v == 'llego') {
                              final n = await _askNumber(context, '¿Cuántas unidades llegaron?');
                              if (n != null && n > 0) await _adjust(i.product, change: n);
                            } else if (v == 'minimo') {
                              final n = await _askNumber(context, 'Avisarme cuando queden', initial: i.minimum);
                              if (n != null) await _adjust(i.product, minimum: n);
                            } else if (v == 'borrar') {
                              if (!await confirm(context, title: '¿Quitar ${i.product} del inventario?')) return;
                              try {
                                await widget.api.deleteInventory(i.product);
                                _load();
                              } catch (e) {
                                if (mounted) showSnack(this.context, '$e');
                              }
                            }
                          },
                          itemBuilder: (_) => const [
                            PopupMenuItem(value: 'llego', child: Text('Llegó pedido')),
                            PopupMenuItem(value: 'minimo', child: Text('Cambiar el aviso')),
                            PopupMenuItem(value: 'borrar', child: Text('Quitar')),
                          ],
                        ),
                      ]),
                    ),
                  ),
                if (d.suggested.isNotEmpty) ...[
                  const SizedBox(height: 12),
                  Text('De tu catálogo', style: muted),
                  const SizedBox(height: 4),
                  Wrap(spacing: 6, runSpacing: 6, children: [
                    for (final s in d.suggested)
                      ActionChip(avatar: const Icon(Icons.add, size: 16), label: Text(s), onPressed: () => _newProduct(s)),
                  ]),
                ],
              ]),
            ),
    );
  }
}

class LowStockCard extends StatelessWidget {
  const LowStockCard({super.key, required this.api, required this.items, required this.onChanged});

  final SheetsApi api;
  final List<StockItem> items;
  final VoidCallback onChanged;

  @override
  Widget build(BuildContext context) {
    if (items.isEmpty) return const SizedBox.shrink();
    return Card(
      child: ListTile(
        leading: const Icon(Icons.inventory_2_outlined, color: _orange),
        title: Text(items.length == 1 ? 'Se está acabando ${items.first.product}' : 'Se están acabando ${items.length} productos'),
        subtitle: Text(items.take(4).map((i) => '${i.product}: ${_qty(i.quantity)}').join(' · ')),
        trailing: const Icon(Icons.chevron_right),
        onTap: () async {
          await Navigator.of(context).push(MaterialPageRoute(builder: (_) => InventoryScreen(api: api)));
          onChanged();
        },
      ),
    );
  }
}

// ---------------------------------------------------------------------------
// Modo viaje
// ---------------------------------------------------------------------------

const travelTemplate = 'Hola {nombre} 😊 Voy a estar en {ciudad} {fecha}. ¿Te queda bien que nos tomemos un '
    'cafecito y te cuento algo que te va a gustar?';

/// Mensaje de la visita para un contacto.
String travelMessage(String template, SheetContact c, String city, DateTime? date, DateTime today) {
  String when;
  if (date == null) {
    when = 'en estos días';
  } else {
    final d = DateTime(date.year, date.month, date.day);
    final diff = d.difference(DateTime(today.year, today.month, today.day)).inDays;
    when = diff == 0
        ? 'hoy'
        : diff == 1
            ? 'mañana'
            : 'el ${DateFormat("EEEE d 'de' MMMM", 'es').format(d)}';
  }
  return template
      .replaceAll('{nombre}', c.firstName.isNotEmpty ? c.firstName : c.name)
      .replaceAll('{ciudad}', city)
      .replaceAll('{fecha}', when);
}

class TravelScreen extends StatefulWidget {
  const TravelScreen({super.key, required this.api, this.now});

  final SheetsApi api;
  final DateTime? now;

  @override
  State<TravelScreen> createState() => _TravelScreenState();
}

class _TravelScreenState extends State<TravelScreen> {
  List<({String city, int total})>? _cities;
  String? _city;
  DateTime? _date;
  ({int total, List<SheetContact> contacts})? _result;
  bool _loading = false;
  String? _error;
  final _template = TextEditingController(text: travelTemplate);
  final _search = TextEditingController();
  final Set<String> _sent = {};

  DateTime get _now => widget.now ?? DateTime.now();

  @override
  void initState() {
    super.initState();
    _loadCities();
  }

  @override
  void dispose() {
    _template.dispose();
    _search.dispose();
    super.dispose();
  }

  Future<void> _loadCities() async {
    try {
      final c = await widget.api.cities();
      if (mounted) setState(() => _cities = c);
    } catch (e) {
      if (mounted) setState(() => _error = '$e');
    }
  }

  Future<void> _pick(String city) async {
    setState(() {
      _city = city;
      _loading = true;
      _result = null;
      _sent.clear();
    });
    try {
      final r = await widget.api.travel(city);
      if (mounted) setState(() => _result = r);
    } catch (e) {
      if (mounted) showSnack(context, '$e');
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _pickDate() async {
    final d = await showDatePicker(
      context: context,
      initialDate: _date ?? _now,
      firstDate: DateTime(_now.year, _now.month, _now.day),
      lastDate: _now.add(const Duration(days: 365)),
    );
    if (d != null) setState(() => _date = d);
  }

  Widget _cityPicker() {
    final cities = _cities;
    if (cities == null) {
      return Center(child: _error == null ? const CircularProgressIndicator() : Text(_error!));
    }
    if (cities.isEmpty) {
      return const EmptyState(
        icon: Icons.location_city_outlined,
        message: 'Tus contactos aún no tienen ciudad. Llena la columna Ciudad de la hoja para usar el modo viaje.',
      );
    }
    final q = _search.text.trim().toLowerCase();
    final shown = cities.where((c) => q.isEmpty || c.city.toLowerCase().contains(q)).take(40).toList();
    return Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
      TextField(
        controller: _search,
        onChanged: (_) => setState(() {}),
        onSubmitted: (t) {
          if (t.trim().isNotEmpty) _pick(shown.isNotEmpty ? shown.first.city : t.trim());
        },
        decoration: const InputDecoration(prefixIcon: Icon(Icons.search), labelText: '¿A qué ciudad vas?'),
      ),
      const SizedBox(height: 8),
      Wrap(spacing: 6, runSpacing: 6, children: [
        for (final c in shown) ActionChip(label: Text('${c.city} (${c.total})'), onPressed: () => _pick(c.city)),
      ]),
    ]);
  }

  @override
  Widget build(BuildContext context) {
    final city = _city;
    final r = _result;
    return Scaffold(
      appBar: AppBar(
        title: Text(city == null ? 'Modo viaje' : 'Viaje a $city'),
        actions: [
          if (city != null)
            IconButton(
              tooltip: 'Cambiar de ciudad',
              icon: const Icon(Icons.location_city_outlined),
              onPressed: () => setState(() {
                _city = null;
                _result = null;
              }),
            ),
        ],
      ),
      body: ListView(padding: const EdgeInsets.all(16), children: [
        if (city == null)
          _cityPicker()
        else ...[
          Card(
            child: Padding(
              padding: const EdgeInsets.all(12),
              child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
                Row(children: [
                  const Icon(Icons.event_outlined),
                  const SizedBox(width: 8),
                  Expanded(child: Text(_date == null ? '¿Qué día vas?' : DateFormat("EEEE d 'de' MMMM", 'es').format(_date!))),
                  TextButton(onPressed: _pickDate, child: Text(_date == null ? 'Elegir' : 'Cambiar')),
                ]),
                TextField(
                  controller: _template,
                  minLines: 2,
                  maxLines: 5,
                  onChanged: (_) => setState(() {}),
                  decoration: const InputDecoration(
                    labelText: 'Mensaje de la visita',
                    helperText: '{nombre}, {ciudad} y {fecha} se llenan solos',
                  ),
                ),
              ]),
            ),
          ),
          const SizedBox(height: 8),
          if (_loading) const Center(child: Padding(padding: EdgeInsets.all(24), child: CircularProgressIndicator())),
          if (r != null && r.contacts.isEmpty)
            const EmptyState(icon: Icons.person_search_outlined, message: 'No hay contactos activos en esa ciudad.'),
          if (r != null && r.contacts.isNotEmpty)
            Padding(
              padding: const EdgeInsets.only(bottom: 4),
              child: Text(
                '${r.total} ${r.total == 1 ? 'contacto' : 'contactos'}, los más prometedores primero'
                '${_sent.isEmpty ? '' : ' · ${_sent.length} avisados'}',
                style: TextStyle(color: Theme.of(context).colorScheme.outline),
              ),
            ),
          if (r != null)
            for (final c in r.contacts)
              Card(
                child: ListTile(
                  title: Text(c.name),
                  subtitle: Text([
                    c.status,
                    if (c.segment.isNotEmpty) c.segment,
                    if (_sent.contains(c.sno)) 'avisado ✅',
                  ].join(' · ')),
                  onTap: () => _openContact(context, widget.api, c),
                  trailing: Wrap(children: [
                    if (c.phone.isNotEmpty)
                      IconButton(
                        tooltip: 'Llamar',
                        icon: const Icon(Icons.call_outlined),
                        onPressed: () => callPhone(context, c.phone),
                      ),
                    if (c.phone.isNotEmpty)
                      IconButton(
                        tooltip: 'Avisarle por WhatsApp',
                        icon: const Icon(Icons.chat_outlined, color: _green),
                        onPressed: () async {
                          await whatsappPhone(context, c.phone,
                              text: travelMessage(_template.text, c, city, _date, _now));
                          if (mounted) setState(() => _sent.add(c.sno));
                        },
                      ),
                  ]),
                ),
              ),
        ],
      ]),
    );
  }
}

// ---------------------------------------------------------------------------
// Qué tipo de contacto te funciona
// ---------------------------------------------------------------------------

class SegmentsScreen extends StatefulWidget {
  const SegmentsScreen({super.key, required this.api});

  final SheetsApi api;

  @override
  State<SegmentsScreen> createState() => _SegmentsScreenState();
}

class _SegmentsScreenState extends State<SegmentsScreen> {
  List<SegmentFunnel>? _data;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final d = await widget.api.segments();
      if (mounted) setState(() => _data = d);
    } catch (e) {
      if (mounted) setState(() => _error = '$e');
    }
  }

  Widget _bar(BuildContext context, String label, int value, int rate, Color color) => Padding(
        padding: const EdgeInsets.only(top: 6),
        child: Row(children: [
          SizedBox(width: 92, child: Text(label)),
          Expanded(
            child: ClipRRect(
              borderRadius: BorderRadius.circular(4),
              child: LinearProgressIndicator(value: rate / 100, minHeight: 10, color: color),
            ),
          ),
          SizedBox(width: 72, child: Text(' $value · $rate%', textAlign: TextAlign.end)),
        ]),
      );

  @override
  Widget build(BuildContext context) {
    final d = _data;
    final insight = d == null ? null : segmentInsight(d);
    return Scaffold(
      appBar: AppBar(title: const Text('Qué contacto te funciona')),
      body: d == null
          ? Center(child: _error == null ? const CircularProgressIndicator() : Text(_error!))
          : RefreshIndicator(
              onRefresh: _load,
              child: ListView(padding: const EdgeInsets.all(16), children: [
                if (insight?.best != null)
                  Card(
                    color: _green.withValues(alpha: 0.12),
                    child: Padding(
                      padding: const EdgeInsets.all(12),
                      child: Text(
                        [
                          '💡 Te funciona más "${insight!.best!.segment}": de cada 100 que contactas, '
                              '${insight.best!.interestRate} se interesan y ${insight.best!.signupRate} se inscriben.',
                          if (insight.worst != null && insight.worst!.segment != insight.best!.segment)
                            'El que menos: "${insight.worst!.segment}" (${insight.worst!.interestRate}% se interesan). '
                                'Dedícale más tiempo a los que te responden mejor.',
                        ].join('\n\n'),
                      ),
                    ),
                  )
                else
                  const Card(
                    child: Padding(
                      padding: EdgeInsets.all(12),
                      child: Text('Aún hay pocos datos. Cuando contactes al menos 10 personas de un segmento, '
                          'aquí te digo cuál te funciona mejor.'),
                    ),
                  ),
                for (final s in d)
                  Card(
                    child: Padding(
                      padding: const EdgeInsets.all(12),
                      child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
                        Row(children: [
                          Expanded(child: Text(s.segment, style: Theme.of(context).textTheme.titleMedium)),
                          if (s.fewData) const Pill(label: 'pocos datos', color: _orange),
                        ]),
                        Text('${s.total} en la lista · ${s.contacted} contactados',
                            style: TextStyle(color: Theme.of(context).colorScheme.outline)),
                        _bar(context, 'Contestan', s.answered, s.answerRate, Colors.blueGrey),
                        _bar(context, 'Interesados', s.interested, s.interestRate, _orange),
                        _bar(context, 'Inscritos', s.signedUp, s.signupRate, _green),
                      ]),
                    ),
                  ),
              ]),
            ),
    );
  }
}

// ---------------------------------------------------------------------------
// Socios quietos (panel de socios)
// ---------------------------------------------------------------------------

class QuietPartnersCard extends StatefulWidget {
  const QuietPartnersCard({super.key, required this.api, required this.onOpen});

  final SheetsApi api;
  final void Function(String id, String name) onOpen;

  @override
  State<QuietPartnersCard> createState() => _QuietPartnersCardState();
}

class _QuietPartnersCardState extends State<QuietPartnersCard> {
  QuietPartners? _data;
  String? _busy;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final d = await widget.api.quietPartners();
      if (mounted) setState(() => _data = d);
    } catch (_) {
      // Si falla, la tarjeta no se muestra; el resto del panel sigue.
    }
  }

  Future<void> _write(({String id, String name, String phone, int days, DateTime? lastActivity, DateTime? written}) q) async {
    setState(() => _busy = q.id);
    try {
      final m = await widget.api.reactivationMessage(q.id);
      if (!mounted) return;
      setState(() => _busy = null);
      final ctrl = TextEditingController(text: m.message);
      final send = await showDialog<bool>(
        context: context,
        builder: (context) => AlertDialog(
          title: Text('Mensaje para ${q.name}'),
          content: TextField(controller: ctrl, minLines: 3, maxLines: 8),
          actions: [
            TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Cancelar')),
            FilledButton.icon(
              onPressed: () => Navigator.pop(context, true),
              icon: Icon(q.phone.isNotEmpty ? Icons.chat_outlined : Icons.copy),
              label: Text(q.phone.isNotEmpty ? 'Enviar por WhatsApp' : 'Copiar'),
            ),
          ],
        ),
      );
      final text = ctrl.text;
      ctrl.dispose();
      if (send != true || !mounted) return;
      if (q.phone.isNotEmpty) {
        await whatsappPhone(context, q.phone, text: text);
      } else {
        await Clipboard.setData(ClipboardData(text: text));
        if (mounted) showSnack(context, 'Copiado. Pégalo en su chat.');
      }
      await widget.api.wroteToPartner(q.id);
      _load();
    } catch (e) {
      if (mounted) {
        setState(() => _busy = null);
        showSnack(context, '$e');
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final d = _data;
    if (d == null || (d.quiet.isEmpty && d.back.isEmpty)) return const SizedBox.shrink();
    return SectionCard(
      title: 'Socios quietos',
      icon: Icons.bedtime_outlined,
      subtitle: 'Sin producción ni seguimientos hace ${d.days} días o más. Un mensaje a tiempo los reactiva.',
      child: Column(children: [
        for (final b in d.back)
          ListTile(
            contentPadding: EdgeInsets.zero,
            leading: const Text('🎉', style: TextStyle(fontSize: 22)),
            title: Text(b.name),
            subtitle: const Text('¡Volvió a moverse después de tu mensaje!'),
            onTap: () => widget.onOpen(b.id, b.name),
          ),
        for (final q in d.quiet.take(10))
          ListTile(
            contentPadding: EdgeInsets.zero,
            title: Text(q.name),
            subtitle: Text(q.written != null
                ? 'Le escribiste el ${_day(q.written!)} · aún quieto (${q.days} días)'
                : q.lastActivity == null
                    ? '${q.days} días sin moverse'
                    : '${q.days} días sin moverse · último movimiento ${_day(q.lastActivity!)}'),
            onTap: () => widget.onOpen(q.id, q.name),
            trailing: _busy == q.id
                ? const SizedBox(width: 24, height: 24, child: CircularProgressIndicator(strokeWidth: 2))
                : TextButton.icon(
                    onPressed: _busy == null ? () => _write(q) : null,
                    icon: const Icon(Icons.auto_awesome, size: 18),
                    label: Text(q.written != null ? 'Otra vez' : 'Escribirle'),
                  ),
          ),
      ]),
    );
  }
}
