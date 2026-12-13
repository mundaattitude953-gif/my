package com.myutility.nativeapp

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.SmsManager
import org.json.JSONObject

class SmsStatusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = when (resultCode) {
            Activity.RESULT_OK -> if (intent.action == MainActivity.ACTION_DELIVERED) "delivered" else "sent"
            SmsManager.RESULT_ERROR_GENERIC_FAILURE -> "failed: generic failure"
            SmsManager.RESULT_ERROR_NO_SERVICE -> "failed: no service"
            SmsManager.RESULT_ERROR_NULL_PDU -> "failed: null PDU"
            SmsManager.RESULT_ERROR_RADIO_OFF -> "failed: radio off"
            else -> "failed: code $resultCode"
        }
        val arr = SecureStore.loadMessages(context)
        // Update the most recent outgoing message; multipart messages may produce multiple callbacks.
        for (i in arr.length() - 1 downTo 0) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optString("direction") == "out" && o.optString("status") == "sending") {
                o.put("status", status)
                break
            }
        }
        SecureStore.saveMessages(context, arr)
        context.sendBroadcast(Intent(MainActivity.ACTION_REFRESH).setPackage(context.packageName))
    }
}
