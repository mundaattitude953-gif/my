package com.myutility.nativeapp

import android.Manifest
import android.app.Activity
import android.app.PendingIntent
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.*
import android.graphics.Color
import android.graphics.Typeface
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    companion object {
        const val ACTION_REFRESH = "com.myutility.nativeapp.REFRESH"
        const val ACTION_SENT = "com.myutility.nativeapp.SMS_SENT"
        const val ACTION_DELIVERED = "com.myutility.nativeapp.SMS_DELIVERED"
    }
    private val green = Color.rgb(0, 137, 108)
    private val pale = Color.rgb(245, 248, 246)
    private lateinit var root: LinearLayout
    private lateinit var messages: LinearLayout
    private lateinit var phone: EditText
    private lateinit var composer: EditText
    private lateinit var signature: EditText
    private lateinit var simSpinner: Spinner
    private var subscriptions: List<android.telephony.SubscriptionInfo> = emptyList()
    private val refreshReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) { if (::messages.isInitialized) renderMessages() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        registerReceiver(refreshReceiver, IntentFilter(ACTION_REFRESH))
        if (!hasCredentials()) showSetup() else showUnlock()
    }
    override fun onDestroy() {
        try { unregisterReceiver(refreshReceiver) } catch (_: Exception) {}
        super.onDestroy()
    }
    private fun hasCredentials() =
        SecureStore.getSetting(this, "password_hash").isNotEmpty() &&
        SecureStore.getSetting(this, "pin_hash").isNotEmpty()

    private fun base(title: String): LinearLayout {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 18, 18, 12)
            setBackgroundColor(pale)
        }
        val head = TextView(this).apply {
            text = title; textSize = 24f; setTextColor(Color.rgb(22, 52, 45))
            typeface = Typeface.DEFAULT_BOLD; setPadding(0, 8, 0, 18)
        }
        root.addView(head); setContentView(root); return root
    }
    private fun field(hint: String, inputType: Int = InputType.TYPE_CLASS_TEXT): EditText =
        EditText(this).apply { this.hint = hint; this.inputType = inputType; textSize = 16f; setPadding(12, 8, 12, 8) }
    private fun btn(text: String, action: () -> Unit) = Button(this).apply {
        this.text = text; isAllCaps = false; setTextColor(Color.WHITE); setBackgroundColor(green)
        setOnClickListener { action() }
    }
    private fun label(text: String) = TextView(this).apply {
        this.text = text; textSize = 12f; typeface = Typeface.DEFAULT_BOLD
        setTextColor(Color.DKGRAY); setPadding(0, 10, 0, 3)
    }
    private fun hint(text: String) = TextView(this).apply {
        this.text = text; textSize = 12f; setTextColor(Color.GRAY); setPadding(0, 6, 0, 8)
    }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    private fun showSetup() {
        val p = base("My Utility")
        p.addView(hint("Create a password and PIN. Both are required to unlock this app."))
        val pw = field("Create password (6+ characters)", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        val confirm = field("Confirm password", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        val pin = field("Create PIN (4–8 digits)", InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD)
        p.addView(label("PASSWORD")); p.addView(pw)
        p.addView(label("CONFIRM PASSWORD")); p.addView(confirm)
        p.addView(label("PIN")); p.addView(pin)
        p.addView(btn("Save security") {
            val a = pw.text.toString(); val b = confirm.text.toString(); val c = pin.text.toString()
            if (a.length < 6 || a != b || !c.matches(Regex("\\d{4,8}"))) {
                toast("Use a matching password of 6+ characters and a 4–8 digit PIN."); return@btn
            }
            SecureStore.setCredential(this, "password", a)
            SecureStore.setCredential(this, "pin", c)
            showChat()
        })
        p.addView(hint("SMS uses your SIM network. Carrier SMS charges may apply."))
    }

    private fun showUnlock() {
        val p = base("My Utility")
        p.addView(hint("Enter both credentials to unlock."))
        val pw = field("Password", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        val pin = field("PIN", InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD)
        p.addView(pw); p.addView(pin)
        p.addView(btn("Unlock") {
            if (SecureStore.credentialMatches(this, "password", pw.text.toString()) &&
                SecureStore.credentialMatches(this, "pin", pin.text.toString())) showChat()
            else toast("Incorrect password or PIN")
        })
    }

    private fun showChat() {
        val p = base("My Utility  ❤️")
        val top = TextView(this).apply {
            text = SecureStore.getSetting(this@MainActivity, "contact_name", "Sister ❤️")
            textSize = 17f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.rgb(25, 74, 61))
        }
        p.addView(top)
        p.addView(hint("SMS Messenger • No mobile data required"))
        phone = field("Recipient phone number, e.g. +923001234567", InputType.TYPE_CLASS_PHONE)
        phone.setText(SecureStore.getSetting(this, "peer_number"))
        p.addView(phone)
        signature = field("Automatic signature (default ❤️"))
        signature.setText(SecureStore.getSetting(this, "signature", "❤️"))
        p.addView(signature)
        val sigRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val sigSwitch = CheckBox(this).apply {
            text = "Append signature automatically"
            isChecked = SecureStore.getSetting(this@MainActivity, "signature_on", "true") == "true"
        }
        sigRow.addView(sigSwitch); p.addView(sigRow)
        p.addView(label("SIM CARD"))
        simSpinner = Spinner(this); p.addView(simSpinner)
        loadSims()
        p.addView(btn("Save contact & signature") {
            SecureStore.setSetting(this, "peer_number", phone.text.toString().trim())
            SecureStore.setSetting(this, "signature", signature.text.toString())
            SecureStore.setSetting(this, "signature_on", sigSwitch.isChecked.toString())
            toast("Saved")
        })
        p.addView(label("CONVERSATION"))
        val scroll = ScrollView(this)
        messages = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(4, 4, 4, 4) }
        scroll.addView(messages)
        p.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        composer = field("Write a message…")
        p.addView(composer)
        p.addView(btn("Send SMS  ➤") { sendSms(sigSwitch.isChecked) })
        p.addView(btn("Lock app") { showUnlock() })
        if (!hasPermissions()) requestPermissions(arrayOf(Manifest.permission.SEND_SMS, Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_PHONE_STATE), 501)
        renderMessages()
    }

    private fun hasPermissions(): Boolean =
        checkSelfPermission(Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED &&
        checkSelfPermission(Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED

    private fun loadSims() {
        val names = mutableListOf("Default SIM")
        subscriptions = emptyList()
        if (checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED) {
            try {
                subscriptions = getSystemService(SubscriptionManager::class.java).activeSubscriptionInfoList ?: emptyList()
                subscriptions.forEachIndexed { i, info ->
                    names.add("${info.displayName} • SIM ${info.simSlotIndex + 1}")
                }
            } catch (_: Exception) {}
        }
        simSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, names)
    }

    private fun sendSms(addSignature: Boolean) {
        val number = phone.text.toString().trim()
        var body = composer.text.toString().trim()
        if (number.isBlank() || body.isBlank()) { toast("Enter a phone number and message."); return }
        if (checkSelfPermission(Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.SEND_SMS), 502); return
        }
        if (addSignature) {
            val sig = signature.text.toString()
            if (sig.isNotBlank() && !body.endsWith(sig)) body += "\n$sig"
        }
        try {
            SecureStore.setSetting(this, "peer_number", number)
            val smsManager = if (Build.VERSION.SDK_INT >= 31) {
                val selected = simSpinner.selectedItemPosition - 1
                if (selected >= 0 && selected < subscriptions.size)
                    getSystemService(SmsManager::class.java).createForSubscriptionId(subscriptions[selected].subscriptionId)
                else getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }
            val parts = smsManager.divideMessage(body)
            val sentIntents = ArrayList<PendingIntent>()
            val deliveredIntents = ArrayList<PendingIntent>()
            parts.forEachIndexed { index, _ ->
                val sent = Intent(ACTION_SENT).setClass(this, SmsStatusReceiver::class.java).putExtra("part", index)
                val delivered = Intent(ACTION_DELIVERED).setClass(this, SmsStatusReceiver::class.java).putExtra("part", index)
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0
                sentIntents.add(PendingIntent.getBroadcast(this, 1000 + index, sent, flags))
                deliveredIntents.add(PendingIntent.getBroadcast(this, 2000 + index, delivered, flags))
            }
            val arr = SecureStore.loadMessages(this)
            arr.put(JSONObject().put("address", number).put("body", body)
                .put("time", System.currentTimeMillis()).put("direction", "out").put("status", "sending"))
            SecureStore.saveMessages(this, arr)
            smsManager.sendMultipartTextMessage(number, null, parts, sentIntents, deliveredIntents)
            composer.setText("")
            renderMessages()
            toast("SMS submitted. Delivery status will update if the carrier reports it.")
        } catch (e: Exception) { toast("SMS failed: ${e.message ?: "check SIM, permission and signal"}") }
    }

    private fun renderMessages() {
        if (!::messages.isInitialized) return
        messages.removeAllViews()
        val arr = SecureStore.loadMessages(this)
        if (arr.length() == 0) {
            messages.addView(hint("No messages yet. Incoming SMS from this contact will appear here when Android delivers the SMS_RECEIVED broadcast."))
            return
        }
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val outgoing = o.optString("direction") == "out"
            val bubble = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(13, 9, 13, 7)
                setBackgroundColor(if (outgoing) Color.rgb(214, 249, 207) else Color.WHITE)
            }
            val body = TextView(this).apply {
                text = o.optString("body"); textSize = 15f; setTextColor(Color.rgb(24, 39, 35))
            }
            val meta = TextView(this).apply {
                val date = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(o.optLong("time")))
                text = "$date  •  ${o.optString("status", if (outgoing) "sent" else "received")}"
                textSize = 10f; setTextColor(Color.GRAY); gravity = Gravity.END
            }
            bubble.addView(body); bubble.addView(meta)
            val holder = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = if (outgoing) Gravity.END else Gravity.START
                setPadding(0, 4, 0, 4)
            }
            holder.addView(bubble, LinearLayout.LayoutParams((resources.displayMetrics.widthPixels * .78f).toInt(), -2))
            messages.addView(holder)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 501 || requestCode == 502) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                if (::simSpinner.isInitialized) loadSims()
                toast("Permission granted")
            } else toast("SMS permission is required for SMS features.")
        }
    }
}
