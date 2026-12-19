// Cloudflare Worker (FREE tier) — Fayoumi Transport
// Zero-cost phone verification via Telegram contact-share + Firebase Custom Token.
// Bindings: VERIFY_KV (KV namespace)
// Vars: BOT_USERNAME
// Secrets: TELEGRAM_BOT_TOKEN, TELEGRAM_WEBHOOK_SECRET, FIREBASE_SA_EMAIL, FIREBASE_SA_PRIVATE_KEY (PKCS8 PEM)

const TTL_SECONDS = 600; // 10 minutes
const RATE_WINDOW_SECONDS = 60;
const MAX_STARTS_PER_WINDOW = 3;
const enc = new TextEncoder();

const CORS_HEADERS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type",
  "Cache-Control": "no-store",
};

const json = (obj, status = 200) =>
  new Response(JSON.stringify(obj), {
    status,
    headers: { "content-type": "application/json; charset=utf-8", ...CORS_HEADERS },
  });

const b64url = (buf) =>
  btoa(String.fromCharCode(...new Uint8Array(buf)))
    .replace(/\+/g, "-")
    .replace(/\//g, "_")
    .replace(/=+$/, "");

const randomToken = (bytes = 16) => b64url(crypto.getRandomValues(new Uint8Array(bytes)));

async function sha256Hex(text) {
  const d = await crypto.subtle.digest("SHA-256", enc.encode(text));
  return [...new Uint8Array(d)].map((b) => b.toString(16).padStart(2, "0")).join("");
}

// Egypt default normalization: 01XXXXXXXXX / 1XXXXXXXXX / 00201XXXXXXXXX -> 201XXXXXXXXX
function normalizeDigits(input) {
  let d = String(input || "").replace(/\D/g, "");
  if (d.startsWith("00")) d = d.slice(2);
  if (/^0\d{10}$/.test(d)) d = "20" + d.slice(1);
  if (/^(10|11|12|15)\d{8}$/.test(d)) d = "20" + d;
  return d;
}

function isValidEgyptDigits(d) {
  return /^20(10|11|12|15)\d{8}$/.test(d);
}

function timingSafeEqual(a, b) {
  if (a.length !== b.length) return false;
  let r = 0;
  for (let i = 0; i < a.length; i++) r |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return r === 0;
}

async function checkRateLimit(env, key, maxHits, windowSec) {
  const current = Number((await env.VERIFY_KV.get(key)) || "0");
  if (current >= maxHits) return false;
  await env.VERIFY_KV.put(key, String(current + 1), { expirationTtl: windowSec });
  return true;
}

async function tg(env, method, body) {
  return fetch(`https://api.telegram.org/bot${env.TELEGRAM_BOT_TOKEN}/${method}`, {
    method: "POST",
    headers: { "content-type": "application/json" },
    body: JSON.stringify(body),
  });
}

async function firebaseCustomToken(env, digits) {
  const now = Math.floor(Date.now() / 1000);
  const header = b64url(enc.encode(JSON.stringify({ alg: "RS256", typ: "JWT" })));
  const payload = b64url(
    enc.encode(
      JSON.stringify({
        iss: env.FIREBASE_SA_EMAIL,
        sub: env.FIREBASE_SA_EMAIL,
        aud: "https://identitytoolkit.googleapis.com/google.identity.identitytoolkit.v1.IdentityToolkit",
        iat: now,
        exp: now + 3600,
        uid: "ph_" + digits,
        claims: { phone_verified: true, phone: "+" + digits, phone_number: "+" + digits },
      })
    )
  );
  const pem = env.FIREBASE_SA_PRIVATE_KEY.replace(/\\n/g, "\n")
    .replace(/-----[^-]+-----/g, "")
    .replace(/\s+/g, "");
  const der = Uint8Array.from(atob(pem), (c) => c.charCodeAt(0));
  const key = await crypto.subtle.importKey(
    "pkcs8",
    der,
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"]
  );
  const sig = await crypto.subtle.sign("RSASSA-PKCS1-v1_5", key, enc.encode(`${header}.${payload}`));
  return `${header}.${payload}.${b64url(sig)}`;
}

async function handleStart(request, env) {
  const { phone, pollSecret } = await request.json().catch(() => ({}));
  const digits = normalizeDigits(phone);
  if (!isValidEgyptDigits(digits) || !pollSecret || String(pollSecret).length < 32) {
    return json({ ok: false, error: "invalid_input", message: "رقم الهاتف المصري غير صالح." }, 400);
  }

  const clientIp = request.headers.get("CF-Connecting-IP") || "unknown";
  const phoneOk = await checkRateLimit(env, `rl:p:${digits}`, MAX_STARTS_PER_WINDOW, RATE_WINDOW_SECONDS);
  const ipOk = await checkRateLimit(env, `rl:ip:${clientIp}`, 10, RATE_WINDOW_SECONDS);
  if (!phoneOk || !ipOk) {
    return json({ ok: false, error: "rate_limited", message: "تم إرسال طلبات كثيرة. انتظر دقيقة وحاول مجدداً." }, 429);
  }

  const nonce = randomToken(16);
  await env.VERIFY_KV.put(
    `s:${nonce}`,
    JSON.stringify({ digits, pollHash: await sha256Hex(pollSecret), status: "pending", createdAt: Date.now() }),
    { expirationTtl: TTL_SECONDS }
  );
  return json({
    ok: true,
    nonce,
    deepLink: `https://t.me/${env.BOT_USERNAME}?start=${nonce}`,
    expiresInSeconds: TTL_SECONDS,
  });
}

async function handleStatus(url, env) {
  const nonce = url.searchParams.get("nonce") || "";
  const pollSecret = url.searchParams.get("pollSecret") || "";
  if (!nonce || !pollSecret) return json({ ok: false, error: "invalid_input" }, 400);

  const raw = await env.VERIFY_KV.get(`s:${nonce}`);
  if (!raw) return json({ ok: false, status: "expired", message: "انتهت صلاحية الجلسة." }, 410);

  const s = JSON.parse(raw);
  if (!timingSafeEqual(s.pollHash, await sha256Hex(pollSecret))) {
    return json({ ok: false, error: "forbidden" }, 403);
  }
  if (s.status !== "verified") return json({ ok: true, status: "pending" });

  // Single-use session: delete immediately after minting custom token
  await env.VERIFY_KV.delete(`s:${nonce}`);
  const token = await firebaseCustomToken(env, s.digits);
  return json({ ok: true, status: "verified", customToken: token, phoneE164: "+" + s.digits });
}

async function handleTelegram(request, env) {
  const secret = request.headers.get("X-Telegram-Bot-Api-Secret-Token") || "";
  if (!timingSafeEqual(secret, env.TELEGRAM_WEBHOOK_SECRET || "")) {
    return new Response("forbidden", { status: 403 });
  }
  const update = await request.json().catch(() => null);
  const msg = update?.message;
  if (!msg) return new Response("ok");
  const chatId = msg.chat.id;

  // Step 1: /start <nonce> -> ask user to share own phone contact
  if (msg.text && msg.text.startsWith("/start")) {
    const nonce = (msg.text.split(" ")[1] || "").trim();
    const raw = nonce && (await env.VERIFY_KV.get(`s:${nonce}`));
    if (!raw) {
      await tg(env, "sendMessage", {
        chat_id: chatId,
        text: "انتهت صلاحية طلب التحقق. ارجع لتطبيق الفيومي ترانسبورت وابدأ من جديد.",
      });
      return new Response("ok");
    }
    await env.VERIFY_KV.put(`c:${chatId}`, JSON.stringify({ nonce }), { expirationTtl: TTL_SECONDS });
    await tg(env, "sendMessage", {
      chat_id: chatId,
      text: "أهلاً بك في الفيومي ترانسبورت!\nاضغط الزر بالأسفل لمشاركة رقم هاتفك وتأكيد حسابك مجاناً.",
      reply_markup: {
        keyboard: [[{ text: "📱 شارك رقمي لتأكيد الحساب", request_contact: true }]],
        resize_keyboard: true,
        one_time_keyboard: true,
      },
    });
    return new Response("ok");
  }

  // Step 2: verify sender owns the shared contact AND phone matches app input
  if (msg.contact) {
    const link = await env.VERIFY_KV.get(`c:${chatId}`);
    if (!link) return new Response("ok");
    const { nonce } = JSON.parse(link);
    const raw = await env.VERIFY_KV.get(`s:${nonce}`);
    if (!raw) return new Response("ok");
    const s = JSON.parse(raw);

    const ownContact = msg.contact.user_id === msg.from.id;
    const sameNumber = normalizeDigits(msg.contact.phone_number) === s.digits;
    if (ownContact && sameNumber) {
      s.status = "verified";
      await env.VERIFY_KV.put(`s:${nonce}`, JSON.stringify(s), { expirationTtl: 300 });
      await env.VERIFY_KV.delete(`c:${chatId}`);
      await tg(env, "sendMessage", {
        chat_id: chatId,
        text: "تم التحقق من رقمك بنجاح ✅\nيمكنك العودة الآن إلى تطبيق الفيومي ترانسبورت.",
        reply_markup: { remove_keyboard: true },
      });
    } else {
      await tg(env, "sendMessage", {
        chat_id: chatId,
        text: ownContact
          ? "الرقم الذي شاركته لا يطابق الرقم المكتوب في التطبيق. حاول مجدداً."
          : "يجب مشاركة رقمك الشخصي أنت وليس جهة اتصال أخرى.",
        reply_markup: { remove_keyboard: true },
      });
    }
  }
  return new Response("ok");
}

export default {
  async fetch(request, env) {
    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: CORS_HEADERS });
    }
    const url = new URL(request.url);
    try {
      if (request.method === "GET" && url.pathname === "/health") {
        return json({ ok: true, service: "fayoumi-transport-telegram-verify", freeTier: true });
      }
      if (request.method === "POST" && url.pathname === "/v1/verify/start") return await handleStart(request, env);
      if (request.method === "GET" && url.pathname === "/v1/verify/status") return await handleStatus(url, env);
      if (request.method === "POST" && url.pathname === "/v1/telegram") return await handleTelegram(request, env);
      return json({ ok: false, error: "not_found" }, 404);
    } catch {
      return json({ ok: false, error: "server_error" }, 500);
    }
  },
};
