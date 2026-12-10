package com.pacjonek.btbridge

import android.Manifest
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.AppCompatButton
import androidx.appcompat.widget.AppCompatTextView
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.edit
import androidx.core.graphics.toColorInt
import androidx.core.net.toUri

object Prefs {
    const val NAME = "bt_bridge_prefs"
    const val KEY_RECEIVER_MODE = "receiver_mode"
    const val KEY_AUTOSTART_BOOT = "autostart_boot"
}

class MainActivity : AppCompatActivity() {

    private lateinit var btnStart: AppCompatButton
    private lateinit var btnStop: AppCompatButton
    private lateinit var tvServiceStatus: AppCompatTextView
    private var shouldShowBatteryOptimizationPromptDialogIfApplicable: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences(Prefs.NAME, Context.MODE_PRIVATE)

        // Request runtime permissions
        val perms = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            perms.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (perms.isNotEmpty()) {
            requestPermissions(perms.toTypedArray(), 100)
        }


        // Auto-start service on app launch if it was previously running in receiver mode
        if (prefs.getBoolean(Prefs.KEY_RECEIVER_MODE, false) && hasBtPermission()) {
            startBridgeService()
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(64, 40, 64, 64)
        }

        // Broadcast intent (send device) section
        val tvSendHeader = AppCompatTextView(this).apply {
            text = "Send device (Intent broadcast):"
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, 0, 8)
        }

        val tvSendInfo = AppCompatTextView(this).apply {
            text = "To send a message, broadcast Intent:\n" +
                    "Action: ${BtConfig.ACTION_SEND_CMD}\n" +
                    "Extra \"${BtConfig.EXTRA_MESSAGE}\": <message> (String)\n" +
                    "Extra \"${BtConfig.EXTRA_RECEIVER_MAC}\": <target BT MAC address of paired device with this app installed> (String)"
            textSize = 14f
            setPadding(0, 0, 0, 32)
            setTextIsSelectable(true)
        }

        // Receiver mode section
        val tvReceiverModeHeader = AppCompatTextView(this).apply {
            text = "Receiver device:"
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, 0, 16)
        }

        btnStart = AppCompatButton(this).apply {
            text = "Start Listening"
            setOnClickListener {
                if (!hasBtPermission()) {
                    Toast.makeText(this@MainActivity, "Error: BLUETOOTH_CONNECT permission not granted", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                prefs.edit { putBoolean(Prefs.KEY_RECEIVER_MODE, true) }
                startBridgeService()
                Toast.makeText(this@MainActivity, "BtBridge receiver service has been started", Toast.LENGTH_SHORT).show()
                updateUiState()
            }
        }

        btnStop = AppCompatButton(this).apply {
            text = "Stop Listening"
            setOnClickListener {
                prefs.edit { putBoolean(Prefs.KEY_RECEIVER_MODE, false) }
                stopService(Intent(this@MainActivity, BtBridgeService::class.java))
                Toast.makeText(this@MainActivity, "BtBridge receiver service has been stopped", Toast.LENGTH_SHORT).show()
                updateUiState()
            }
        }

        val btnShowMac = AppCompatButton(this).apply {
            text = "Show screen with BT MAC address of this device"
            setOnClickListener {
                val intent = Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)
                try {
                    startActivity(intent)
                } catch (_: Exception) {
                    try {
                        startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                    } catch (_: Exception) {
                        startActivity(Intent(Settings.ACTION_SETTINGS))
                    }
                }
            }
        }

        tvServiceStatus = AppCompatTextView(this).apply {
            textSize = 14f
            setPadding(15, 16, 0, 4)
        }

        val switchAutostart = SwitchCompat(this).apply {
            text = "Autostart during system boot"
            isChecked = prefs.getBoolean(Prefs.KEY_AUTOSTART_BOOT, false)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(15, 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 32
            }
            setOnCheckedChangeListener { _, isChecked ->
                prefs.edit { putBoolean(Prefs.KEY_AUTOSTART_BOOT, isChecked) }
            }
        }

        val tvReceiveInfo = AppCompatTextView(this).apply {
            text = "Received commands are broadcasted via Intent:\n" +
                    "Action: ${BtConfig.ACTION_CMD_RECEIVED}\n" +
                    "Extra \"${BtConfig.EXTRA_MESSAGE}\": <message> (String)\n" +
                    "Extra \"${BtConfig.EXTRA_SENDER_MAC}\": <sender BT MAC address> (String)"
            textSize = 14f
            setPadding(0, 24, 0, 0)
            setTextIsSelectable(true)
        }

        layout.addView(tvSendHeader)
        layout.addView(tvSendInfo)
        layout.addView(tvReceiverModeHeader)
        layout.addView(btnStart)
        layout.addView(btnStop)
        layout.addView(btnShowMac)
        layout.addView(tvServiceStatus)
        layout.addView(switchAutostart)
        layout.addView(tvReceiveInfo)
        setContentView(layout)

        updateUiState()
    }

    override fun onResume() {
        super.onResume()
        shouldShowBatteryOptimizationPromptDialogIfApplicable = true
        updateUiState()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        updateUiState()
    }

    private fun updateUiState() {
        if (!isIgnoringBatteryOptimizations()) {
            promptBatteryOptimizationDialog()
        }
        val running = isServiceRunning()
        btnStart.isEnabled = !running
        btnStop.isEnabled = running
        if (running) {
            tvServiceStatus.text = "Status: Running"
            tvServiceStatus.setTextColor("#4CAF50".toColorInt())
        } else {
            tvServiceStatus.text = "Status: Stopped"
            tvServiceStatus.setTextColor(Color.GRAY)
        }

    }

    private fun isIgnoringBatteryOptimizations(): Boolean {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(packageName)
    }

    private fun promptBatteryOptimizationDialog() {
        if (!shouldShowBatteryOptimizationPromptDialogIfApplicable && isIgnoringBatteryOptimizations()) return

        AlertDialog.Builder(this)
            .setTitle("Battery Optimization")
            .setMessage("BTBridge runs in the background as a Bluetooth receiver. Android's battery optimization feature may put the service to sleep or prevent it from starting automatically after the phone restarts.\n" +
                    "\n" +
                    "Would you like to disable battery optimization for this app?")
            .setPositiveButton("Turn off battery optimization") { _, _ ->
                requestIgnoreBatteryOptimizations()
            }
            .setNegativeButton("Ask again later", null)
            .show()
    }

    @SuppressLint("BatteryLife")
    private fun requestIgnoreBatteryOptimizations() {
        try {
            val intent = Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                "package:$packageName".toUri()
            )
            startActivity(intent)
        } catch (_: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (_: Exception) {
                Toast.makeText(this, "Error: Cannot open battery optimization settings", Toast.LENGTH_SHORT).show()
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun isServiceRunning(): Boolean {
        val manager = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        for (service in manager.getRunningServices(Int.MAX_VALUE)) {
            if (BtBridgeService::class.java.name == service.service.className) {
                return true
            }
        }
        return false
    }

    private fun hasBtPermission(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S || checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
    }

    private fun startBridgeService() {
        startForegroundService(Intent(this, BtBridgeService::class.java))
    }
}
