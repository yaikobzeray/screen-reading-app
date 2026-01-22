// import 'package:flutter/material.dart';
// import 'package:flutter_accessibility_service/flutter_accessibility_service.dart';

// class PermissionScreen extends StatefulWidget {
//   const PermissionScreen({super.key});

//   @override
//   // ignore: library_private_types_in_public_api
//   _PermissionScreenState createState() => _PermissionScreenState();
// }

// class _PermissionScreenState extends State<PermissionScreen> {
//   bool _isServiceEnabled = false;

//   @override
//   void initState() {
//     super.initState();
//     _checkStatus();
//   }

//   // Check if the user has already turned it on
//   void _checkStatus() async {
//     bool status =
//         await FlutterAccessibilityService.isAccessibilityPermissionEnabled();
//     setState(() => _isServiceEnabled = status);
//   }

//   void _handleActivation() async {
//     if (!_isServiceEnabled) {
//       // 1. Open the system settings page
//       await FlutterAccessibilityService.requestAccessibilityPermission();

//       // 2. Reminder: Android 14 side-loading restriction
//       // ignore: use_build_context_synchronously
//       ScaffoldMessenger.of(context).showSnackBar(
//         SnackBar(
//           content: Text(
//             "Note: If 'Off', tap 3-dots in App Info -> Allow Restricted Settings",
//           ),
//           duration: Duration(seconds: 8),
//         ),
//       );
//     }
//   }

//   @override
//   Widget build(BuildContext context) {
//     return Column(
//       mainAxisAlignment: MainAxisAlignment.center,
//       children: [
//         Icon(
//           _isServiceEnabled ? Icons.check_circle : Icons.warning_amber_rounded,
//           size: 80,
//           color: _isServiceEnabled ? Colors.green : Colors.orange,
//         ),
//         SizedBox(height: 20),
//         Text(
//           "Accessibility Service: ${_isServiceEnabled ? 'ACTIVE' : 'INACTIVE'}",
//           style: TextStyle(fontSize: 18, fontWeight: FontWeight.bold),
//         ),
//         SizedBox(height: 10),
//         Text(
//           "This is required to read shift data from the Wolt app automatically.",
//           textAlign: TextAlign.center,
//         ),
//         SizedBox(height: 30),
//         ElevatedButton(
//           onPressed: _handleActivation,
//           style: ElevatedButton.styleFrom(
//             minimumSize: Size(double.infinity, 50),
//           ),
//           child: Text(
//             _isServiceEnabled ? "Already Active" : "Grant Permission",
//           ),
//         ),
//       ],
//     );
//   }
// }
