import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:hour_alert/monitor_dashboard.dart';

void main() {
  runApp(const MyApp());
}

class MyApp extends StatelessWidget {
  const MyApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'Wolt Shift Hunter',
      debugShowCheckedModeBanner: false,
      theme: ThemeData(
        colorScheme: ColorScheme.fromSeed(seedColor: Colors.indigo),
        useMaterial3: true,
      ),
      home: const MonitorDashboard(),
    );
  }
}

class WoltController {
  static const platform = MethodChannel('com.example.wolt/automation');

  // Request the user to turn on the service in Settings
  Future<void> requestPermission() async {
    await platform.invokeMethod('openAccessibilitySettings');
  }
}
