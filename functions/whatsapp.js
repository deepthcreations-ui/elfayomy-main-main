const { onRequest, onCall, HttpsError } = require("firebase-functions/v2/https");
const crypto = require("crypto");

const REGION = "europe-west1";
const GRAPH_API_VERSION = "v22.0";
const GRAPH_API_BASE = `https://graph.facebook.com/${GRAPH_API_VERSION}`;
const DEFAULT_TEMPLATE_NAME = "fayoumi_auth_otp";
const DEFAULT_TEMPLATE_LANG = "ar";
const ALLOWED_ADMIN_EMAIL = "yooooosef.tv@gmail.com";

const PROJECT_ID = process.env.GCLOUD_PROJECT || "elfayomy-8a5b1";
const FUNCTIONS_BASE_URL = `https://${REGION}-${PROJECT_ID}.cloudfunctions.net`;
const WORKER_BASE_URL = "https://elfayomy-shuttle-auth.chinese-portal.workers.dev";

// Countries officially eligible for WhatsApp Business App Coexistence onboarding per Meta specs.
// Note: Meta progressively expands this list; Egypt (+20) and some MENA/EEA regions require
// live Graph API verification or portfolio eligibility confirmation before linking.
const META_KNOWN_RESTRICTED_COEXISTENCE_CODES = new Set([
  "44", "33", "49", "39", "34", "31", "32", "43", "48", "46", "45", "358", "353", "351", "30",
  "420", "36", "40", "359", "385", "421", "386", "370", "371", "372", "352", "356", "357",
  "47", "354", "423", // EEA / UK restrictions historically tracked by Meta
  "81", "82", "61", "90", "234", "27", "7"
]);

function normalizeEgyptOrIntlPhoneE164(rawPhone) {
  const raw = String(rawPhone || "").trim();
  const digits = raw.replace(/\D/g, "");
  let localTen = null;
  if (digits.startsWith("20") && digits.length === 12) localTen = digits.slice(2);
  else if (digits.startsWith("0") && digits.length === 11) localTen = digits.slice(1);
  else if (digits.length === 10 && /^(10|11|12|15)/.test(digits)) localTen = digits;
  if (localTen && /^(10|11|12|15)\d{8}$/.test(localTen)) {
    return `+20${localTen}`;
  }
  if (/^[1-9]\d{7,14}$/.test(digits)) {
    return `+${digits}`;
  }
  return null;
}

function normalizeEgyptE164Only(rawPhone) {
  const digits = String(rawPhone || "").replace(/\D/g, "");
  let localTen = null;
  if (digits.startsWith("20") && digits.length === 12) localTen = digits.slice(2);
  else if (digits.startsWith("0") && digits.length === 11) localTen = digits.slice(1);
  else if (digits.length === 10) localTen = digits;
  if (!localTen || !/^(10|11|12|15)\d{8}$/.test(localTen)) return null;
  return `+20${localTen}`;
}

function maskPhone(e164) {
  if (!e164 || e164.length < 6) return "***";
  return `${e164.slice(0, 5)}****${e164.slice(-2)}`;
}

function extractCountryDialPrefix(e164) {
  const digits = String(e164 || "").replace(/\D/g, "");
  if (!digits) return "";
  if (digits.startsWith("20")) return "20";
  if (digits.startsWith("1")) return "1";
  if (digits.startsWith("966") || digits.startsWith("971") || digits.startsWith("358") || digits.startsWith("353")) {
    return digits.slice(0, 3);
  }
  return digits.slice(0, 2);
}

function isDecodedAdmin(decoded) {
  if (!decoded) return false;
  if (decoded.admin === true || decoded.role === "admin") return true;
  return decoded.email === ALLOWED_ADMIN_EMAIL && decoded.email_verified === true;
}

function timingSafeMatch(a, b) {
  const bufA = Buffer.from(String(a || ""), "utf8");
  const bufB = Buffer.from(String(b || ""), "utf8");
  if (bufA.length === 0 || bufA.length !== bufB.length) return false;
  return crypto.timingSafeEqual(bufA, bufB);
}

