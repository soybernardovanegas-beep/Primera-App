import 'package:flutter/material.dart';
import 'package:intl/date_symbol_data_local.dart';

import 'services/notification_service.dart';
import 'sheets/sheets_app.dart';

/// Punto de entrada de Mi Red Sheets (versión conectada a Google Sheets).
/// Se compila con: flutter build apk --flavor sheets -t lib/main_sheets.dart
Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  await initializeDateFormatting('es');
  await NotificationService.instance.init(askPermission: false);
  runApp(const MiRedSheetsApp());
}
