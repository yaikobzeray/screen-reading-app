package com.example.hour_alert

import android.content.Intent
import android.os.Bundle
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

class MainActivity : FlutterActivity() {

    private val CHANNEL = "com.example.hour_alert/wolt_control"

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)

        MethodChannel(
            flutterEngine.dartExecutor.binaryMessenger,
            CHANNEL
        ).setMethodCallHandler { call, result ->
            when (call.method) {

                "isAccessibilityEnabled" -> {
                    result.success(
                        WoltAccessibilityService.isAccessibilityEnabled(this)
                    )
                }

                "isServiceConnected" -> {
                    result.success(
                        WoltAccessibilityService.isServiceConnected
                    )
                }

                "toggleService" -> {
                    val action = call.argument<String>("action")
                    val intent = Intent(this, WoltAccessibilityService::class.java)
                    intent.putExtra("COMMAND", action)
                    startService(intent)
                    result.success(true)
                }

                "openAccessibilitySettings" -> {
                    startActivity(
                        Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                    result.success(true)
                }

                else -> result.notImplemented()
            }
        }
    }
}
