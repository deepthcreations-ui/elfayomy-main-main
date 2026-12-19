const CORS_HEADERS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type, X-Hub-Signature-256",
  "Cache-Control": "no-store",
};

const OTP_POST_ROUTES = {
  "/send-twilio-otp": "sendTwilioOtp",
  "/verify-twilio-otp": "verifyTwilioOtp",
  "/whatsapp/send-otp": "sendWhatsappOtp",
  "/whatsapp/verify-otp": "verifyWhatsappOtp",
};

const FUNCTIONS_BASE = "https://europe-west1-elfayomy-8a5b1.cloudfunctions.net";

function json(data, status = 200) {
  return new Response(JSON.stringify(data), {
    status,
    headers: { "Content-Type": "application/json; charset=utf-8", ...CORS_HEADERS },
  });
}

function isValidEgyptianPhone(rawPhone) {
  const digits = String(rawPhone || "").replace(/\D/g, "");
  let localTen = null;
  if (digits.startsWith("20") && digits.length === 12) localTen = digits.slice(2);
  else if (digits.startsWith("0") && digits.length === 11) localTen = digits.slice(1);
  else if (digits.length === 10) localTen = digits;
  return Boolean(localTen && /^(10|11|12|15)\d{8}$/.test(localTen));
}

export default {
  async fetch(request) {
    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: CORS_HEADERS });
    }

    const url = new URL(request.url);
    if (url.pathname === "/health" && request.method === "GET") {
      return json({ ok: true, service: "fayoumi-transport-auth", backend: "firebase-functions" });
    }

    // Hosted Meta Embedded Signup Portal (GET HTML)
    if (url.pathname === "/whatsapp/embedded-signup" && request.method === "GET") {
      const target = `${FUNCTIONS_BASE}/whatsappEmbeddedSignupPage${url.search}`;
      const upstream = await fetch(target, { method: "GET" });
      return new Response(await upstream.text(), {
        status: upstream.status,
        headers: {
          "Content-Type": upstream.headers.get("Content-Type") || "text/html; charset=utf-8",
          "Cache-Control": "no-store",
        },
      });
    }

    // Complete Embedded Signup Callback (POST JSON)
    if (url.pathname === "/whatsapp/complete-signup" && request.method === "POST") {
      const upstream = await fetch(`${FUNCTIONS_BASE}/completeWhatsappEmbeddedSignup`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: await request.text(),
      });
      return new Response(await upstream.text(), {
        status: upstream.status,
        headers: {
          "Content-Type": upstream.headers.get("Content-Type") || "application/json; charset=utf-8",
          ...CORS_HEADERS,
        },
      });
    }

    // Meta Webhook Receiver (GET verification + POST signed payloads)
    if (url.pathname === "/whatsapp/webhook") {
      const upstream = await fetch(`${FUNCTIONS_BASE}/whatsappWebhook${url.search}`, {
        method: request.method,
        headers: {
          ...(request.headers.get("content-type") ? { "Content-Type": request.headers.get("content-type") } : {}),
          ...(request.headers.get("x-hub-signature-256")
            ? { "X-Hub-Signature-256": request.headers.get("x-hub-signature-256") }
            : {}),
        },
        body: request.method === "GET" || request.method === "HEAD" ? undefined : await request.arrayBuffer(),
      });
      return new Response(await upstream.text(), {
        status: upstream.status,
        headers: {
          "Content-Type": upstream.headers.get("Content-Type") || "text/plain; charset=utf-8",
        },
      });
    }

    const firebaseFunction = OTP_POST_ROUTES[url.pathname];
    if (!firebaseFunction) return json({ ok: false, message: "Not found" }, 404);
    if (request.method !== "POST") {
      return json({ ok: false, message: "طريقة الطلب غير مدعومة." }, 405);
    }

    const contentLength = Number(request.headers.get("content-length") || 0);
    if (contentLength > 4096) {
      return json({ ok: false, message: "حجم الطلب أكبر من المسموح." }, 413);
    }

    const body = await request.json().catch(() => null);
    if (!body || typeof body !== "object" || !isValidEgyptianPhone(body.phoneE164 || body.phone)) {
      return json({ ok: false, message: "يرجى إدخال رقم موبايل مصري صحيح." }, 400);
    }
    if (
      (firebaseFunction === "verifyTwilioOtp" || firebaseFunction === "verifyWhatsappOtp") &&
      !/^\d{6}$/.test(String(body.code || "").trim())
    ) {
      return json({ ok: false, message: "رقم الهاتف أو رمز التأكيد غير صالح." }, 400);
    }

    const controller = new AbortController();
    const timeout = setTimeout(() => controller.abort(), 20_000);
    try {
      const upstream = await fetch(`${FUNCTIONS_BASE}/${firebaseFunction}`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(body),
        signal: controller.signal,
      });
      const responseBody = await upstream.text();
      return new Response(responseBody, {
        status: upstream.status,
        headers: {
          "Content-Type": upstream.headers.get("Content-Type") || "application/json; charset=utf-8",
          ...CORS_HEADERS,
        },
      });
    } catch {
      return json({ ok: false, message: "تعذر الاتصال بخادم التحقق. حاول مرة أخرى." }, 502);
    } finally {
      clearTimeout(timeout);
    }
  },
};
