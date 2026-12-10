package com.pacjonek.btbridge

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlin.concurrent.thread

class SendCommandReceiver : BroadcastReceiver() {

    @SuppressLint("MissingPermission")
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != null && (intent.action != BtConfig.ACTION_SEND_CMD)) return
        val receiverMac = intent.getStringExtra(BtConfig.EXTRA_RECEIVER_MAC) ?: return
        val message = intent.getStringExtra(BtConfig.EXTRA_MESSAGE) ?: return

        val pendingResult = goAsync()
        thread(name = "BtBridgeSender") {
            try {
                val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
                val device = adapter?.getRemoteDevice(receiverMac.uppercase())

                device?.createRfcommSocketToServiceRecord(BtConfig.APP_UUID)?.use { socket ->
                    socket.connect()
                    socket.outputStream.write("$message\n".toByteArray(Charsets.UTF_8))
                    socket.outputStream.flush()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                pendingResult.finish()
            }
        }
    }
}