function escapeHtml(str) {
  return String(str || "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

module.exports = function registerWhatsappFunctions(admin, db, targetExports) {
  const publicConfigRef = db.collection("whatsapp_config").doc("status");
  const privateConfigRef = db.collection("whatsapp_private_config").doc("meta");

  async function requireAdminCall(request) {
    if (!request.auth) {
      throw new HttpsError("unauthenticated", "يجب تسجيل الدخول كمسؤول أولاً.");
    }
    const token = request.auth.token || {};
    if (!isDecodedAdmin(token)) {
      throw new HttpsError("permission-denied", "هذه الصلاحية مخصصة لمدير النظام فقط.");
    }
    return token;
  }

  async function loadConfig() {
    const [pubSnap, privSnap] = await Promise.all([
      publicConfigRef.get().catch(() => null),
      privateConfigRef.get().catch(() => null),
    ]);
    const pub = pubSnap && pubSnap.exists ? pubSnap.data() || {} : {};
    const priv = privSnap && privSnap.exists ? privSnap.data() || {} : {};

    const metaAppId = (process.env.META_APP_ID || pub.metaAppId || "").trim();
    const metaConfigId = (process.env.META_CONFIG_ID || pub.metaConfigId || "").trim();
    const metaAppSecret = (process.env.META_APP_SECRET || priv.metaAppSecret || "").trim();
    const verifyToken = (process.env.META_VERIFY_TOKEN || priv.verifyToken || "").trim();
    const accessToken = (
      process.env.WHATSAPP_SYSTEM_USER_TOKEN ||
      priv.systemUserToken ||
      priv.oauthAccessToken ||
      ""
    ).trim();
    const wabaId = (process.env.WHATSAPP_WABA_ID || pub.wabaId || "").trim();
    const phoneNumberId = (process.env.WHATSAPP_PHONE_NUMBER_ID || pub.phoneNumberId || "").trim();
    const templateName = (process.env.WHATSAPP_OTP_TEMPLATE_NAME || pub.templateName || DEFAULT_TEMPLATE_NAME).trim();
    const templateLang = (process.env.WHATSAPP_OTP_TEMPLATE_LANG || pub.templateLanguage || DEFAULT_TEMPLATE_LANG).trim();

    return {
      pub,
      priv,
      metaAppId,
      metaConfigId,
      metaAppSecret,
      verifyToken,
      accessToken,
      wabaId,
      phoneNumberId,
      templateName,
      templateLang,
    };
  }

  async function updatePublicStatus(patch) {
    await publicConfigRef.set(
      {
        webhookUrl: `${FUNCTIONS_BASE_URL}/whatsappWebhook`,
        workerWebhookUrl: `${WORKER_BASE_URL}/whatsapp/webhook`,
        migrationLockEnforced: true,
        ...patch,
        updatedAtMillis: Date.now(),
      },
      { merge: true }
    );
  }

  async function graphRequest(path, { method = "GET", accessToken, body = null } = {}) {
    if (!accessToken) {
      throw new Error("MISSING_META_TOKEN");
    }
    const headers = {
      Authorization: `Bearer ${accessToken}`,
    };
    const options = { method, headers };
    if (body !== null && body !== undefined) {
      headers["Content-Type"] = "application/json";
      options.body = JSON.stringify(body);
    }
    const res = await fetch(`${GRAPH_API_BASE}${path}`, options);
    const json = await res.json().catch(() => ({}));
    return { ok: res.ok, status: res.status, data: json };
  }

  async function inspectCoexistenceFromGraph({ wabaId, phoneNumberId, accessToken, finishType = "" }) {
    const diagnostics = {
      checkedAtMillis: Date.now(),
      wabaId: wabaId || "",
      phoneNumberId: phoneNumberId || "",
      displayPhoneNumber: "",
      verifiedName: "",
      platformType: "",
      isOnBizApp: false,
      codeVerificationStatus: "",
      qualityRating: "",
      accountMode: "",
      accountReviewStatus: "",
      businessVerificationStatus: "",
      webhookSubscribed: false,
      coexistenceStatus: "pending_verification",
      coexistenceEligible: false,
      migrationBlockedReason: "",
    };

    if (!wabaId || !phoneNumberId || !accessToken) {
      diagnostics.coexistenceStatus = "awaiting_meta_credentials";
      diagnostics.migrationBlockedReason = "بانتظار ربط Meta Embedded Signup وتوفر Access Token وWABA وPhone Number ID.";
      return diagnostics;
    }

    const [phoneRes, wabaRes, subsRes] = await Promise.all([
      graphRequest(
        `/${encodeURIComponent(phoneNumberId)}?fields=id,display_phone_number,verified_name,code_verification_status,quality_rating,platform_type,account_mode,throughput,is_official_business_account,is_on_biz_app,status`,
        { accessToken }
      ),
      graphRequest(
        `/${encodeURIComponent(wabaId)}?fields=id,name,account_review_status,business_verification_status,currency,timezone_id,ownership_type,on_behalf_of_business_info`,
        { accessToken }
      ),
      graphRequest(`/${encodeURIComponent(wabaId)}/subscribed_apps`, { accessToken }),
    ]);

    if (!phoneRes.ok) {
      const errMsg = phoneRes.data?.error?.message || "تعذر قراءة بيانات الرقم من Meta Graph API.";
      diagnostics.coexistenceStatus = "graph_check_failed";
      diagnostics.migrationBlockedReason = errMsg;
      return diagnostics;
    }

    const p = phoneRes.data || {};
    const w = wabaRes.ok ? wabaRes.data || {} : {};
    const subs = subsRes.ok && Array.isArray(subsRes.data?.data) ? subsRes.data.data : [];

    diagnostics.displayPhoneNumber = String(p.display_phone_number || "");
    diagnostics.verifiedName = String(p.verified_name || "");
    diagnostics.platformType = String(p.platform_type || "");
    diagnostics.isOnBizApp = Boolean(p.is_on_biz_app);
    diagnostics.codeVerificationStatus = String(p.code_verification_status || "");
    diagnostics.qualityRating = String(p.quality_rating || "");
    diagnostics.accountMode = String(p.account_mode || "");
    diagnostics.accountReviewStatus = String(w.account_review_status || "");
    diagnostics.businessVerificationStatus = String(w.business_verification_status || "");
    diagnostics.webhookSubscribed = subs.length > 0;

    // Non-destructive guard:
    // Coexistence is safe ONLY when the onboarding finished via whatsapp_business_app_onboarding OR
    // Graph API explicitly indicates SMB Coexistence / Cloud API without breaking mobile app link.
    const isCoexistenceSignal =
      finishType === "FINISH_WHATSAPP_BUSINESS_APP_ONBOARDING" ||
      diagnostics.isOnBizApp ||
      diagnostics.platformType === "CLOUD_API";

    if (diagnostics.isOnBizApp || finishType === "FINISH_WHATSAPP_BUSINESS_APP_ONBOARDING") {
      diagnostics.coexistenceEligible = true;
      diagnostics.coexistenceStatus = "coexistence_active";
      diagnostics.migrationBlockedReason = "";
    } else if (diagnostics.platformType === "CLOUD_API" && diagnostics.codeVerificationStatus === "VERIFIED") {
      diagnostics.coexistenceEligible = true;
      diagnostics.coexistenceStatus = "cloud_api_connected";
      diagnostics.migrationBlockedReason =
        "الرقم متصل بـ Cloud API؛ يُنصح بالتأكد من عدم تنفيذ أي أمر فصل عن تطبيق الموبايل.";
    } else if (!isCoexistenceSignal) {
      diagnostics.coexistenceEligible = false;
      diagnostics.coexistenceStatus = "migration_blocked_safety";
      diagnostics.migrationBlockedReason =
        "تم حظر نقل الرقم تلقائياً: لم يؤكد Meta Graph API تفعيل وضع WhatsApp Business App Onboarding لهذا الرقم.";
    }

    return diagnostics;
  }

  // 1) Admin pre-flight Coexistence Eligibility Checker & Safe Sync
  targetExports.checkWhatsappCoexistenceEligibility = onCall({ region: REGION }, async (request) => {
    await requireAdminCall(request);
    const data = request.data || {};
    const cfg = await loadConfig();

    const phoneInput = String(data.businessPhoneNumber || cfg.pub.businessPhoneNumber || "").trim();
    const wabaId = String(data.wabaId || cfg.wabaId || "").trim();
    const phoneNumberId = String(data.phoneNumberId || cfg.phoneNumberId || "").trim();

    let e164 = null;
    if (phoneInput) {
      e164 = normalizeEgyptOrIntlPhoneE164(phoneInput);
      if (!e164) {
        throw new HttpsError("invalid-argument", "أدخل رقم WhatsApp Business بصيغة دولية أو مصرية صحيحة.");
      }
    }

    const dialCode = extractCountryDialPrefix(e164);
    const isRestrictedRegion = dialCode ? META_KNOWN_RESTRICTED_COEXISTENCE_CODES.has(dialCode) : false;

    const checks = [];
    checks.push({
      key: "phone_format",
      passed: !phoneInput || Boolean(e164),
      label: e164
        ? `الرقم بصيغة دولية سليمة (${maskPhone(e164)})`
        : "لم يتم إدخال رقم للمراجعة المسبقة (اختياري قبل Embedded Signup).",
    });
    checks.push({
      key: "region_policy",
      passed: !isRestrictedRegion,
      label: isRestrictedRegion
        ? `رمز الدولة (+${dialCode}) قد يكون مقيداً في Coexistence طبقاً لسياسة Meta الحالية.`
        : `المنطقة (+${dialCode || "20"}) مؤهلة مبدئياً لمسار WhatsApp Business App Onboarding (بشرط دعم حساب الأعمال).`,
    });
    checks.push({
      key: "meta_app_config",
      passed: Boolean(cfg.metaAppId && cfg.metaConfigId),
      label: cfg.metaAppId && cfg.metaConfigId
        ? "معرّف تطبيق Meta وConfig ID مضبوطان لـ Embedded Signup v2."
        : "يرجى إدخال META_APP_ID و META_CONFIG_ID لفتح Embedded Signup.",
    });
    checks.push({
      key: "no_migration_lock",
      passed: true,
      label: "قفل الأمان مفعّل: ممنوع استدعاء /register أو نقل الرقم من تطبيق WhatsApp Business.",
    });

    let graphDiagnostics = null;
    if (wabaId && phoneNumberId && cfg.accessToken) {
      graphDiagnostics = await inspectCoexistenceFromGraph({
        wabaId,
        phoneNumberId,
        accessToken: cfg.accessToken,
        finishType: String(cfg.pub.lastFinishEventType || ""),
      });
      checks.push({
        key: "graph_api_status",
        passed: graphDiagnostics.coexistenceEligible,
        label: graphDiagnostics.coexistenceEligible
          ? `Graph API متصل (${graphDiagnostics.displayPhoneNumber || phoneNumberId}) • وضع: ${graphDiagnostics.coexistenceStatus}`
          : (graphDiagnostics.migrationBlockedReason || "لم يكتمل ربط Coexistence في Meta Graph API بعد."),
      });
    }

    const preflightReady = Boolean(
      !isRestrictedRegion &&
      (!phoneInput || Boolean(e164)) &&
      cfg.metaAppId &&
      cfg.metaConfigId
    );

    const statusSummary = graphDiagnostics
      ? (graphDiagnostics.coexistenceEligible ? graphDiagnostics.coexistenceStatus : "migration_blocked_safety")
      : (preflightReady ? "eligible_for_onboarding" : "needs_configuration");

    await updatePublicStatus({
      ...(e164 ? { businessPhoneNumber: e164 } : {}),
      eligibilityChecked: true,
      eligibilityCheckedAtMillis: Date.now(),
      eligibilityPassed: graphDiagnostics ? graphDiagnostics.coexistenceEligible : preflightReady,
      eligibilityRegionSupported: !isRestrictedRegion,
      coexistenceStatus: statusSummary,
      ...(graphDiagnostics ? {
        wabaId: graphDiagnostics.wabaId,
        phoneNumberId: graphDiagnostics.phoneNumberId,
        displayPhoneNumber: graphDiagnostics.displayPhoneNumber,
        verifiedName: graphDiagnostics.verifiedName,
        platformType: graphDiagnostics.platformType,
        isOnBizApp: graphDiagnostics.isOnBizApp,
        codeVerificationStatus: graphDiagnostics.codeVerificationStatus,
        qualityRating: graphDiagnostics.qualityRating,
        accountReviewStatus: graphDiagnostics.accountReviewStatus,
        businessVerificationStatus: graphDiagnostics.businessVerificationStatus,
        webhookSubscribed: graphDiagnostics.webhookSubscribed,
        eligibilityReason: graphDiagnostics.migrationBlockedReason,
      } : {
        eligibilityReason: isRestrictedRegion
          ? "المنطقة غير مدعومة لوضع Coexistence — تم حظر أي نقل للرقم."
          : (cfg.metaAppId && cfg.metaConfigId
              ? "مؤهل لبدء Meta Embedded Signup عبر وضع whatsapp_business_app_onboarding."
              : "أكمل إعداد META_APP_ID و META_CONFIG_ID أولاً."),
      }),
    });

    return {
      ok: true,
      preflightReady,
      coexistenceStatus: statusSummary,
      migrationLockEnforced: true,
      checks,
      graphDiagnostics,
    };
  });

  // 2) Admin save public Meta IDs (non-secret: App ID, Config ID, optional manual WABA/Phone ID inspection)
  targetExports.saveWhatsappPublicSetup = onCall({ region: REGION }, async (request) => {
    await requireAdminCall(request);
    const data = request.data || {};
    const metaAppId = String(data.metaAppId || "").trim().slice(0, 64);
    const metaConfigId = String(data.metaConfigId || "").trim().slice(0, 64);
    const businessPhoneRaw = String(data.businessPhoneNumber || "").trim();
    const templateName = String(data.templateName || DEFAULT_TEMPLATE_NAME).trim().toLowerCase().replace(/[^a-z0-9_]/g, "") || DEFAULT_TEMPLATE_NAME;
    const templateLanguage = String(data.templateLanguage || DEFAULT_TEMPLATE_LANG).trim() || DEFAULT_TEMPLATE_LANG;

    let normalizedPhone = "";
    if (businessPhoneRaw) {
      normalizedPhone = normalizeEgyptOrIntlPhoneE164(businessPhoneRaw) || "";
      if (!normalizedPhone) {
        throw new HttpsError("invalid-argument", "صيغة رقم WhatsApp Business غير صالحة.");
      }
    }

    const patch = {
      metaAppId,
      metaConfigId,
      templateName,
      templateLanguage,
      ...(normalizedPhone ? { businessPhoneNumber: normalizedPhone } : {}),
    };

    // Allow manual read-only binding of existing WABA/Phone ID ONLY if not triggering migration/register
    const manualWabaId = String(data.wabaId || "").trim().slice(0, 64);
    const manualPhoneId = String(data.phoneNumberId || "").trim().slice(0, 64);
    if (manualWabaId) patch.wabaId = manualWabaId;
    if (manualPhoneId) patch.phoneNumberId = manualPhoneId;

    await updatePublicStatus(patch);
    return { ok: true, message: "تم حفظ إعدادات Meta العامة بأمان." };
  });

  // 3) Admin one-time Hosted Embedded Signup Session Creator
  exports.createWhatsappSignupSession = onCall({ region: REGION }, async (request) => {
    const adminToken = await requireAdminCall(request);
    const cfg = await loadConfig();
    if (!cfg.metaAppId || !cfg.metaConfigId) {
      throw new HttpsError(
        "failed-precondition",
        "يرجى إدخال Meta App ID و Embedded Signup Config ID وحفظهما قبل بدء الربط."
      );
    }

    const nonce = crypto.randomBytes(24).toString("hex");
    const expiresAtMillis = Date.now() + 15 * 60_000;
    await db.collection("whatsapp_signup_sessions").doc(nonce).set({
      nonce,
      adminUid: adminToken.uid,
      adminEmail: adminToken.email || "",
      used: false,
      expiresAtMillis,
      createdAtMillis: Date.now(),
    });

    const signupUrl = `${FUNCTIONS_BASE_URL}/whatsappEmbeddedSignupPage?session=${nonce}`;
    const workerSignupUrl = `${WORKER_BASE_URL}/whatsapp/embedded-signup?session=${nonce}`;
    await updatePublicStatus({
      lastEmbeddedSignupUrl: signupUrl,
      lastEmbeddedSignupWorkerUrl: workerSignupUrl,
      coexistenceStatus: cfg.pub.coexistenceStatus || "onboarding_initiated",
    });

    return {
      ok: true,
      sessionNonce: nonce,
      signupUrl,
      workerSignupUrl,
      expiresAtMillis,
    };
  });

  // 4) Hosted Meta Embedded Signup Portal (GET HTML)
  exports.whatsappEmbeddedSignupPage = onRequest({ region: REGION }, async (req, res) => {
    if (req.method !== "GET") {
      res.status(405).send("Method not allowed");
      return;
    }

    const sessionNonce = String(req.query?.session || "").trim();
    const cfg = await loadConfig();

    let sessionValid = false;
    if (/^[a-f0-9]{48}$/.test(sessionNonce)) {
      const sSnap = await db.collection("whatsapp_signup_sessions").doc(sessionNonce).get().catch(() => null);
      if (sSnap && sSnap.exists) {
        const sData = sSnap.data() || {};
        sessionValid = !sData.used && Date.now() <= (sData.expiresAtMillis || 0);
      }
    }

    res.setHeader("Content-Type", "text/html; charset=utf-8");
    res.setHeader("Cache-Control", "no-store");

    const appIdEsc = escapeHtml(cfg.metaAppId);
    const configIdEsc = escapeHtml(cfg.metaConfigId);
    const completeUrlEsc = escapeHtml(`${FUNCTIONS_BASE_URL}/completeWhatsappEmbeddedSignup`);
    const nonceEsc = escapeHtml(sessionNonce);

    const html = `<!DOCTYPE html>
<html lang="ar" dir="rtl">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>الفيومي ترانسبورت — ربط WhatsApp Coexistence</title>
  <style>
    body { font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; background: #F8FAFC; color: #0F172A; margin: 0; padding: 20px; }
    .card { max-width: 520px; margin: 0 auto; background: #FFFFFF; border: 1px solid #E2E8F0; border-radius: 20px; padding: 22px; box-shadow: 0 8px 24px rgba(15, 23, 42, 0.06); }
    .badge { display: inline-block; background: #DBEAFE; color: #1D4ED8; font-weight: 700; font-size: 12px; padding: 6px 12px; border-radius: 999px; margin-bottom: 12px; }
    h1 { font-size: 20px; margin: 0 0 8px 0; }
    p { font-size: 14px; color: #475569; line-height: 1.6; margin: 0 0 14px 0; }
    .shield { background: #ECFDF5; border: 1px solid #A7F3D0; color: #065F46; border-radius: 14px; padding: 12px; font-size: 13px; margin-bottom: 16px; }
    .warn { background: #FEF2F2; border: 1px solid #FECACA; color: #991B1B; border-radius: 14px; padding: 12px; font-size: 13px; margin-bottom: 16px; }
    button { width: 100%; border: 0; border-radius: 14px; padding: 14px 18px; font-size: 15px; font-weight: 700; cursor: pointer; background: #1D4ED8; color: #FFF; }
    button:disabled { background: #94A3B8; cursor: not-allowed; }
    .secondary { display: block; text-align: center; margin-top: 12px; padding: 12px; border-radius: 14px; background: #EFF6FF; color: #1D4ED8; text-decoration: none; font-weight: 700; }
    pre { direction: ltr; text-align: left; background: #0F172A; color: #E2E8F0; border-radius: 12px; padding: 12px; font-size: 12px; overflow-x: auto; white-space: pre-wrap; }
  </style>
</head>
<body>
  <div class="card">
    <span class="badge">Al Fayoumi • Meta Embedded Signup v2</span>
    <h1>ربط رقم WhatsApp Business بوضع Coexistence</h1>
    <p>تتيح هذه الخطوة ربط رقم شركة الفيومي بـ WhatsApp Cloud API مع استمرار تشغيل نفس الرقم بالكامل على تطبيق WhatsApp Business في الموبايل.</p>

    <div class="shield">
      <strong>قفل عدم نقل الرقم مفعّل:</strong><br/>
      سيتم تشغيل <code>featureType: "whatsapp_business_app_onboarding"</code> (<code>sessionInfoVersion: "3"</code>).
      لن يتم مسح محادثات الموبايل أو فصل التطبيق.
    </div>

    ${!sessionValid ? `<div class="warn">انتهت صلاحية جلسة الربط أو أنها غير صالحة. يرجى العودة لتطبيق الفيومي والضغط على "بدء Meta Embedded Signup" من لوحة الإدارة.</div>` : ""}
    ${(!cfg.metaAppId || !cfg.metaConfigId) ? `<div class="warn">يرجى ضبط META_APP_ID و META_CONFIG_ID أولاً من لوحة الإدارة.</div>` : ""}

    <button id="launchBtn" ${(!sessionValid || !cfg.metaAppId || !cfg.metaConfigId) ? "disabled" : ""}>
      فتح نافذة Meta Embedded Signup (Coexistence)
    </button>

    <a id="returnBtn" class="secondary" href="elfayomy://whatsapp-coexistence?status=pending" style="display:none;">
      العودة إلى تطبيق الفيومي
    </a>

    <pre id="logBox">الحالة: بانتظار بدء الربط...</pre>
  </div>

  <script>
    const META_APP_ID = "${appIdEsc}";
    const META_CONFIG_ID = "${configIdEsc}";
    const SESSION_NONCE = "${nonceEsc}";
    const COMPLETE_URL = "${completeUrlEsc}";
    const logBox = document.getElementById("logBox");
    const launchBtn = document.getElementById("launchBtn");
    const returnBtn = document.getElementById("returnBtn");

    let capturedSignup = { wabaId: "", phoneNumberId: "", businessId: "", finishType: "" };
    let capturedCode = "";
    let submitted = false;

    function log(msg) {
      logBox.textContent = logBox.textContent + "\\n" + msg;
    }

    async function maybeSubmitResult() {
      if (submitted) return;
      if (!capturedCode && !capturedSignup.wabaId) return;
      // Wait slightly for both postMessage and FB.login callback
      setTimeout(async () => {
        if (submitted) return;
        submitted = true;
        log("جاري التحقق من Coexistence وربط WABA بالخادم...");
        try {
          const resp = await fetch(COMPLETE_URL, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({
              sessionNonce: SESSION_NONCE,
              authCode: capturedCode,
              wabaId: capturedSignup.wabaId,
              phoneNumberId: capturedSignup.phoneNumberId,
              businessId: capturedSignup.businessId,
              finishType: capturedSignup.finishType
            })
          });
          const data = await resp.json().catch(() => ({}));
          log("استجابة الخادم: " + JSON.stringify(data, null, 2));
          returnBtn.href = "elfayomy://whatsapp-coexistence?status=" + encodeURIComponent(data.coexistenceStatus || (data.ok ? "linked" : "blocked"));
          returnBtn.style.display = "block";
        } catch (err) {
          submitted = false;
          log("تعذر إرسال النتيجة للخادم: " + err.message);
        }
      }, 650);
    }

    window.addEventListener("message", (event) => {
      if (event.origin !== "https://www.facebook.com" && event.origin !== "https://web.facebook.com") return;
      try {
        const data = typeof event.data === "string" ? JSON.parse(event.data) : event.data;
        if (data && data.type === "WA_EMBEDDED_SIGNUP") {
          log("WA_EMBEDDED_SIGNUP: " + JSON.stringify(data));
          if (data.event === "FINISH" || data.event === "FINISH_WHATSAPP_BUSINESS_APP_ONBOARDING") {
            capturedSignup.wabaId = (data.data && data.data.waba_id) || "";
            capturedSignup.phoneNumberId = (data.data && data.data.phone_number_id) || "";
            capturedSignup.businessId = (data.data && data.data.business_id) || "";
            capturedSignup.finishType = data.event;
            maybeSubmitResult();
          } else if (data.event === "CANCEL") {
            log("تم إلغاء خطوة Embedded Signup من المستخدم.");
          } else if (data.event === "ERROR") {
            log("خطأ Meta Embedded Signup: " + JSON.stringify(data.data || {}));
          }
        }
      } catch (_) {}
    });

    window.fbAsyncInit = function() {
      if (!META_APP_ID) return;
      FB.init({
        appId: META_APP_ID,
        autoLogAppEvents: true,
        xfbml: true,
        version: "v22.0"
      });
      log("تم تحميل Meta SDK بنجاح.");
    };

    (function(d, s, id) {
      var js, fjs = d.getElementsByTagName(s)[0];
      if (d.getElementById(id)) return;
      js = d.createElement(s); js.id = id;
      js.src = "https://connect.facebook.net/en_US/sdk.js";
      fjs.parentNode.insertBefore(js, fjs);
    }(document, "script", "facebook-jssdk"));

    launchBtn.addEventListener("click", () => {
      if (typeof FB === "undefined") {
        log("بانتظار تحميل Meta Facebook SDK...");
        return;
      }
      log("جاري فتح مسار whatsapp_business_app_onboarding...");
      FB.login(
        function(response) {
          if (response && response.authResponse && response.authResponse.code) {
            capturedCode = response.authResponse.code;
            log("تم استلام OAuth Authorization Code من Meta.");
            maybeSubmitResult();
          } else {
            log("لم يكتمل تفويض Meta OAuth.");
          }
        },
        {
          config_id: META_CONFIG_ID,
          response_type: "code",
          override_default_response_type: true,
          extras: {
            setup: {},
            featureType: "whatsapp_business_app_onboarding",
            sessionInfoVersion: "3"
          }
        }
      );
    });
  </script>
</body>
</html>`;
    res.status(200).send(html);
  });

  // 5) Complete Embedded Signup Callback (Non-destructive Coexistence Link + Subscribe + History Sync)
  exports.completeWhatsappEmbeddedSignup = onRequest({ region: REGION }, async (req, res) => {
    res.setHeader("Access-Control-Allow-Origin", "*");
    res.setHeader("Access-Control-Allow-Methods", "POST, OPTIONS");
    res.setHeader("Access-Control-Allow-Headers", "Content-Type");
    if (req.method === "OPTIONS") {
      res.status(204).send("");
      return;
    }
    if (req.method !== "POST") {
      res.status(405).json({ ok: false, message: "طريقة الطلب غير مدعومة." });
      return;
    }

    const { sessionNonce, authCode, wabaId, phoneNumberId, businessId, finishType } = req.body || {};
    if (typeof sessionNonce !== "string" || !/^[a-f0-9]{48}$/.test(sessionNonce)) {
      res.status(401).json({ ok: false, message: "جلسة الربط غير صالحة." });
      return;
    }

    const sessionRef = db.collection("whatsapp_signup_sessions").doc(sessionNonce);
    const sessionSnap = await sessionRef.get();
    if (!sessionSnap.exists) {
      res.status(401).json({ ok: false, message: "انتهت جلسة الربط." });
      return;
    }
    const session = sessionSnap.data() || {};
    if (session.used || Date.now() > (session.expiresAtMillis || 0)) {
      res.status(401).json({ ok: false, message: "انتهت صلاحية الجلسة أو تم استخدامها مسبقاً." });
      return;
    }
    await sessionRef.update({ used: true, completedAtMillis: Date.now() });

    const cfg = await loadConfig();
    let effectiveToken = cfg.accessToken;

    // Exchange OAuth code for token on server only
    if (typeof authCode === "string" && authCode.trim() && cfg.metaAppId && cfg.metaAppSecret) {
      const tokenUrl = `${GRAPH_API_BASE}/oauth/access_token?client_id=${encodeURIComponent(cfg.metaAppId)}&client_secret=${encodeURIComponent(cfg.metaAppSecret)}&code=${encodeURIComponent(authCode.trim())}`;
      const tokenRes = await fetch(tokenUrl);
      const tokenJson = await tokenRes.json().catch(() => ({}));
      if (tokenRes.ok && tokenJson.access_token) {
        effectiveToken = String(tokenJson.access_token);
        await privateConfigRef.set(
          {
            oauthAccessToken: effectiveToken,
            lastTokenExchangeAtMillis: Date.now(),
          },
          { merge: true }
        );
      }
    }

    const cleanWabaId = String(wabaId || cfg.wabaId || "").trim();
    const cleanPhoneId = String(phoneNumberId || cfg.phoneNumberId || "").trim();
    const cleanBizId = String(businessId || "").trim();
    const cleanFinishType = String(finishType || "").trim();

    // STRICT COEXISTENCE CHECK BEFORE SUBSCRIBING OR MARKING ACTIVE
    const diagnostics = await inspectCoexistenceFromGraph({
      wabaId: cleanWabaId,
      phoneNumberId: cleanPhoneId,
      accessToken: effectiveToken,
      finishType: cleanFinishType,
    });

    if (!diagnostics.coexistenceEligible) {
      await updatePublicStatus({
        wabaId: cleanWabaId,
        phoneNumberId: cleanPhoneId,
        businessPortfolioId: cleanBizId,
        lastFinishEventType: cleanFinishType,
        coexistenceStatus: diagnostics.coexistenceStatus || "migration_blocked_safety",
        eligibilityChecked: true,
        eligibilityPassed: false,
        eligibilityReason: diagnostics.migrationBlockedReason || "تم منع نقل الرقم حفاظاً على تطبيق WhatsApp Business.",
        webhookSubscribed: false,
      });
      res.status(412).json({
        ok: false,
        coexistenceStatus: diagnostics.coexistenceStatus,
        migrationLockEnforced: true,
        message: diagnostics.migrationBlockedReason || "تم حظر نقل الرقم لعدم تأكيد وضع Coexistence.",
      });
      return;
    }

    // Subscribe WABA webhooks (non-destructive)
    let webhookSubscribed = diagnostics.webhookSubscribed;
    if (cleanWabaId && effectiveToken) {
      const subRes = await graphRequest(`/${encodeURIComponent(cleanWabaId)}/subscribed_apps`, {
        method: "POST",
        accessToken: effectiveToken,
      });
      if (subRes.ok && subRes.data?.success) {
        webhookSubscribed = true;
      }
    }

    // Trigger SMB App State & History Sync when Coexistence onboarding completed
    let historySyncStatus = "not_requested";
    if (cleanPhoneId && effectiveToken && (cleanFinishType === "FINISH_WHATSAPP_BUSINESS_APP_ONBOARDING" || diagnostics.isOnBizApp)) {
      const [contactsSync, historySync] = await Promise.all([
        graphRequest(`/${encodeURIComponent(cleanPhoneId)}/smb_app_data`, {
          method: "POST",
          accessToken: effectiveToken,
          body: { messaging_product: "whatsapp", sync_type: "smb_app_state_sync" },
        }).catch(() => ({ ok: false })),
        graphRequest(`/${encodeURIComponent(cleanPhoneId)}/smb_app_data`, {
          method: "POST",
          accessToken: effectiveToken,
          body: { messaging_product: "whatsapp", sync_type: "history" },
        }).catch(() => ({ ok: false })),
      ]);
      historySyncStatus = (contactsSync.ok || historySync.ok) ? "sync_requested" : "sync_pending";
    }

    await updatePublicStatus({
      wabaId: cleanWabaId,
      phoneNumberId: cleanPhoneId,
      businessPortfolioId: cleanBizId,
      displayPhoneNumber: diagnostics.displayPhoneNumber,
      verifiedName: diagnostics.verifiedName,
      platformType: diagnostics.platformType,
      isOnBizApp: diagnostics.isOnBizApp,
      codeVerificationStatus: diagnostics.codeVerificationStatus,
      qualityRating: diagnostics.qualityRating,
      accountReviewStatus: diagnostics.accountReviewStatus,
      businessVerificationStatus: diagnostics.businessVerificationStatus,
      lastFinishEventType: cleanFinishType,
      coexistenceStatus: diagnostics.coexistenceStatus,
      eligibilityChecked: true,
      eligibilityPassed: true,
      eligibilityReason: "",
      webhookSubscribed,
      historySyncStatus,
    });

    res.status(200).json({
      ok: true,
      coexistenceStatus: diagnostics.coexistenceStatus,
      wabaId: cleanWabaId,
      phoneNumberId: cleanPhoneId,
      webhookSubscribed,
      historySyncStatus,
      message: "تم ربط WABA و Phone Number ID بنجاح مع الحفاظ على تطبيق WhatsApp Business على الموبايل.",
    });
  });

  // 6) Meta Webhooks Endpoint (Challenge GET + Signed Events POST)
  exports.whatsappWebhook = onRequest({ region: REGION }, async (req, res) => {
    const cfg = await loadConfig();

    if (req.method === "GET") {
      const mode = String(req.query?.["hub.mode"] || "");
      const token = String(req.query?.["hub.verify_token"] || "");
      const challenge = String(req.query?.["hub.challenge"] || "");

      if (!cfg.verifyToken) {
        res.status(503).send("META_VERIFY_TOKEN not configured");
        return;
      }
      if (mode === "subscribe" && timingSafeMatch(token, cfg.verifyToken)) {
        res.status(200).send(challenge);
        return;
      }
      res.status(403).send("Verification failed");
      return;
    }

    if (req.method !== "POST") {
      res.status(405).send("Method not allowed");
      return;
    }

    // Verify X-Hub-Signature-256 HMAC using raw request bytes and META_APP_SECRET
    const signatureHeader = String(req.headers["x-hub-signature-256"] || "");
    if (!cfg.metaAppSecret) {
      res.status(503).json({ ok: false, message: "META_APP_SECRET not configured" });
      return;
    }
    const rawBodyBuffer = Buffer.isBuffer(req.rawBody)
      ? req.rawBody
      : Buffer.from(JSON.stringify(req.body || {}), "utf8");
    const expectedSig =
      "sha256=" + crypto.createHmac("sha256", cfg.metaAppSecret).update(rawBodyBuffer).digest("hex");

    if (!timingSafeMatch(signatureHeader, expectedSig)) {
      res.status(401).json({ ok: false, message: "Invalid webhook signature" });
      return;
    }

    const payload = req.body || {};
    const entries = Array.isArray(payload.entry) ? payload.entry : [];
    const now = Date.now();
    const batch = db.batch();
    let processedCount = 0;

    for (const entry of entries) {
      const wabaId = String(entry?.id || "");
      const changes = Array.isArray(entry?.changes) ? entry.changes : [];
      for (const change of changes) {
        const field = String(change?.field || "unknown");
        const value = change?.value || {};
        processedCount++;

        // 6a) Message delivery & read receipts for OTP messages
        if (field === "messages" && Array.isArray(value.statuses)) {
          for (const st of value.statuses) {
            const wamid = String(st?.id || "");
            const statusValue = String(st?.status || "unknown");
            const firstErr = Array.isArray(st?.errors) && st.errors[0] ? st.errors[0] : null;
            const errorSummary = firstErr
              ? `${firstErr.code || ""}: ${firstErr.title || firstErr.message || ""}`.trim()
              : "";

            if (wamid) {
              const logRef = db.collection("whatsapp_otp_logs").doc(wamid);
              batch.set(
                logRef,
                {
                  wamid,
                  status: statusValue,
                  ...(errorSummary ? { errorSummary } : {}),
                  webhookTimestampSec: Number(st?.timestamp || 0),
                  updatedAtMillis: now,
                },
                { merge: true }
              );
            }

            const eventRef = db.collection("whatsapp_webhook_events").doc();
            batch.set(eventRef, {
              wabaId,
              field: "messages_status",
              eventType: statusValue,
              wamid,
              recipientMasked: maskPhone(normalizeEgyptOrIntlPhoneE164(st?.recipient_id || "") || ""),
              summary: errorSummary || `حالة الرسالة: ${statusValue}`,
              createdAtMillis: now,
            });
          }
        }

        // 6b) Authentication OTP Template Approval updates from Meta
        if (field === "message_template_status_update") {
          const tName = String(value.message_template_name || "");
          const tEvent = String(value.event || "");
          const tReason = String(value.reason || "");
          if (!cfg.templateName || tName === cfg.templateName) {
            batch.set(
              publicConfigRef,
              {
                templateStatus: tEvent || "UPDATED",
                templateRejectionReason: tReason,
                updatedAtMillis: now,
              },
              { merge: true }
            );
          }
          const eventRef = db.collection("whatsapp_webhook_events").doc();
          batch.set(eventRef, {
            wabaId,
            field,
            eventType: tEvent,
            summary: `قالب ${tName}: ${tEvent}${tReason ? ` (${tReason})` : ""}`,
            createdAtMillis: now,
          });
        }

        // 6c) WhatsApp Business App Coexistence Sync & Echoes
        if (field === "smb_app_state_sync" || field === "history" || field === "smb_message_echoes" || field === "account_update") {
          if (field === "smb_app_state_sync" || field === "history") {
            batch.set(
              publicConfigRef,
              {
                historySyncStatus: `webhook_${field}_received`,
                coexistenceStatus: "coexistence_active",
                isOnBizApp: true,
                updatedAtMillis: now,
              },
              { merge: true }
            );
          }
          const eventRef = db.collection("whatsapp_webhook_events").doc();
          batch.set(eventRef, {
            wabaId,
            field,
            eventType: String(value?.event || field),
            summary: `تزامن Coexistence (${field})`,
            createdAtMillis: now,
          });
        }
      }
    }

    batch.set(publicConfigRef, { lastWebhookAtMillis: now, updatedAtMillis: now }, { merge: true });
    await batch.commit().catch((err) => console.error("whatsappWebhook batch error:", err?.message || err));

    res.status(200).json({ ok: true, received: processedCount });
  });

  // 7) Authentication OTP Template Creation & Approval Check
  exports.createWhatsappAuthOtpTemplate = onCall({ region: REGION }, async (request) => {
    await requireAdminCall(request);
    const cfg = await loadConfig();
    if (!cfg.wabaId || !cfg.accessToken) {
      throw new HttpsError("failed-precondition", "يرجى ربط WABA وتوفر Access Token أولاً.");
    }

    const templateName = String(request.data?.templateName || cfg.templateName || DEFAULT_TEMPLATE_NAME)
      .trim()
      .toLowerCase()
      .replace(/[^a-z0-9_]/g, "") || DEFAULT_TEMPLATE_NAME;
    const languageCode = String(request.data?.languageCode || cfg.templateLang || DEFAULT_TEMPLATE_LANG).trim() || DEFAULT_TEMPLATE_LANG;

    const payload = {
      name: templateName,
      language: languageCode,
      category: "AUTHENTICATION",
      components: [
        {
          type: "BODY",
          add_security_recommendation: true,
        },
        {
          type: "FOOTER",
          code_expiration_minutes: 5,
        },
        {
          type: "BUTTONS",
          buttons: [
            {
              type: "OTP",
              otp_type: "COPY_CODE",
              text: languageCode.startsWith("ar") ? "نسخ الرمز" : "Copy Code",
            },
          ],
        },
      ],
    };

    const createRes = await graphRequest(`/${encodeURIComponent(cfg.wabaId)}/message_templates`, {
      method: "POST",
      accessToken: cfg.accessToken,
      body: payload,
    });

    if (createRes.ok) {
      const templateId = String(createRes.data?.id || "");
      const templateStatus = String(createRes.data?.status || "PENDING");
      await updatePublicStatus({
        templateName,
        templateLanguage: languageCode,
        templateId,
        templateStatus,
        templateRejectionReason: "",
      });
      return {
        ok: true,
        templateId,
        templateName,
        templateLanguage: languageCode,
        templateStatus,
        message: "تم إنشاء قالب Authentication OTP وإرساله للمراجعة في Meta.",
      };
    }

    // If template already exists on WABA, fetch its real current status instead of failing
    const lookupRes = await graphRequest(
      `/${encodeURIComponent(cfg.wabaId)}/message_templates?name=${encodeURIComponent(templateName)}`,
      { accessToken: cfg.accessToken }
    );
    const existing = Array.isArray(lookupRes.data?.data)
      ? lookupRes.data.data.find((t) => t.language === languageCode) || lookupRes.data.data[0]
      : null;

    if (existing) {
      await updatePublicStatus({
        templateName: existing.name || templateName,
        templateLanguage: existing.language || languageCode,
        templateId: String(existing.id || ""),
        templateStatus: String(existing.status || "PENDING"),
        templateRejectionReason: String(existing.rejected_reason || ""),
      });
      return {
        ok: true,
        templateId: String(existing.id || ""),
        templateName: existing.name || templateName,
        templateLanguage: existing.language || languageCode,
        templateStatus: String(existing.status || "PENDING"),
        message: `القالب موجود بالفعل بحالة: ${existing.status || "PENDING"}`,
      };
    }

    const errMsg = createRes.data?.error?.message || "تعذر إنشاء قالب Authentication OTP في Meta.";
    throw new HttpsError("failed-precondition", errMsg);
  });

  exports.syncWhatsappTemplateStatus = onCall({ region: REGION }, async (request) => {
    await requireAdminCall(request);
    const cfg = await loadConfig();
    if (!cfg.wabaId || !cfg.accessToken) {
      throw new HttpsError("failed-precondition", "يرجى ربط WABA وتوفر Access Token أولاً.");
    }
    const lookupRes = await graphRequest(
      `/${encodeURIComponent(cfg.wabaId)}/message_templates?name=${encodeURIComponent(cfg.templateName)}`,
      { accessToken: cfg.accessToken }
    );
    if (!lookupRes.ok) {
      throw new HttpsError("unavailable", lookupRes.data?.error?.message || "تعذر جلب حالة القالب من Meta.");
    }
    const found = Array.isArray(lookupRes.data?.data)
      ? lookupRes.data.data.find((t) => t.language === cfg.templateLang) || lookupRes.data.data[0]
      : null;
    if (!found) {
      await updatePublicStatus({ templateStatus: "NOT_CREATED" });
      return { ok: true, templateStatus: "NOT_CREATED", message: "لم يتم إنشاء القالب بعد." };
    }
    await updatePublicStatus({
      templateId: String(found.id || ""),
      templateName: found.name || cfg.templateName,
      templateLanguage: found.language || cfg.templateLang,
      templateStatus: String(found.status || "PENDING"),
      templateRejectionReason: String(found.rejected_reason || ""),
    });
    return {
      ok: true,
      templateStatus: String(found.status || "PENDING"),
      templateId: String(found.id || ""),
      message: `حالة القالب الحالية في Meta: ${found.status || "PENDING"}`,
    };
  });

  // Core helper shared by public OTP endpoint and Admin Test OTP callable
  async function dispatchWhatsappOtp({ phoneE164, isTest = false }) {
    const cfg = await loadConfig();
    if (!cfg.phoneNumberId || !cfg.accessToken) {
      return {
        ok: false,
        status: 503,
        code: "WHATSAPP_NOT_READY",
        message: "خدمة WhatsApp Cloud API غير مكتملة الربط بعد (يلزم Phone Number ID و Access Token).",
      };
    }

    if (cfg.pub.coexistenceStatus === "migration_blocked_safety") {
      return {
        ok: false,
        status: 412,
        code: "COEXISTENCE_REQUIRED",
        message: "الربط متوقف مؤقتاً لحماية رقم WhatsApp Business حتى يكتمل تأكيد Coexistence.",
      };
    }

    if (cfg.pub.templateStatus && cfg.pub.templateStatus !== "APPROVED") {
      return {
        ok: false,
        status: 412,
        code: "TEMPLATE_NOT_APPROVED",
        message: `قالب التحقق (${cfg.templateName}) لم يُعتمد من Meta بعد (الحالة: ${cfg.pub.templateStatus}).`,
      };
    }

    const challengeRef = db.collection("whatsapp_otp_challenges").doc(phoneE164);
    const existing = await challengeRef.get();
    const now = Date.now();
    if (existing.exists) {
      const lastSentAt = existing.data()?.lastSentAt || 0;
      if (now - lastSentAt < 60_000) {
        const waitSec = Math.ceil((60_000 - (now - lastSentAt)) / 1000);
        return {
          ok: false,
          status: 429,
          code: "RATE_LIMITED",
          message: `يرجى الانتظار ${waitSec} ثانية قبل إعادة إرسال رمز واتساب.`,
        };
      }
    }

    const otpCode = String(crypto.randomInt(100000, 1000000));
    const salt = crypto.randomBytes(16).toString("hex");
    const codeHash = crypto.createHash("sha256").update(`${salt}:${phoneE164}:${otpCode}`).digest("hex");
    const recipientDigits = phoneE164.replace(/^\+/, "");

    const waPayload = {
      messaging_product: "whatsapp",
      recipient_type: "individual",
      to: recipientDigits,
      type: "template",
      template: {
        name: cfg.templateName,
        language: { code: cfg.templateLang },
        components: [
          {
            type: "body",
            parameters: [{ type: "text", text: otpCode }],
          },
          {
            type: "button",
            sub_type: "url",
            index: "0",
            parameters: [{ type: "text", text: otpCode }],
          },
        ],
      },
    };

    const waRes = await graphRequest(`/${encodeURIComponent(cfg.phoneNumberId)}/messages`, {
      method: "POST",
      accessToken: cfg.accessToken,
      body: waPayload,
    });

    if (!waRes.ok) {
      const errMsg = waRes.data?.error?.message || "تعذر إرسال رسالة واتساب عبر Cloud API.";
      return {
        ok: false,
        status: 502,
        code: "META_SEND_FAILED",
        message: errMsg,
      };
    }

    const wamid = String(waRes.data?.messages?.[0]?.id || `wa_${now}`);
    await Promise.all([
      challengeRef.set({
        salt,
        codeHash,
        wamid,
        expiresAt: now + 5 * 60_000,
        lastSentAt: now,
        attempts: 0,
      }),
      db.collection("whatsapp_otp_logs").doc(wamid).set({
        wamid,
        maskedPhone: maskPhone(phoneE164),
        templateName: cfg.templateName,
        status: "accepted",
        channel: isTest ? "whatsapp_admin_test" : "whatsapp_cloud_api",
        createdAtMillis: now,
        updatedAtMillis: now,
      }),
    ]);

    return {
      ok: true,
      status: 200,
      channel: "whatsapp",
      messageId: wamid,
      message: "تم إرسال رمز التحقق إلى حساب واتساب الخاص بك.",
    };
  }

  // 8) Send & Verify WhatsApp Cloud API OTP (Passenger & Driver login)
  exports.sendWhatsappOtp = onRequest({ region: REGION }, async (req, res) => {
    if (req.method !== "POST") {
      res.status(405).json({ ok: false, message: "طريقة الطلب غير مدعومة." });
      return;
    }
    const phoneE164 = normalizeEgyptE164Only(req.body?.phoneE164 || req.body?.phone);
    if (!phoneE164) {
      res.status(400).json({ ok: false, message: "يرجى إدخال رقم موبايل مصري صحيح." });
      return;
    }

    try {
      const result = await dispatchWhatsappOtp({ phoneE164, isTest: false });
      res.status(result.status).json(result);
    } catch (err) {
      console.error("sendWhatsappOtp error:", err?.message || err);
      res.status(500).json({ ok: false, message: "حدث خطأ أثناء إرسال رمز واتساب." });
    }
  });

  exports.sendWhatsappTestOtp = onCall({ region: REGION }, async (request) => {
    await requireAdminCall(request);
    const phoneE164 = normalizeEgyptOrIntlPhoneE164(request.data?.phoneE164 || request.data?.phone);
    if (!phoneE164) {
      throw new HttpsError("invalid-argument", "أدخل رقم هاتف صالحاً لإرسال رسالة التجربة.");
    }
    const result = await dispatchWhatsappOtp({ phoneE164, isTest: true });
    if (!result.ok) {
      throw new HttpsError("failed-precondition", result.message);
    }
    return result;
  });

  exports.verifyWhatsappOtp = onRequest({ region: REGION }, async (req, res) => {
    if (req.method !== "POST") {
      res.status(405).json({ ok: false, message: "طريقة الطلب غير مدعومة." });
      return;
    }
    const phoneE164 = normalizeEgyptE164Only(req.body?.phoneE164 || req.body?.phone);
    const code = String(req.body?.code || "").trim();
    if (!phoneE164 || !/^\d{6}$/.test(code)) {
      res.status(400).json({ ok: false, message: "رقم الهاتف أو رمز التأكيد غير صالح." });
      return;
    }

    const challengeRef = db.collection("whatsapp_otp_challenges").doc(phoneE164);
    const snap = await challengeRef.get();
    if (!snap.exists) {
      res.status(400).json({ ok: false, message: "يرجى طلب رمز تحقق جديد عبر واتساب أولاً." });
      return;
    }
    const data = snap.data() || {};
    if ((data.attempts || 0) >= 5) {
      res.status(429).json({ ok: false, message: "تم استنفاد محاولات التحقق. اطلب رمزاً جديداً." });
      return;
    }
    if (Date.now() > (data.expiresAt || 0)) {
      res.status(401).json({ ok: false, message: "انتهت صلاحية رمز التحقق، اطلب رمزاً جديداً." });
      return;
    }

    const expectedHash = crypto
      .createHash("sha256")
      .update(`${data.salt || ""}:${phoneE164}:${code}`)
      .digest("hex");

    if (!timingSafeMatch(expectedHash, data.codeHash)) {
      await challengeRef.update({ attempts: admin.firestore.FieldValue.increment(1) });
      res.status(401).json({ ok: false, message: "رمز التحقق غير صحيح." });
      return;
    }

    await challengeRef.delete();
    if (data.wamid) {
      await db.collection("whatsapp_otp_logs").doc(String(data.wamid)).set(
        {
          verifiedAtMillis: Date.now(),
          updatedAtMillis: Date.now(),
        },
        { merge: true }
      ).catch(() => {});
    }

    try {
      let userRecord;
      try {
        userRecord = await admin.auth().getUserByPhoneNumber(phoneE164);
      } catch {
        userRecord = await admin.auth().createUser({ phoneNumber: phoneE164 });
      }
      const customToken = await admin.auth().createCustomToken(userRecord.uid, {
        phone_number: phoneE164,
        otp_channel: "whatsapp",
      });
      res.status(200).json({ ok: true, channel: "whatsapp", customToken });
    } catch (err) {
      console.error("verifyWhatsappOtp auth error:", err?.message || err);
      res.status(500).json({ ok: false, message: "تعذر إنشاء جلسة الدخول بعد التحقق." });
    }
  });
};
