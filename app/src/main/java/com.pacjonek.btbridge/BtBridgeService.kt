package com.pacjonek.btbridge

import android.annotation.SuppressLint
import android.app.*
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.UUID
import kotlin.concurrent.thread

object BtConfig {
    val APP_UUID: UUID = UUID.fromString("e3a5b1c0-8f4d-4c2e-9a1b-7d6e5f4c3b2a")
    const val SERVICE_NAME = "BtBridge"
    const val ACTION_SEND_CMD = BuildConfig.ACTION_SEND_CMD
    const val ACTION_CMD_RECEIVED = BuildConfig.ACTION_CMD_RECEIVED
    const val EXTRA_MESSAGE = "message"
    const val EXTRA_SENDER_MAC = "sender_mac"
    const val EXTRA_RECEIVER_MAC = "receiver_mac"
}

class BtBridgeService : Service() {

    private var serverSocket: BluetoothServerSocket? = null

    @Volatile
    private var isRunning = false

    @SuppressLint("MissingPermission")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startAsForeground()

        if (!isRunning) {
            isRunning = true
            thread(name = "BtBridgeListener") {
                val btManager = getSystemService(BluetoothManager::class.java)
                val adapter = btManager?.adapter ?: return@thread

                try {
                    serverSocket = adapter.listenUsingRfcommWithServiceRecord(
                        BtConfig.SERVICE_NAME,
                        BtConfig.APP_UUID
                    )

                    while (isRunning) {
                        val socket = serverSocket?.accept() ?: break
                        socket.use { s ->
                            val reader = BufferedReader(InputStreamReader(s.inputStream))
                            val message = reader.readLine()
                            val senderMac = s.remoteDevice.address
                            if (!message.isNullOrBlank()) {
                                Log.i("BtBridgeService", "Received message: \"$message\" from $senderMac")
                                sendBroadcast(Intent(BtConfig.ACTION_CMD_RECEIVED).apply {
                                    putExtra(BtConfig.EXTRA_MESSAGE, message)
                                    putExtra(BtConfig.EXTRA_SENDER_MAC, s.remoteDevice.address)
                                })
                            }
                        }
                    }
                } catch (e: Exception) {
                    // Normal when closing the socket in onDestroy() or disabling BT
                }
            }
        }
        return START_STICKY
    }

    private fun startAsForeground() {
        val channelId = "bt_bridge_channel"
        val channel = NotificationChannel(
            channelId, "BT Bridge", NotificationManager.IMPORTANCE_MIN
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)

        val notification = Notification.Builder(this, channelId)
            .setContentTitle("BTBridge receiver is running")
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        } else {
            startForeground(1, notification)
        }
    }

    override fun onDestroy() {
        isRunning = false
        try {
            serverSocket?.close()
        } catch (_: Exception) {
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
