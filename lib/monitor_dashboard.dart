import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:permission_handler/permission_handler.dart';

class MonitorDashboard extends StatefulWidget {
  const MonitorDashboard({super.key});

  @override
  State<MonitorDashboard> createState() => _MonitorDashboardState();
}

class _MonitorDashboardState extends State<MonitorDashboard>
    with WidgetsBindingObserver {
  static const MethodChannel _channel = MethodChannel(
    'com.example.hour_alert/wolt_control',
  );

  bool isA11yEnabled = false;
  bool isServiceConnected = false;
  bool isMonitoring = false;
  String lastStatus = "Idle: Awaiting Start";

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    _checkAll();
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    super.dispose();
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    if (state == AppLifecycleState.resumed) {
      _checkAll();
    }
  }

  Future<void> _checkAll() async {
    await Future.delayed(const Duration(milliseconds: 500));

    // Check Accessibility permission (real check via your MethodChannel)
    final bool a11y = await _isAccessibilityEnabled();
    final bool connected = await _isServiceConnected();

    if (!mounted) return;

    setState(() {
      isA11yEnabled = a11y;
      isServiceConnected = connected;
    });
  }

  Future<bool> _isAccessibilityEnabled() async {
    try {
      final bool enabled = await _channel.invokeMethod(
        'isAccessibilityEnabled',
      );
      return enabled;
    } catch (_) {
      return false;
    }
  }

  Future<bool> _isServiceConnected() async {
    try {
      final bool connected = await _channel.invokeMethod('isServiceConnected');
      return connected;
    } catch (_) {
      return false;
    }
  }

  Future<void> _toggle(String action) async {
    try {
      await _channel.invokeMethod('toggleService', {'action': action});
      setState(() {
        isMonitoring = action == "START";
        lastStatus = action == "START"
            ? "Monitoring Salzburg shifts - Auto-claiming enabled"
            : "Idle - Awaiting activation";
      });
      _snack(
        action == "START" ? "Hunter Mode Activated" : "Hunter Mode Deactivated",
      );
    } catch (e) {
      _snack("Action failed: $e");
    }
  }

  Future<void> _testAlarm() async {
    try {
      await _channel.invokeMethod('toggleService', {'action': "TEST"});
      _snack("Simulating Success Alert: '11:00 booked'");
    } catch (e) {
      _snack("Test failed: $e");
    }
  }

  void _snack(String msg) {
    ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(msg)));
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: Colors.grey[100],
      appBar: AppBar(
        title: const Text("Hunter-Claimer Dashboard"),
        centerTitle: true,
        elevation: 0,
        backgroundColor: Colors.indigo[900],
        foregroundColor: Colors.white,
      ),
      body: SingleChildScrollView(
        padding: const EdgeInsets.all(20),
        child: Column(
          children: [
            _hunterHeader(),
            const SizedBox(height: 20),
            _statusCard(),
            const SizedBox(height: 20),
            _infoCard(),
            const SizedBox(height: 30),
            _actionButton(
              label: "ACTIVATE HUNTER MODE",
              icon: Icons.radar,
              color: Colors.indigo[700]!,
              enabled: isA11yEnabled && isServiceConnected && !isMonitoring,
              onTap: () => _toggle("START"),
            ),
            const SizedBox(height: 15),
            _actionButton(
              label: "STOP MONITORING",
              icon: Icons.stop_circle_outlined,
              color: Colors.red[700]!,
              enabled: isMonitoring,
              onTap: () => _toggle("STOP"),
            ),
            const Divider(height: 50),
            OutlinedButton.icon(
              icon: const Icon(Icons.record_voice_over),
              label: const Text("TEST BOOKING VOICE ALERT"),
              onPressed: isA11yEnabled ? _testAlarm : null,
              style: OutlinedButton.styleFrom(
                minimumSize: const Size(double.infinity, 50),
                side: BorderSide(color: Colors.indigo[900]!),
              ),
            ),
            const SizedBox(height: 12),
            const Text(
              "Tests successful 'X hours booked' voice notification",
              style: TextStyle(fontSize: 12, color: Colors.blueGrey),
            ),
          ],
        ),
      ),
    );
  }

  Widget _hunterHeader() {
    return Container(
      padding: const EdgeInsets.all(20),
      decoration: BoxDecoration(
        gradient: isMonitoring
            ? LinearGradient(
                colors: [Colors.green[50]!, Colors.green[100]!],
                begin: Alignment.topLeft,
                end: Alignment.bottomRight,
              )
            : LinearGradient(
                colors: [Colors.white, Colors.grey[50]!],
                begin: Alignment.topLeft,
                end: Alignment.bottomRight,
              ),
        borderRadius: BorderRadius.circular(16),
        border: Border.all(
          color: isMonitoring ? Colors.green : Colors.grey[300]!,
          width: 2,
        ),
        boxShadow: isMonitoring
            ? [
                BoxShadow(
                  color: Colors.green.withOpacity(0.3),
                  blurRadius: 12,
                  offset: const Offset(0, 4),
                ),
              ]
            : [],
      ),
      child: Row(
        children: [
          Stack(
            alignment: Alignment.center,
            children: [
              if (isMonitoring)
                Container(
                  width: 60,
                  height: 60,
                  decoration: BoxDecoration(
                    shape: BoxShape.circle,
                    color: Colors.green.withOpacity(0.2),
                  ),
                ),
              Icon(
                isMonitoring ? Icons.radar : Icons.radar_outlined,
                size: 40,
                color: isMonitoring ? Colors.green[700] : Colors.indigo,
              ),
              if (isMonitoring)
                Positioned(
                  right: 0,
                  top: 0,
                  child: Container(
                    width: 12,
                    height: 12,
                    decoration: BoxDecoration(
                      shape: BoxShape.circle,
                      color: Colors.red,
                      boxShadow: [
                        BoxShadow(
                          color: Colors.red.withOpacity(0.5),
                          blurRadius: 4,
                          spreadRadius: 2,
                        ),
                      ],
                    ),
                  ),
                ),
            ],
          ),
          const SizedBox(width: 20),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  children: [
                    Text(
                      isMonitoring ? "HUNTER ACTIVE" : "HUNTER STANDBY",
                      style: TextStyle(
                        fontWeight: FontWeight.bold,
                        fontSize: 18,
                        color: isMonitoring
                            ? Colors.green[800]
                            : Colors.indigo[900],
                      ),
                    ),
                    if (isMonitoring) ...[
                      const SizedBox(width: 8),
                      Container(
                        padding: const EdgeInsets.symmetric(
                          horizontal: 8,
                          vertical: 2,
                        ),
                        decoration: BoxDecoration(
                          color: Colors.green,
                          borderRadius: BorderRadius.circular(8),
                        ),
                        child: const Text(
                          "LIVE",
                          style: TextStyle(
                            color: Colors.white,
                            fontSize: 10,
                            fontWeight: FontWeight.bold,
                          ),
                        ),
                      ),
                    ],
                  ],
                ),
                const SizedBox(height: 4),
                Text(
                  lastStatus,
                  style: TextStyle(fontSize: 13, color: Colors.grey[700]),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }

  Widget _statusCard() {
    return Card(
      elevation: 4,
      shadowColor: Colors.black26,
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
      child: Column(
        children: [
          _statusTile(
            "Accessibility (Permit)",
            isA11yEnabled,
            () => openAccessibilitySettings(),
          ),
          _statusTile(
            "Hunter Service (Bound)",
            isServiceConnected,
            () {},
            hideFix: true,
          ),
          _statusTile(
            "Screen Overlay",
            true, // We don't use it anymore
            () {},
            hideFix: true,
          ),
          _statusTile(
            "Battery Exemption",
            true, // Optional
            () => Permission.ignoreBatteryOptimizations.request(),
          ),
        ],
      ),
    );
  }

  Widget _infoCard() {
    return Card(
      elevation: 2,
      color: Colors.indigo[50],
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              children: [
                Icon(Icons.info_outline, color: Colors.indigo[700], size: 20),
                const SizedBox(width: 8),
                Text(
                  "How It Works",
                  style: TextStyle(
                    fontWeight: FontWeight.bold,
                    fontSize: 16,
                    color: Colors.indigo[900],
                  ),
                ),
              ],
            ),
            const SizedBox(height: 12),
            _infoItem("🔍", "Monitors Salzburg tab every 8 seconds"),
            _infoItem("⚡", "Instant detection with 1ms tap speed"),
            _infoItem("🎯", "Smart scan-first booking strategy"),
            _infoItem("🔧", "Auto-dismisses error popups"),
            _infoItem("🔊", "Voice alerts on successful booking"),
          ],
        ),
      ),
    );
  }

  Widget _infoItem(String emoji, String text) {
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 4),
      child: Row(
        children: [
          Text(emoji, style: const TextStyle(fontSize: 16)),
          const SizedBox(width: 12),
          Expanded(
            child: Text(
              text,
              style: TextStyle(fontSize: 13, color: Colors.grey[800]),
            ),
          ),
        ],
      ),
    );
  }

  Future<void> openAccessibilitySettings() async {
    try {
      await _channel.invokeMethod('openAccessibilitySettings');
    } catch (e) {
      // Fallback: open settings manually
      // permission_handler does not provide an 'accessibility' permission getter,
      // so open the app settings where the user can enable accessibility permissions.
      await openAppSettings();
    }
  }

  Widget _statusTile(
    String title,
    bool ok,
    VoidCallback onFix, {
    bool hideFix = false,
  }) {
    return ListTile(
      title: Text(title, style: const TextStyle(fontSize: 14)),
      leading: Icon(
        ok ? Icons.verified_user : Icons.error_outline,
        color: ok ? Colors.green : Colors.orange,
      ),
      trailing: ok
          ? const Icon(Icons.check, color: Colors.green)
          : hideFix
          ? const CircularProgressIndicator(strokeWidth: 2)
          : TextButton(onPressed: onFix, child: const Text("FIX")),
    );
  }

  Widget _actionButton({
    required String label,
    required IconData icon,
    required Color color,
    required bool enabled,
    required VoidCallback onTap,
  }) {
    return ElevatedButton.icon(
      icon: Icon(icon, size: 24),
      label: Text(
        label,
        style: const TextStyle(fontSize: 16, fontWeight: FontWeight.bold),
      ),
      onPressed: enabled ? onTap : null,
      style: ElevatedButton.styleFrom(
        minimumSize: const Size(double.infinity, 60),
        backgroundColor: color,
        disabledBackgroundColor: Colors.grey[300],
        foregroundColor: Colors.white,
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
      ),
    );
  }
}
