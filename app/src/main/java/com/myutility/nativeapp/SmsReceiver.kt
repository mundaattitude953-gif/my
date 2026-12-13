package com.myutility.nativeapp

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import org.json.JSONObject

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val arr = SecureStore.loadMessages(context)
        for (sms in Telephony.Sms.Intents.getMessagesFromIntent(intent)) {
            val body = sms.messageBody ?: ""
            val address = sms.originatingAddress ?: "Unknown"
            arr.put(JSONObject()
                .put("address", address)
                .put("body", body)
                .put("time", System.currentTimeMillis())
                .put("direction", "in")
                .put("status", "received"))
        }
        SecureStore.saveMessages(context, arr)
        context.sendBroadcast(Intent(MainActivity.ACTION_REFRESH).setPackage(context.packageName))
    }
}
