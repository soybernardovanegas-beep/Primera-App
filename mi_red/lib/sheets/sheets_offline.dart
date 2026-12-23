import 'dart:convert';
import 'dart:math';

import 'package:shared_preferences/shared_preferences.dart';

/// Algo que se hizo sin internet y falta enviar a la hoja.
class PendingAction {
  const PendingAction({
    required this.id,
    required this.action,
    required this.data,
    required this.label,
    required this.createdAt,
    this.error = '',
  });

  factory PendingAction.fromJson(Map<String, dynamic> j) => PendingAction(
        id: '${j['id']}',
        action: '${j['accion']}',
        data: Map<String, dynamic>.from(j['datos'] as Map),
        label: '${j['etiqueta'] ?? ''}',
        createdAt: DateTime.tryParse('${j['creado']}') ?? DateTime.now(),
        error: '${j['error'] ?? ''}',
      );

  final String id;
  final String action;
  final Map<String, dynamic> data;
  final String label;
  final DateTime createdAt;

  /// Si la hoja lo rechazó, por qué (ya no se reintenta solo).
  final String error;

  bool get failed => error.isNotEmpty;

  Map<String, dynamic> toJson() => {
        'id': id,
        'accion': action,
        'datos': data,
        'etiqueta': label,
        'creado': createdAt.toIso8601String(),
        if (error.isNotEmpty) 'error': error,
      };

  PendingAction withError(String e) => PendingAction(
      id: id, action: action, data: data, label: label, createdAt: createdAt, error: e);
}

/// Cola de acciones guardadas en el celular mientras no hay internet. Cada
/// una lleva un idUnico: si se reenvía, la hoja no la repite.
class OfflineQueue {
  OfflineQueue._();

  static const _key = 'sheets_pendientes';

  static String newId() {
    final r = Random();
    final rand = List.generate(8, (_) => r.nextInt(36).toRadixString(36)).join();
    return '${DateTime.now().millisecondsSinceEpoch.toRadixString(36)}-$rand';
  }

  static Future<List<PendingAction>> load() async {
    final prefs = await SharedPreferences.getInstance();
    final raw = prefs.getString(_key);
    if (raw == null) return [];
    try {
      return [
        for (final e in jsonDecode(raw) as List)
          PendingAction.fromJson(Map<String, dynamic>.from(e as Map)),
      ];
    } catch (_) {
      return [];
    }
  }

  static Future<void> _save(List<PendingAction> list) async {
    final prefs = await SharedPreferences.getInstance();
    await prefs.setString(_key, jsonEncode([for (final a in list) a.toJson()]));
  }

  static Future<void> add(PendingAction a) async => _save([...await load(), a]);

  static Future<void> remove(String id) async =>
      _save([for (final a in await load()) if (a.id != id) a]);

  static Future<void> markFailed(String id, String error) async => _save([
        for (final a in await load()) a.id == id ? a.withError(error) : a,
      ]);

  /// Vuelve a intentar uno que la hoja rechazó.
  static Future<void> retry(String id) async => _save([
        for (final a in await load()) a.id == id ? a.withError('') : a,
      ]);
}
