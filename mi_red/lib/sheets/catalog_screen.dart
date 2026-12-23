import 'package:flutter/material.dart';

import '../widgets/common.dart';
import 'sheets_api.dart';
import 'sheets_extras.dart';
import 'sheets_models.dart';

/// Catálogo de productos (pestaña Catálogo de la hoja) para mandar por WhatsApp.
class CatalogScreen extends StatefulWidget {
  const CatalogScreen({super.key, required this.api});

  final SheetsApi api;

  @override
  State<CatalogScreen> createState() => _CatalogScreenState();
}

class _CatalogScreenState extends State<CatalogScreen> {
  List<Product>? _products;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final p = await widget.api.catalog();
      if (mounted) {
        setState(() {
          _products = p;
          _error = null;
        });
      }
    } catch (e) {
      if (mounted) setState(() => _error = '$e');
    }
  }

  Future<void> _edit([Product? p]) async {
    final saved = await showModalBottomSheet<List<Product>>(
      context: context,
      isScrollControlled: true,
      builder: (_) => _ProductForm(api: widget.api, product: p),
    );
    if (saved != null && mounted) setState(() => _products = saved);
  }

  @override
  Widget build(BuildContext context) {
    final products = _products;
    return Scaffold(
      appBar: AppBar(title: const Text('Catálogo')),
      floatingActionButton: FloatingActionButton.extended(
        onPressed: () => _edit(),
        backgroundColor: gold,
        foregroundColor: Colors.black87,
        icon: const Icon(Icons.add),
        label: const Text('Producto'),
      ),
      body: products == null
          ? Center(
              child: _error == null
                  ? const CircularProgressIndicator()
                  : Padding(padding: const EdgeInsets.all(24), child: Text(_error!)))
          : RefreshIndicator(
              onRefresh: _load,
              child: ListView(
                padding: const EdgeInsets.fromLTRB(16, 8, 16, 96),
                children: [
                  const Text('Agrega tus productos con precio, beneficios y el enlace de una foto. '
                      'Desde la ficha de cada contacto tocas "Enviar producto" y le llega por WhatsApp. '
                      'También puedes llenarlos en la pestaña Catálogo de la hoja.'),
                  const SizedBox(height: 12),
                  if (products.isEmpty)
                    const Padding(
                      padding: EdgeInsets.all(24),
                      child: Text('Todavía no hay productos.', textAlign: TextAlign.center),
                    ),
                  for (final p in products)
                    Card(
                      child: ListTile(
                        enabled: p.active,
                        leading: p.photo.isEmpty
                            ? const Icon(Icons.local_cafe_outlined, color: gold)
                            : ClipRRect(
                                borderRadius: BorderRadius.circular(6),
                                child: Image.network(
                                  p.photo,
                                  width: 48,
                                  height: 48,
                                  fit: BoxFit.cover,
                                  errorBuilder: (_, _, _) => const Icon(Icons.image_not_supported_outlined),
                                ),
                              ),
                        title: Text(p.name),
                        subtitle: Text([
                          if (p.price > 0) formatCop(p.price),
                          if (!p.active) 'oculto',
                          if (p.benefits.isNotEmpty) p.benefits,
                        ].join(' · '), maxLines: 2, overflow: TextOverflow.ellipsis),
                        trailing: const Icon(Icons.edit_outlined),
                        onTap: () => _edit(p),
                      ),
                    ),
                ],
              ),
            ),
    );
  }
}

class _ProductForm extends StatefulWidget {
  const _ProductForm({required this.api, this.product});

  final SheetsApi api;
  final Product? product;

  @override
  State<_ProductForm> createState() => _ProductFormState();
}

class _ProductFormState extends State<_ProductForm> {
  late final _name = TextEditingController(text: widget.product?.name ?? '');
  late final _price = TextEditingController(
      text: (widget.product?.price ?? 0) > 0 ? widget.product!.price.round().toString() : '');
  late final _benefits = TextEditingController(text: widget.product?.benefits ?? '');
  late final _photo = TextEditingController(text: widget.product?.photo ?? '');
  late bool _active = widget.product?.active ?? true;
  bool _saving = false;

  @override
  void dispose() {
    for (final c in [_name, _price, _benefits, _photo]) {
      c.dispose();
    }
    super.dispose();
  }

  Future<void> _save() async {
    if (_name.text.trim().isEmpty) {
      showSnack(context, 'Escribe el nombre del producto');
      return;
    }
    setState(() => _saving = true);
    try {
      final list = await widget.api.saveProduct(
        row: widget.product?.row,
        name: _name.text.trim(),
        price: double.tryParse(_price.text.replaceAll(RegExp(r'[^\d]'), '')) ?? 0,
        benefits: _benefits.text.trim(),
        photo: _photo.text.trim(),
        active: _active,
      );
      if (mounted) Navigator.pop(context, list);
    } catch (e) {
      if (!mounted) return;
      setState(() => _saving = false);
      showSnack(context, '$e');
    }
  }

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: EdgeInsets.fromLTRB(16, 16, 16, 16 + MediaQuery.of(context).viewInsets.bottom),
      child: SingleChildScrollView(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Text(widget.product == null ? 'Nuevo producto' : 'Editar producto',
                style: Theme.of(context).textTheme.titleLarge),
            const SizedBox(height: 12),
            TextField(
              controller: _name,
              textCapitalization: TextCapitalization.sentences,
              decoration: const InputDecoration(labelText: 'Nombre *'),
            ),
            const SizedBox(height: 12),
            TextField(
              controller: _price,
              keyboardType: TextInputType.number,
              decoration: const InputDecoration(labelText: 'Precio', prefixText: '\$ '),
            ),
            const SizedBox(height: 12),
            TextField(
              controller: _benefits,
              minLines: 2,
              maxLines: 5,
              textCapitalization: TextCapitalization.sentences,
              decoration: const InputDecoration(labelText: 'Beneficios (lo que dirá el mensaje)'),
            ),
            const SizedBox(height: 12),
            TextField(
              controller: _photo,
              keyboardType: TextInputType.url,
              decoration: const InputDecoration(
                labelText: 'Enlace de la foto (opcional)',
                hintText: 'https://…',
              ),
            ),
            SwitchListTile(
              contentPadding: EdgeInsets.zero,
              title: const Text('Mostrar al enviar productos'),
              value: _active,
              onChanged: (v) => setState(() => _active = v),
            ),
            const SizedBox(height: 8),
            FilledButton(onPressed: _saving ? null : _save, child: const Text('Guardar en la hoja')),
          ],
        ),
      ),
    );
  }
}
