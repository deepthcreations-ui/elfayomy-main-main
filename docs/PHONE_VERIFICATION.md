# Free Phone Verification — Fayoumi Transport

## Why not Firebase SMS or Twilio?
- **Firebase Phone Auth (SMS)** requires the paid **Blaze** plan and charges per SMS to Egypt (`+20`).
- **Twilio SMS** is very expensive per message to Egyptian carriers (Vodafone / Orange / Etisalat / WE).
- **Telegram Gateway API** requires a funded balance for non-self numbers.

## Chosen Free Architecture (Zero Cost)
```
Android App (PhoneVerifier)
   ├── Primary Free: TelegramContactVerifier  ──► Cloudflare Worker (free tier + KV)
   │                                                  ├── Verifies contact.user_id === from.id
   │                                                  ├── Rate limits by phone & IP
   │                                                  └── Mints Firebase Custom Token (phone_verified: true)
   ├── Fallback Free: Google Sign-In (already integrated via Credential Manager)
   └── Debug Only: DebugFakePhoneVerifier (blocked in release builds)
```

## Components Added
- Worker: `cloudflare-worker/src/telegram-verify-worker.js`
- Android Client: `app/src/main/java/com/example/data/auth/PhoneVerifier.kt`
- Manifest Visibility: `<queries>` for `org.telegram.messenger` in `app/src/main/AndroidManifest.xml`
- Existing Egyptian Phone Validator reused: `EgyptPhoneValidator` in `PhoneAuthHelper.kt`

## Assumptions
1. Region default is Egypt (`+20`, prefixes `10 / 11 / 12 / 15`).
2. `pollSecret` is a 24-byte CSPRNG value hashed with SHA-256 in KV; sessions expire after 10 min and are single-use.
3. For users without Telegram, Google Sign-In remains available at zero cost.
4. For users who require pure SMS later at low cost in Egypt, a self-hosted Android SMS gateway (`capcom6/android-sms-gateway`) or a local aggregator (e.g. Akedly) can be plugged into the same `PhoneVerifier` interface.
