# My Utility — Native Android SMS Messenger

**This is an Android Studio source project, not a prebuilt APK.** It is designed for Android phones with cellular SMS capability.

## Features in this source version
- App label: My Utility
- Password + PIN gate; PBKDF2 credential hashes with random salts
- Encrypted local message history using AES-GCM and Android Keystore
- Native SMS sending using `SmsManager`, including multipart SMS
- Sent and delivery status PendingIntents (delivery depends on carrier support)
- Incoming SMS capture using `SMS_RECEIVED` broadcast
- Dual-SIM selection when Android exposes active subscriptions and READ_PHONE_STATE is granted
- Automatic signature (default ❤️)
- Android system keyboard emoji input

## Build APK
1. Install Android Studio (current stable) and Android SDK Platform 35.
2. Open this folder in Android Studio.
3. Allow Gradle sync and install any requested build tools.
4. Choose **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
5. The debug APK is normally created at `app/build/outputs/apk/debug/app-debug.apk`.

## Setup on BOTH phones
1. Install the APK.
2. On first launch, create a password (6+ characters) and a PIN (4–8 digits).
3. Grant SMS and phone-state permissions when requested.
4. Enter the other person's number and select the SIM to send from.
5. Set signature; default is ❤️.
6. Repeat on the other phone using the other person's number.

## Important limitations / production notes
- Incoming SMS reception uses the Android `SMS_RECEIVED` broadcast. Device OEM/background restrictions can affect delivery. For a fully featured default SMS app, the app must implement Android's complete default-SMS role contract, including SMS_DELIVER handling, SMS Provider writes, RespondViaMessageService and SENDTO handling; this project does **not** request or claim the default SMS role.
- SMS delivery reports are network/carrier dependent; a "sent" result only means Android/carrier accepted the send request, not that the recipient read it.
- SMS is not end-to-end encrypted. The local on-device chat database is encrypted, but the SMS travels through the carrier as ordinary SMS.
- Password/PIN screen is an app-level privacy barrier, not protection against a rooted/compromised phone, notification previews, or someone with device access and debugging tools.
- The app does not secretly hide its permissions or SMS activity. Android will show SMS permissions to the user.
- Emoji availability is provided by the Android keyboard/OS. SMS with emoji often uses Unicode encoding, reducing characters per SMS segment and potentially increasing charges.
- Some Android versions require Google Play policy declarations for SMS permissions if distributed through Play. Sideloading/testing is separate.
- This project needs a real Android build/test cycle on both devices before being described as production-ready. The current environment has no Android SDK/Gradle installation, so an APK could not be compiled or device-tested here.
