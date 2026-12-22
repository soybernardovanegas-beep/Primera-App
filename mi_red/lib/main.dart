import 'package:flutter/material.dart';
import 'package:flutter_dotenv/flutter_dotenv.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:supabase_flutter/supabase_flutter.dart';

import 'screens/auth_screen.dart';
import 'screens/home_shell.dart';
import 'screens/new_password_screen.dart';
import 'services/crm_service.dart';
import 'services/notification_service.dart';
import 'theme.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  await dotenv.load(fileName: '.env');
  await initializeDateFormatting('es');

  await Supabase.initialize(
    url: dotenv.env['SUPABASE_URL']!,
    publishableKey: dotenv.env['SUPABASE_ANON_KEY']!,
  );
  await NotificationService.instance.init();

  runApp(const MiRedApp());
}

class MiRedApp extends StatelessWidget {
  const MiRedApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'Mi Red',
      debugShowCheckedModeBanner: false,
      theme: buildMiRedTheme(),
      home: const AuthGate(),
    );
  }
}

class AuthGate extends StatefulWidget {
  const AuthGate({super.key});

  @override
  State<AuthGate> createState() => _AuthGateState();
}

class _AuthGateState extends State<AuthGate> {
  String? _syncedUser;

  /// true tras abrir el enlace de "recuperar contraseña" del correo: se pide
  /// la contraseña nueva antes de entrar a la app.
  bool _recovering = false;
  AuthState? _lastAuthState;

  /// Reprograma los avisos una vez por sesión iniciada.
  void _resyncNotifications(String userId) {
    if (_syncedUser == userId) return;
    _syncedUser = userId;
    CrmService(Supabase.instance.client)
        .fetchPendingReminders()
        .then(NotificationService.instance.resync)
        .catchError((_) {});
  }

  @override
  Widget build(BuildContext context) {
    return StreamBuilder<AuthState>(
      stream: Supabase.instance.client.auth.onAuthStateChange,
      builder: (context, snapshot) {
        // Cada evento se procesa una sola vez: al reconstruir con el mismo
        // evento no se vuelve a pedir la contraseña.
        final state = snapshot.data;
        if (state != null && !identical(state, _lastAuthState)) {
          _lastAuthState = state;
          if (state.event == AuthChangeEvent.passwordRecovery) {
            _recovering = true;
          } else if (state.event == AuthChangeEvent.signedOut) {
            _recovering = false;
          }
        }
        final session = snapshot.data?.session ??
            Supabase.instance.client.auth.currentSession;
        if (session != null && _recovering) {
          return NewPasswordScreen(
            fromRecovery: true,
            onDone: () => setState(() => _recovering = false),
          );
        }
        if (session != null) {
          _resyncNotifications(session.user.id);
          return const HomeShell();
        }
        _syncedUser = null;
        return const AuthScreen();
      },
    );
  }
}
