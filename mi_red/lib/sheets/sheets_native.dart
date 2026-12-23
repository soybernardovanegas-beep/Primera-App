import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';

/// Funciones del teléfono (Android): dictar, el widget de inicio y la acción
/// con la que se abrió la app (por ejemplo, "Empezar sesión" desde el widget).
class SheetsNative {
  SheetsNative._();

  static const _channel = MethodChannel('mi_red/apps');

  /// Acción pendiente: 'sesion' cuando se tocó "Empezar sesión" en el widget.
  static final launchAction = ValueNotifier<String?>(null);

  static bool _ready = false;

  /// Escucha las acciones que llegan con la app ya abierta y lee la inicial.
  static Future<void> init() async {
    if (_ready || kIsWeb) return;
    _ready = true;
    _channel.setMethodCallHandler((call) async {
      if (call.method == 'launchAction') launchAction.value = '${call.arguments}';
      return null;
    });
    try {
      final a = await _channel.invokeMethod<String>('takeLaunchAction');
      if (a != null && a.isNotEmpty) launchAction.value = a;
    } catch (_) {
      // Versión sin canal (pruebas): nada que hacer.
    }
  }

  /// Abre el dictado de Google y devuelve el texto, o null si se canceló.
  static Future<String?> dictate({String prompt = 'Cuenta cómo te fue'}) async {
    if (kIsWeb) return null;
    final text = await _channel.invokeMethod<String>('dictate', {'prompt': prompt});
    return text == null || text.trim().isEmpty ? null : text.trim();
  }

  /// Actualiza el widget de la pantalla de inicio.
  static Future<void> updateWidget({
    required String date,
    required int pending,
    required int followUps,
    required int appointments,
  }) async {
    if (kIsWeb) return;
    try {
      await _channel.invokeMethod('updateWidget', {
        'fecha': date,
        'faltan': pending,
        'seguimientos': followUps,
        'citas': appointments,
      });
    } catch (_) {
      // El widget es opcional.
    }
  }
}
