# Manual Setup Steps — Free Telegram OTP (Cloudflare Workers)

1. **Create a Telegram Bot (Free)**
   - Open `@BotFather` in Telegram → send `/newbot` → choose a name (e.g. `Fayoumi Transport Verify`) and username (e.g. `fayoumi_verify_bot`).
   - Copy the **Bot Token**.

2. **Create a Cloudflare KV Namespace (Free Tier)**
   ```bash
   cd cloudflare-worker
   npx wrangler kv namespace create VERIFY_KV
   ```
   - Put the returned namespace `id` into `wrangler.jsonc` under `kv_namespaces` with binding `"VERIFY_KV"`.

3. **Set Worker Variables & Secrets (never commit them)**
   ```bash
   npx wrangler secret put TELEGRAM_BOT_TOKEN
   npx wrangler secret put TELEGRAM_WEBHOOK_SECRET   # any random 32+ char string
   npx wrangler secret put FIREBASE_SA_EMAIL         # from Firebase Service Account JSON
   npx wrangler secret put FIREBASE_SA_PRIVATE_KEY   # PKCS8 private_key from JSON
   ```
   - Add `"BOT_USERNAME": "fayoumi_verify_bot"` under `vars` in `wrangler.jsonc`.

4. **Deploy the Worker**
   ```bash
   npx wrangler deploy --main src/telegram-verify-worker.js
   ```

5. **Register the Telegram Webhook**
   ```bash
   curl -X POST "https://api.telegram.org/bot<BOT_TOKEN>/setWebhook" \
     -H "Content-Type: application/json" \
     -d '{"url":"https://<YOUR_WORKER_URL>/v1/telegram","secret_token":"<TELEGRAM_WEBHOOK_SECRET>"}'
   ```

6. **Wire the Worker URL in the Android App**
   - Pass your deployed worker URL into `TelegramContactVerifier(baseUrl = "https://<YOUR_WORKER_URL>")`.
   - Test with a real Egyptian number that has Telegram installed.
