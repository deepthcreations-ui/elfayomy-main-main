const { onRequest } = require("firebase-functions/v2/https");
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { onDocumentCreated, onDocumentUpdated } = require("firebase-functions/v2/firestore");
const admin = require("firebase-admin");

admin.initializeApp();
const db = admin.firestore();

/**
 * Normalizes Egyptian mobile numbers to E.164 (+201XXXXXXXXX) and common legacy variants.
 */
function normalizeEgyptianPhoneVariants(rawPhone) {
  if (!rawPhone || typeof rawPhone !== "string") return [];
  const digits = rawPhone.replace(/\D/g, "");
  let localTen = null;
  if (digits.startsWith("20") && digits.length === 12) {
    localTen = digits.slice(2);
  } else if (digits.startsWith("0") && digits.length === 11) {
    localTen = digits.slice(1);
  } else if (digits.length === 10) {
    localTen = digits;
  }
  if (!localTen || !/^(10|11|12|15)\d{8}$/.test(localTen)) {
    return [];
  }
  return [`+20${localTen}`, `0${localTen}`, `20${localTen}`, localTen];
}

function maskPhone(e164) {
  if (!e164 || e164.length < 6) return "***";
  return `${e164.slice(0, 5)}****${e164.slice(-2)}`;
}

async function writeLinkAuditLog({ uid, maskedPhone, driverId = null, outcome, reason = null }) {
  try {
    await db.collection("driver_link_audit_logs").add({
      uid,
      maskedPhone,
      driverId,
      outcome,
      reason,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });
  } catch (err) {
    console.error("Failed to write driver_link_audit_logs", err?.message || err);
  }
}

/**
 * Trusted HTTPS endpoint to verify and link an existing approved driver record
 * to the currently signed-in Firebase Phone Auth UID without exposing phone queries to clients.
 */
exports.linkExistingDriver = onRequest({ region: "europe-west1" }, async (req, res) => {
  if (req.method !== "POST") {
    res.status(405).json({ ok: false, code: "METHOD_NOT_ALLOWED", message: "طريقة الطلب غير مدعومة." });
    return;
  }

  const authHeader = req.headers.authorization || "";
  const idToken = authHeader.startsWith("Bearer ") ? authHeader.slice(7).trim() : "";
  if (!idToken) {
    res.status(401).json({ ok: false, code: "UNAUTHENTICATED", message: "يرجى التحقق من رقم الهاتف أولاً." });
    return;
  }

  let decoded;
  try {
    decoded = await admin.auth().verifyIdToken(idToken, true);
  } catch (err) {
    res.status(401).json({ ok: false, code: "INVALID_TOKEN", message: "انتهت جلسة التحقق، يرجى إعادة تسجيل الدخول." });
    return;
  }

  const uid = decoded.uid;
  const verifiedPhone = decoded.phone_number;
  const verifiedEmail = decoded.email_verified === true && typeof decoded.email === "string"
    ? decoded.email.trim().toLowerCase()
    : "";
  if (!verifiedPhone && !verifiedEmail) {
    res.status(403).json({
      ok: false,
      code: "AUTH_NOT_VERIFIED",
      message: "يجب إثبات ملكية رقم الهاتف أو البريد الإلكتروني أولاً.",
    });
    return;
  }

  const variants = verifiedPhone ? normalizeEgyptianPhoneVariants(verifiedPhone) : [];
  const maskedPhone = verifiedPhone ? maskPhone(verifiedPhone) : (verifiedEmail || "email");
  if (verifiedPhone && variants.length === 0 && !verifiedEmail) {
    await writeLinkAuditLog({ uid, maskedPhone, outcome: "rejected", reason: "invalid_phone_format" });
    res.status(400).json({
      ok: false,
      code: "INVALID_PHONE",
      message: "تعذر التحقق من صيغة رقم الهاتف.",
    });
    return;
  }

  const requestedName = typeof req.body?.confirmName === "string" ? req.body.confirmName.trim() : "";

  try {
    // Query drivers collection securely on the server by phone variants or verified email
    const matchedDocsMap = new Map();
    if (variants.length > 0) {
      const snap = await db.collection("drivers").where("phoneNumber", "in", variants).get();
      snap.docs.forEach((d) => matchedDocsMap.set(d.id, d));
    }
    if (matchedDocsMap.size === 0 && verifiedEmail) {
      const emailSnap = await db.collection("drivers").where("email", "==", verifiedEmail).get();
      emailSnap.docs.forEach((d) => matchedDocsMap.set(d.id, d));
    }

    if (matchedDocsMap.size === 0) {
      await writeLinkAuditLog({ uid, maskedPhone, outcome: "not_found", reason: "no_driver_match" });
      // Generic message: never reveal whether the phone/email is registered
      res.status(404).json({
        ok: false,
        code: "GENERIC_DENIED",
        message: "تعذر مطابقة بيانات السائق. تأكد من الرقم أو البريد المسجل أو تواصل مع الإدارة للمراجعة.",
      });
      return;
    }

    if (matchedDocsMap.size > 1) {
      await writeLinkAuditLog({
        uid,
        maskedPhone,
        outcome: "duplicate_conflict",
        reason: `multiple_matches_${matchedDocsMap.size}`,
      });
      res.status(409).json({
        ok: false,
        code: "DUPLICATE_REVIEW",
        message: "تعذر إتمام الدخول تلقائياً لوجود تعارض في السجلات، يرجى مراجعة الإدارة.",
      });
      return;
    }

    const driverDoc = Array.from(matchedDocsMap.values())[0];
    const driverData = driverDoc.data() || {};

    // Prevent linking two different Auth accounts to the same driver record
    if (driverData.userId && driverData.userId !== uid) {
      await writeLinkAuditLog({
        uid,
        maskedPhone,
        driverId: driverDoc.id,
        outcome: "account_conflict",
        reason: "already_linked_to_another_uid",
      });
      res.status(409).json({
        ok: false,
        code: "ACCOUNT_CONFLICT",
        message: "هذا السجل مرتبط بحساب آخر. يرجى التواصل مع الإدارة للمراجعة.",
      });
      return;
    }

    // Check approval / active status
    if (driverData.verificationStatus !== "approved") {
      await writeLinkAuditLog({
        uid,
        maskedPhone,
        driverId: driverDoc.id,
        outcome: "not_approved",
        reason: String(driverData.verificationStatus || "unknown"),
      });
      res.status(403).json({
        ok: false,
        code: "NOT_APPROVED",
        message: "حساب السائق غير معتمد أو موقوف حالياً. يرجى مراجعة الإدارة.",
      });
      return;
    }

    // Optional name confirmation check (only when user provided a confirmation name)
    if (requestedName.length > 0 && driverData.fullName) {
      const norm = (s) => String(s).replace(/\s+/g, " ").trim().toLowerCase();
      const targetName = norm(driverData.fullName);
      const inputName = norm(requestedName);
      if (!targetName.includes(inputName) && !inputName.includes(targetName)) {
        await writeLinkAuditLog({
          uid,
          maskedPhone,
          driverId: driverDoc.id,
          outcome: "name_mismatch",
          reason: "confirmation_name_mismatch",
        });
        res.status(403).json({
          ok: false,
          code: "GENERIC_DENIED",
          message: "تعذر مطابقة بيانات السائق. تأكد من الاسم والرقم أو تواصل مع الإدارة.",
        });
        return;
      }
    }

    // Atomically link UID to existing driver record without duplicating or altering historical rides
    await db.runTransaction(async (tx) => {
      const freshSnap = await tx.get(driverDoc.ref);
      const fresh = freshSnap.data() || {};
      if (fresh.userId && fresh.userId !== uid) {
        throw new Error("CONCURRENT_LINK_CONFLICT");
      }
      tx.update(driverDoc.ref, {
        userId: uid,
        ...(verifiedEmail && !fresh.email ? { email: verifiedEmail } : {}),
        updatedAt: Date.now(),
      });

      const appRef = db.collection("users").doc(uid).collection("driverApplications").doc("current");
      tx.set(
        appRef,
        {
          userId: uid,
          fullName: fresh.fullName || "",
          phoneNumber: fresh.phoneNumber || verifiedPhone || "",
          ...(verifiedEmail || fresh.email ? { email: verifiedEmail || fresh.email } : {}),
          vehicleModel: fresh.vehicleModel || "",
          vehicleColor: fresh.vehicleColor || "أزرق",
          plateNumber: fresh.plateNumber || "",
          carNumber: fresh.carNumber || "",
          linkedDriverId: driverDoc.id,
          status: "approved",
          updatedAt: admin.firestore.FieldValue.serverTimestamp(),
        },
        { merge: true }
      );
    });

    // Grant driver custom claims while preserving existing admin claims
    const userRecord = await admin.auth().getUser(uid);
    const existingClaims = userRecord.customClaims || {};
    await admin.auth().setCustomUserClaims(uid, {
      ...existingClaims,
      driver: true,
      role: existingClaims.role === "admin" ? "admin" : "driver",
      driverId: driverDoc.id,
    });

    await writeLinkAuditLog({
      uid,
      maskedPhone,
      driverId: driverDoc.id,
      outcome: "linked",
    });

    res.status(200).json({
      ok: true,
      driverId: driverDoc.id,
      fullName: driverData.fullName || "",
      carNumber: driverData.carNumber || "",
      plateNumber: driverData.plateNumber || "",
    });
  } catch (err) {
    console.error("linkExistingDriver error:", err?.message || err);
    await writeLinkAuditLog({
      uid,
      maskedPhone,
      outcome: "error",
      reason: String(err?.message || "internal_error").slice(0, 80),
    });
    res.status(500).json({
      ok: false,
      code: "INTERNAL_ERROR",
      message: "حدث خطأ مؤقت أثناء ربط حساب السائق. حاول مجدداً.",
    });
  }
});

// ===== Twilio OTP Verification (Server-Side Only) =====
const crypto = require("crypto");

function normalizeEgyptE164(rawPhone) {
  const digits = String(rawPhone || "").replace(/\D/g, "");
  let localTen = null;
  if (digits.startsWith("20") && digits.length === 12) localTen = digits.slice(2);
  else if (digits.startsWith("0") && digits.length === 11) localTen = digits.slice(1);
  else if (digits.length === 10) localTen = digits;
  if (!localTen || !/^(10|11|12|15)\d{8}$/.test(localTen)) return null;
  return `+20${localTen}`;
}

function getTwilioConfig() {
  const accountSid = process.env.TWILIO_ACCOUNT_SID || "AC1fdf00c1d069e6141995e72faac06f4b";
  const apiKeySid = process.env.TWILIO_API_KEY_SID || "SK546bcfafbd2101271f8396d30b2ed8cb";
  const apiKeySecret = process.env.TWILIO_API_KEY_SECRET || process.env.TWILIO_AUTH_TOKEN || "";
  const verifyServiceSid = process.env.TWILIO_VERIFY_SERVICE_SID || "";
  const fromNumber = process.env.TWILIO_FROM_NUMBER || "";
  return { accountSid, apiKeySid, apiKeySecret, verifyServiceSid, fromNumber };
}

exports.sendTwilioOtp = onRequest({ region: "europe-west1" }, async (req, res) => {
  if (req.method !== "POST") {
    res.status(405).json({ ok: false, message: "طريقة الطلب غير مدعومة." });
    return;
  }
  const phoneE164 = normalizeEgyptE164(req.body?.phoneE164 || req.body?.phone);
  if (!phoneE164) {
    res.status(400).json({ ok: false, message: "يرجى إدخال رقم موبايل مصري صحيح." });
    return;
  }

  const { accountSid, apiKeySid, apiKeySecret, verifyServiceSid, fromNumber } = getTwilioConfig();
  if (!apiKeySecret) {
    res.status(503).json({
      ok: false,
      message: "مفتاح Twilio السري (TWILIO_API_KEY_SECRET) غير مضاف على الخادم بعد.",
    });
    return;
  }

  // Rate limit: 60s cooldown per phone
  const limitRef = db.collection("twilio_otp_challenges").doc(phoneE164);
  const existing = await limitRef.get();
  const now = Date.now();
  if (existing.exists) {
    const lastSentAt = existing.data()?.lastSentAt || 0;
    if (now - lastSentAt < 60_000) {
      const waitSec = Math.ceil((60_000 - (now - lastSentAt)) / 1000);
      res.status(429).json({ ok: false, message: `يرجى الانتظار ${waitSec} ثانية قبل إعادة الإرسال.` });
      return;
    }
  }

  const authHeader = "Basic " + Buffer.from(`${apiKeySid}:${apiKeySecret}`).toString("base64");

  try {
    if (verifyServiceSid) {
      const params = new URLSearchParams({ To: phoneE164, Channel: "sms", Locale: "ar" });
      const twRes = await fetch(`https://verify.twilio.com/v2/Services/${verifyServiceSid}/Verifications`, {
        method: "POST",
        headers: { Authorization: authHeader, "Content-Type": "application/x-www-form-urlencoded" },
        body: params.toString(),
      });
      const twJson = await twRes.json();
      if (!twRes.ok) {
        res.status(502).json({ ok: false, message: twJson?.message || "تعذر إرسال رمز التحقق عبر Twilio Verify." });
        return;
      }
      await limitRef.set({ mode: "verify", lastSentAt: now, attempts: 0 }, { merge: true });
    } else {
      if (!fromNumber) {
        res.status(503).json({
          ok: false,
          message: "يرجى ضبط TWILIO_VERIFY_SERVICE_SID أو TWILIO_FROM_NUMBER على الخادم.",
        });
        return;
      }
      const otpCode = String(crypto.randomInt(100000, 999999));
      const codeHash = crypto.createHash("sha256").update(`${phoneE164}:${otpCode}`).digest("hex");
      const messageBody = `كود التحقق الخاص بك في الفيومي ترانسبورت (Fayoumi Transport) هو: ${otpCode}. صالح لمدة 5 دقائق.`;

      const params = new URLSearchParams({ To: phoneE164, From: fromNumber, Body: messageBody });
      const twRes = await fetch(`https://api.twilio.com/2010-04-01/Accounts/${accountSid}/Messages.json`, {
        method: "POST",
        headers: { Authorization: authHeader, "Content-Type": "application/x-www-form-urlencoded" },
        body: params.toString(),
      });
      const twJson = await twRes.json();
      if (!twRes.ok) {
        res.status(502).json({ ok: false, message: twJson?.message || "تعذر إرسال رسالة SMS عبر Twilio." });
        return;
      }
      await limitRef.set({
        mode: "sms",
        codeHash,
        expiresAt: now + 5 * 60_000,
        lastSentAt: now,
        attempts: 0,
      });
    }

    res.status(200).json({ ok: true, message: "تم إرسال رمز التحقق إلى هاتفك." });
  } catch (err) {
    console.error("sendTwilioOtp error:", err?.message || err);
    res.status(500).json({ ok: false, message: "حدث خطأ أثناء إرسال رمز التحقق." });
  }
});

exports.verifyTwilioOtp = onRequest({ region: "europe-west1" }, async (req, res) => {
  if (req.method !== "POST") {
    res.status(405).json({ ok: false, message: "طريقة الطلب غير مدعومة." });
    return;
  }
  const phoneE164 = normalizeEgyptE164(req.body?.phoneE164 || req.body?.phone);
  const code = String(req.body?.code || "").trim();
  if (!phoneE164 || !/^\d{6}$/.test(code)) {
    res.status(400).json({ ok: false, message: "رقم الهاتف أو رمز التأكيد غير صالح." });
    return;
  }

  const { apiKeySid, apiKeySecret, verifyServiceSid } = getTwilioConfig();
  const limitRef = db.collection("twilio_otp_challenges").doc(phoneE164);
  const snap = await limitRef.get();
  if (!snap.exists) {
    res.status(400).json({ ok: false, message: "يرجى طلب رمز تحقق جديد أولاً." });
    return;
  }
  const data = snap.data() || {};
  if ((data.attempts || 0) >= 5) {
    res.status(429).json({ ok: false, message: "تم استنفاد محاولات التحقق. اطلب رمزاً جديداً." });
    return;
  }

  try {
    if (data.mode === "verify" && verifyServiceSid) {
      const authHeader = "Basic " + Buffer.from(`${apiKeySid}:${apiKeySecret}`).toString("base64");
      const params = new URLSearchParams({ To: phoneE164, Code: code });
      const twRes = await fetch(`https://verify.twilio.com/v2/Services/${verifyServiceSid}/VerificationCheck`, {
        method: "POST",
        headers: { Authorization: authHeader, "Content-Type": "application/x-www-form-urlencoded" },
        body: params.toString(),
      });
      const twJson = await twRes.json();
      if (!twRes.ok || twJson?.status !== "approved") {
        await limitRef.update({ attempts: admin.firestore.FieldValue.increment(1) });
        res.status(401).json({ ok: false, message: "رمز التحقق غير صحيح أو منتهي الصلاحية." });
        return;
      }
    } else {
      if (Date.now() > (data.expiresAt || 0)) {
        res.status(401).json({ ok: false, message: "انتهت صلاحية رمز التحقق، اطلب رمزاً جديداً." });
        return;
      }
      const expectedHash = crypto.createHash("sha256").update(`${phoneE164}:${code}`).digest("hex");
      if (expectedHash !== data.codeHash) {
        await limitRef.update({ attempts: admin.firestore.FieldValue.increment(1) });
        res.status(401).json({ ok: false, message: "رمز التحقق غير صحيح." });
        return;
      }
    }

    await limitRef.delete();

    // Sign into existing Firebase Auth user for this phone or create one
    let userRecord;
    try {
      userRecord = await admin.auth().getUserByPhoneNumber(phoneE164);
    } catch {
      userRecord = await admin.auth().createUser({ phoneNumber: phoneE164 });
    }
    const customToken = await admin.auth().createCustomToken(userRecord.uid, {
      phone_number: phoneE164,
    });
    res.status(200).json({ ok: true, customToken });
  } catch (err) {
    console.error("verifyTwilioOtp error:", err?.message || err);
    res.status(500).json({ ok: false, message: "تعذر التحقق من الرمز حالياً." });
  }
});

const VEHICLE_PHOTO_FIELDS = ["frontPhotoUrl", "rearPhotoUrl", "leftPhotoUrl", "rightPhotoUrl", "interiorPhotoUrl"];
const ACTIVE_RIDE_STATUSES = new Set(["assigned", "arrived", "in_progress"]);
const CORRIDOR_MIN_LAT = 29.930;
const CORRIDOR_MAX_LAT = 30.015;
const CORRIDOR_MIN_LNG = 30.930;
const CORRIDOR_MAX_LNG = 31.080;

const FARE_ZONES = [
  ["gate_1", 29.9682, 31.0575, "regular", true],
  ["gate_2", 29.9718, 31.0468, "regular", true],
  ["gate_3", 29.9727, 31.0365, "regular", true],
  ["gate_4", 29.9735, 31.0285, "regular", true],
  ["dream_park", 29.9671, 31.0597, "regular", true],
  ["hilton_pyramids_golf", 29.9615, 31.0452, "regular", true],
  ["dream_hospital", 29.9721, 31.0380, "regular", true],
  ["northern_center", 29.9712, 31.0422, "regular", true],
  ["western_center", 29.9688, 31.0320, "special", true],
  ["emerald_market", 29.9702, 31.0345, "regular", true],
  ["zone_nc", 29.9635, 31.0315, "special", true],
  ["zone_zero", 29.9652, 31.0340, "special", true],
  ["flower_2", 29.9648, 31.0398, "special", true],
  ["flower_3", 29.9612, 31.0418, "flower3", true],
  ["schools_hub", 29.9665, 31.0472, "regular", true],
  ["nursery_mashtal", 29.9692, 31.0502, "regular", true],
  ["golf_villas", 29.9668, 31.0432, "regular", true],
  ["northern_villas", 29.9722, 31.0410, "regular", true],
  ["north_golf", 29.9704, 31.0385, "regular", true],
  ["zone_a", 29.9705, 31.0490, "regular", true],
  ["zone_b", 29.9685, 31.0462, "regular", true],
  ["zone_c", 29.9672, 31.0398, "regular", true],
  ["zone_d", 29.9648, 31.0368, "regular", true],
  ["dreamland_club", 29.9690, 31.0440, "regular", true],
  ["mosque", 29.9708, 31.0446, "regular", true],
  ["medical_center", 29.9719, 31.0432, "regular", true],
  ["zone_nd", 29.9598, 31.0355, "special", true],
  ["zone_h", 29.9642, 31.0268, "special", true],
  ["paradise_gate", 29.9632, 31.0538, "special", true],
  ["flags_mall", 29.9736, 31.0391, "near", false],
  ["al_firdous", 29.9752, 31.0380, "near", false],
  ["mall_of_egypt", 29.9717, 31.0171, "mall", false],
];

function haversineKm(lat1, lng1, lat2, lng2) {
  const radians = (degrees) => degrees * Math.PI / 180;
  const dLat = radians(lat2 - lat1);
  const dLng = radians(lng2 - lng1);
  const a = Math.sin(dLat / 2) ** 2 + Math.cos(radians(lat1)) * Math.cos(radians(lat2)) * Math.sin(dLng / 2) ** 2;
  return 6371 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
}

function nearestFareZone(lat, lng) {
  return FARE_ZONES.map((zone) => ({ zone, distance: haversineKm(lat, lng, zone[1], zone[2]) }))
    .sort((a, b) => a.distance - b.distance)[0]?.zone;
}

function officialFare(pickup, destination, mode) {
  const ids = new Set([pickup[0], destination[0]]);
  const zones = [pickup, destination];
  if (mode === "shared") {
    if (zones.some((zone) => zone[4] === false && zone[3] === "mall")) return 25;
    if (zones.some((zone) => zone[4] === false && zone[3] === "near")) return 20;
    return 10;
  }
  if (zones.some((zone) => zone[3] === "mall")) return 75;
  if (zones.some((zone) => zone[3] === "near")) return 50;
  if (ids.has("gate_3")) {
    if (ids.has("emerald_market")) return 20;
    if (ids.has("flower_3")) return 55;
    return 35;
  }
  if (ids.has("gate_2")) {
    if (ids.has("golf_villas")) return 30;
    if (ids.has("flower_3")) return 60;
    if (["western_center", "emerald_market", "zone_nc", "zone_zero", "flower_2"].some((id) => ids.has(id))) return 40;
    return 35;
  }
  if (zones.some((zone) => zone[3] === "flower3")) return 55;
  if (zones.some((zone) => zone[3] === "special")) return 40;
  return 35;
}

function normalizeVehicleCode(value) {
  return value.replace(/[\s\-_.]/g, "").toLocaleUpperCase("en-US");
}

function vehicleCodeDocumentId(value) {
  return require("crypto").createHash("sha256").update(normalizeVehicleCode(value)).digest("hex");
}

function isFleetAdministrator(request) {
  const token = request.auth?.token || {};
  return token.admin === true || token.role === "admin" ||
    (token.email === "yooooosef.tv@gmail.com" && token.email_verified === true);
}

async function resolveApprovedDriver(uid, token = {}) {
  const claimedId = typeof token.driverId === "string" && token.driverId ? token.driverId : uid;
  const direct = await db.collection("drivers").doc(claimedId).get();
  if (direct.exists) {
    const profile = direct.data();
    if (profile.verificationStatus === "approved" && (claimedId === uid || profile.userId === uid)) {
      return { id: claimedId, ref: direct.ref, profile };
    }
  }
  const app = await db.collection("users").doc(uid).collection("driverApplications").doc("current").get();
  const linkedId = app.data()?.linkedDriverId;
  if (app.data()?.status === "approved" && typeof linkedId === "string" && linkedId) {
    const linked = await db.collection("drivers").doc(linkedId).get();
    if (linked.exists && linked.data()?.verificationStatus === "approved" && linked.data()?.userId === uid) {
      return { id: linkedId, ref: linked.ref, profile: linked.data() };
    }
  }
  throw new HttpsError("permission-denied", "حساب السائق غير معتمد أو غير مرتبط بهذا المستخدم.");
}

async function resolveDriverForVehicle(uid, token = {}) {
  const claimedId = typeof token.driverId === "string" && token.driverId ? token.driverId : uid;
  const direct = await db.collection("drivers").doc(claimedId).get();
  if (direct.exists) {
    const profile = direct.data();
    if (claimedId === uid || profile.userId === uid || profile.id === claimedId) {
      return { id: claimedId, ref: direct.ref, profile };
    }
  }
  const appRef = db.collection("users").doc(uid).collection("driverApplications").doc("current");
  const appSnap = await appRef.get();
  const appData = appSnap.exists ? appSnap.data() : {};
  const linkedId = appData.linkedDriverId || claimedId;
  const driverRef = db.collection("drivers").doc(linkedId);
  const driverSnap = await driverRef.get();
  if (driverSnap.exists) {
    return { id: linkedId, ref: driverRef, profile: driverSnap.data() };
  } else {
    const newDriverData = {
      id: linkedId,
      userId: uid,
      fullName: appData.fullName || "سائق الفيومي",
      phoneNumber: appData.phoneNumber || "",
      company: "elfayomy",
      carNumber: appData.carNumber || "",
      plateNumber: appData.plateNumber || "",
      status: "offline",
      lat: 30.0444,
      lng: 31.2357,
      heading: 0,
      shiftId: "shift_06",
      verificationStatus: appData.status || "pending",
      updatedAt: Date.now()
    };
    await driverRef.set(newDriverData, { merge: true });
    return { id: linkedId, ref: driverRef, profile: newDriverData };
  }
}

async function syncPublicDriverVehicle(driverId) {
  const profileRef = db.collection("drivers").doc(driverId);
  const profileSnapshot = await profileRef.get();
  if (!profileSnapshot.exists || profileSnapshot.data()?.verificationStatus !== "approved") return;
  const profile = profileSnapshot.data();
  const publicRef = db.collection("public_drivers").doc(driverId);
  const publicSnapshot = await publicRef.get();
  if (!publicSnapshot.exists) return;
  await publicRef.update({
    carNumber: profile.carNumber || "",
    plateNumber: profile.plateNumber || "",
    vehicleModel: profile.vehicleModel || "",
    vehicleColor: profile.vehicleColor || "",
    activeVehicleId: profile.activeVehicleId || null,
    updatedAt: profile.updatedAt || Date.now(),
  });
}

exports.ensureDriverVehicleCatalog = onCall({ region: "europe-west1" }, async (request) => {
  if (!request.auth) throw new HttpsError("unauthenticated", "يجب تسجيل الدخول.");
  const driver = await resolveApprovedDriver(request.auth.uid, request.auth.token);
  const vehicleRef = driver.ref.collection("vehicles").doc("legacy_primary");
  const code = typeof driver.profile.carNumber === "string" ? driver.profile.carNumber.trim() : "";
  const codeRef = code ? db.collection("vehicle_codes").doc(vehicleCodeDocumentId(code)) : null;
  await db.runTransaction(async (tx) => {
    const [vehicleSnapshot, profileSnapshot, codeSnapshot] = await Promise.all([
      tx.get(vehicleRef), tx.get(driver.ref), codeRef ? tx.get(codeRef) : Promise.resolve(null),
    ]);
    if (!vehicleSnapshot.exists) {
      tx.set(vehicleRef, {
        driverId: driver.id,
        driverName: driver.profile.fullName || "",
        driverPhone: driver.profile.phoneNumber || "",
        vehicleModel: driver.profile.vehicleModel || "سوزوكي إسبريسو",
        vehicleColor: driver.profile.vehicleColor || "",
        carNumber: code || `DL-${driver.id.slice(0, 6)}`,
        plateNumber: driver.profile.plateNumber || "",
        frontPhotoUrl: driver.profile.vehicleFrontPhotoUrl || "",
        rearPhotoUrl: driver.profile.vehicleRearPhotoUrl || "",
        leftPhotoUrl: driver.profile.vehicleLeftPhotoUrl || "",
        rightPhotoUrl: driver.profile.vehicleRightPhotoUrl || "",
        interiorPhotoUrl: driver.profile.vehicleInteriorPhotoUrl || "",
        status: "approved",
        isLegacy: true,
        createdAt: admin.firestore.FieldValue.serverTimestamp(),
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      });
    }
    const current = profileSnapshot.data() || {};
    if (!current.activeVehicleId) tx.update(driver.ref, { activeVehicleId: "legacy_primary" });
    if (codeRef && (!codeSnapshot?.exists || codeSnapshot.data()?.vehicleId === "legacy_primary")) {
      tx.set(codeRef, { normalizedCode: normalizeVehicleCode(code), driverId: driver.id, vehicleId: "legacy_primary" });
    }
  });
  await syncPublicDriverVehicle(driver.id);
  return { ok: true };
});

exports.submitDriverVehicle = onCall({ region: "europe-west1" }, async (request) => {
  if (!request.auth) throw new HttpsError("unauthenticated", "يجب تسجيل الدخول.");
  const driver = await resolveDriverForVehicle(request.auth.uid, request.auth.token);
  const input = request.data || {};
  const clean = (value, max) => typeof value === "string" ? value.trim().slice(0, max) : "";
  const vehicleModel = clean(input.vehicleModel, 100);
  const vehicleColor = clean(input.vehicleColor, 40);
  const carNumber = clean(input.carNumber, 24);
  const plateNumber = clean(input.plateNumber, 32);
  if (vehicleModel.length < 2 || !vehicleColor || carNumber.length < 1 || plateNumber.length < 3 ||
      !/^[\p{L}\p{N}\s_-]+$/u.test(carNumber)) {
    throw new HttpsError("invalid-argument", "أكمل نوع السيارة ولونها وكودها ورقم اللوحة بشكل صحيح.");
  }
  const photos = {};
  for (const field of VEHICLE_PHOTO_FIELDS) {
    const url = clean(input[field], 1000);
    let parsed;
    try { parsed = new URL(url); } catch { parsed = null; }
    if (!parsed || parsed.protocol !== "https:" || parsed.hostname !== "res.cloudinary.com" ||
        !parsed.pathname.includes(`/driver_vehicles/${request.auth.uid}/`)) {
      throw new HttpsError("invalid-argument", "صور العربية غير مكتملة أو لم تُرفع من حسابك.");
    }
    photos[field] = url;
  }
  const vehicleCollection = driver.ref.collection("vehicles");
  const existing = await vehicleCollection.get();
  const normalized = normalizeVehicleCode(carNumber);
  const duplicate = existing.docs.find((doc) => normalizeVehicleCode(doc.data().carNumber || "") === normalized &&
    !["rejected", "removed"].includes(doc.data().status) && !doc.data().isLegacy);
  if (duplicate?.data().status === "pending_review") return { vehicleId: duplicate.id, alreadySubmitted: true };
  if (duplicate) {
    throw new HttpsError("already-exists", "كود العربية مسجل بالفعل في طلباتك أو في عربياتك المعتمدة.");
  }
  const vehicleRef = vehicleCollection.doc();
  await vehicleRef.create({
    driverId: driver.id,
    driverName: driver.profile.fullName || "",
    driverPhone: driver.profile.phoneNumber || "",
    vehicleModel, vehicleColor, carNumber, plateNumber, ...photos,
    status: "pending_review", isLegacy: false,
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  return { vehicleId: vehicleRef.id };
});

exports.requestDriverVehicleRemoval = onCall({ region: "europe-west1" }, async (request) => {
  if (!request.auth) throw new HttpsError("unauthenticated", "يجب تسجيل الدخول.");
  const driver = await resolveApprovedDriver(request.auth.uid, request.auth.token);
  const vehicleId = typeof request.data?.vehicleId === "string" ? request.data.vehicleId : "";
  if (!vehicleId) throw new HttpsError("invalid-argument", "العربية المطلوبة غير محددة.");
  const vehicleRef = driver.ref.collection("vehicles").doc(vehicleId);
  await db.runTransaction(async (tx) => {
    const [vehicleSnapshot, profileSnapshot] = await Promise.all([tx.get(vehicleRef), tx.get(driver.ref)]);
    const vehicle = vehicleSnapshot.data() || {};
    const profile = profileSnapshot.data() || {};
    if (!vehicleSnapshot.exists || vehicle.status !== "approved") throw new HttpsError("failed-precondition", "العربية غير معتمدة أو تم إزالتها بالفعل.");
    if (profile.status !== "offline") throw new HttpsError("failed-precondition", "أوقف استقبال الرحلات قبل طلب إزالة العربية.");
    if (profile.activeVehicleId === vehicleId) throw new HttpsError("failed-precondition", "اختر عربية أخرى للعمل قبل طلب إزالة العربية الحالية.");
    tx.update(vehicleRef, { status: "removal_requested", updatedAt: admin.firestore.FieldValue.serverTimestamp() });
  });
  return { ok: true };
});

exports.setActiveDriverVehicle = onCall({ region: "europe-west1" }, async (request) => {
  if (!request.auth) throw new HttpsError("unauthenticated", "يجب تسجيل الدخول.");
  const driver = await resolveApprovedDriver(request.auth.uid, request.auth.token);
  const vehicleId = typeof request.data?.vehicleId === "string" ? request.data.vehicleId : "";
  if (!vehicleId) throw new HttpsError("invalid-argument", "اختر عربية معتمدة.");
  const vehicleRef = driver.ref.collection("vehicles").doc(vehicleId);
  await db.runTransaction(async (tx) => {
    const [vehicleSnapshot, profileSnapshot] = await Promise.all([tx.get(vehicleRef), tx.get(driver.ref)]);
    const vehicle = vehicleSnapshot.data() || {};
    const profile = profileSnapshot.data() || {};
    if (!vehicleSnapshot.exists || vehicle.status !== "approved") throw new HttpsError("failed-precondition", "لا يمكن اختيار عربية قبل اعتمادها.");
    if (profile.status !== "offline") throw new HttpsError("failed-precondition", "اذهب إلى وضع غير متاح قبل تغيير العربية.");
    const rides = await tx.get(db.collectionGroup("rides").where("driverId", "==", driver.id));
    if (rides.docs.some((doc) => ACTIVE_RIDE_STATUSES.has(doc.data().status))) {
      throw new HttpsError("failed-precondition", "أكمل الرحلة الحالية قبل تغيير العربية.");
    }
    tx.update(driver.ref, {
      activeVehicleId: vehicleId,
      carNumber: vehicle.carNumber,
      plateNumber: vehicle.plateNumber,
      vehicleModel: vehicle.vehicleModel,
      vehicleColor: vehicle.vehicleColor,
      updatedAt: Date.now(),
    });
  });
  await syncPublicDriverVehicle(driver.id);
  return { ok: true };
});

exports.reviewDriverVehicle = onCall({ region: "europe-west1" }, async (request) => {
  if (!request.auth || !isFleetAdministrator(request)) throw new HttpsError("permission-denied", "صلاحية مراجعة العربيات للإدارة فقط.");
  const driverId = typeof request.data?.driverId === "string" ? request.data.driverId : "";
  const vehicleId = typeof request.data?.vehicleId === "string" ? request.data.vehicleId : "";
  const approve = request.data?.approve === true;
  const reason = typeof request.data?.reason === "string" ? request.data.reason.trim().slice(0, 250) : "";
  if (!driverId || !vehicleId) throw new HttpsError("invalid-argument", "بيانات طلب العربية غير مكتملة.");
  const driverRef = db.collection("drivers").doc(driverId);
  const vehicleRef = driverRef.collection("vehicles").doc(vehicleId);
  let selectedNewlyApprovedVehicle = false;
  const requestedVehicle = await vehicleRef.get();
  if (approve && requestedVehicle.data()?.status === "pending_review") {
    const existingDriverProfiles = await db.collection("drivers").get();
    const normalizedCode = normalizeVehicleCode(requestedVehicle.data()?.carNumber || "");
    if (existingDriverProfiles.docs.some((doc) => doc.id !== driverId &&
        normalizeVehicleCode(doc.data().carNumber || "") === normalizedCode)) {
      throw new HttpsError("already-exists", "كود العربية مستخدم بالفعل في بيانات عربية أخرى.");
    }
  }
  await db.runTransaction(async (tx) => {
    const [driverSnapshot, vehicleSnapshot] = await Promise.all([tx.get(driverRef), tx.get(vehicleRef)]);
    const profile = driverSnapshot.data() || {};
    const vehicle = vehicleSnapshot.data() || {};
    if (!driverSnapshot.exists || !vehicleSnapshot.exists) throw new HttpsError("not-found", "طلب العربية غير موجود.");
    const codeRef = vehicle.carNumber ? db.collection("vehicle_codes").doc(vehicleCodeDocumentId(vehicle.carNumber)) : null;
    const codeSnapshot = codeRef ? await tx.get(codeRef) : null;
    const lockedVehicleId = codeSnapshot?.data()?.vehicleId;
    const legacyVehicleRef = lockedVehicleId === "legacy_primary" ? driverRef.collection("vehicles").doc("legacy_primary") : null;
    const legacyVehicleSnapshot = legacyVehicleRef ? await tx.get(legacyVehicleRef) : null;
    if (vehicle.status === "pending_review" && approve) {
      if (!codeRef || !codeSnapshot) throw new HttpsError("failed-precondition", "كود العربية مطلوب قبل اعتمادها.");
      const replacingLegacy = codeSnapshot.exists && codeSnapshot.data()?.driverId === driverId &&
        lockedVehicleId === "legacy_primary" && legacyVehicleSnapshot?.data()?.isLegacy === true &&
        normalizeVehicleCode(legacyVehicleSnapshot.data()?.carNumber || "") === normalizeVehicleCode(vehicle.carNumber || "");
      if (codeSnapshot.exists && !replacingLegacy &&
          (codeSnapshot.data()?.driverId !== driverId || codeSnapshot.data()?.vehicleId !== vehicleId)) {
        throw new HttpsError("already-exists", "كود العربية مستخدم بالفعل من عربية أخرى.");
      }
      if (replacingLegacy && profile.activeVehicleId === "legacy_primary" && profile.status !== "offline") {
        throw new HttpsError("failed-precondition", "أوقف استقبال الرحلات قبل اعتماد صور بديلة للعربية الحالية.");
      }
      tx.set(codeRef, { normalizedCode: normalizeVehicleCode(vehicle.carNumber), driverId, vehicleId });
      tx.update(vehicleRef, { status: "approved", rejectionReason: null, updatedAt: admin.firestore.FieldValue.serverTimestamp() });
      if (replacingLegacy) tx.update(legacyVehicleRef, { status: "removed", updatedAt: admin.firestore.FieldValue.serverTimestamp() });
      if (!profile.activeVehicleId || (replacingLegacy && profile.activeVehicleId === "legacy_primary")) {
        tx.update(driverRef, {
          activeVehicleId: vehicleId,
          carNumber: vehicle.carNumber,
          plateNumber: vehicle.plateNumber,
          vehicleModel: vehicle.vehicleModel,
          vehicleColor: vehicle.vehicleColor,
          updatedAt: Date.now(),
        });
        selectedNewlyApprovedVehicle = true;
      }
    } else if (vehicle.status === "pending_review" && !approve) {
      tx.update(vehicleRef, { status: "rejected", rejectionReason: reason || "يرجى مراجعة بيانات العربية والصور.", updatedAt: admin.firestore.FieldValue.serverTimestamp() });
    } else if (vehicle.status === "removal_requested") {
      if (approve) {
        if (profile.status !== "offline" || profile.activeVehicleId === vehicleId) {
          throw new HttpsError("failed-precondition", "لا يمكن إزالة عربية متصلة أو مختارة للعمل.");
        }
        tx.update(vehicleRef, { status: "removed", rejectionReason: null, updatedAt: admin.firestore.FieldValue.serverTimestamp() });
        if (codeRef && codeSnapshot?.exists && codeSnapshot.data()?.driverId === driverId && codeSnapshot.data()?.vehicleId === vehicleId) tx.delete(codeRef);
      } else {
        tx.update(vehicleRef, { status: "approved", rejectionReason: reason || "تم رفض طلب إزالة العربية.", updatedAt: admin.firestore.FieldValue.serverTimestamp() });
      }
    } else {
      throw new HttpsError("failed-precondition", "تمت مراجعة هذا الطلب بالفعل.");
    }
  });
  if (selectedNewlyApprovedVehicle) await syncPublicDriverVehicle(driverId);
  return { ok: true };
});

// Ride creation and trip-start verification are server-owned. The rider may read
// the private PIN document; drivers can only submit a guess to startRideWithPin.
exports.createRideBooking = onCall({ region: "europe-west1" }, async (request) => {
  if (!request.auth) throw new HttpsError("unauthenticated", "يجب تسجيل الدخول لإنشاء الرحلة.");
  const uid = request.auth.uid;
  const input = request.data || {};
  const cleanText = (value, limit) => typeof value === "string" ? value.trim().slice(0, limit) : "";
  const validCoordinate = (value, min, max) => Number.isFinite(value) && value >= min && value <= max;
  const pickupName = cleanText(input.pickupName, 120);
  const destinationName = cleanText(input.destinationName, 120);
  const buildingDetails = cleanText(input.buildingDetails, 80);
  if (!pickupName || !destinationName ||
      !validCoordinate(input.pickupLat, CORRIDOR_MIN_LAT, CORRIDOR_MAX_LAT) ||
      !validCoordinate(input.pickupLng, CORRIDOR_MIN_LNG, CORRIDOR_MAX_LNG) ||
      !validCoordinate(input.destinationLat, CORRIDOR_MIN_LAT, CORRIDOR_MAX_LAT) ||
      !validCoordinate(input.destinationLng, CORRIDOR_MIN_LNG, CORRIDOR_MAX_LNG) ||
      !["private", "shared"].includes(input.rideMode) ||
      input.vehicleType !== "shuttle" ||
      (input.targetDriverId != null && (typeof input.targetDriverId !== "string" || input.targetDriverId.length > 128)) ||
      (input.vehicleId != null && (typeof input.vehicleId !== "string" || input.vehicleId.length > 128))) {
    throw new HttpsError("invalid-argument", "بيانات الرحلة أو موقعها خارج نطاق الخدمة.");
  }

  const pickupZone = nearestFareZone(input.pickupLat, input.pickupLng);
  const destinationZone = nearestFareZone(input.destinationLat, input.destinationLng);
  const distanceKm = Math.round(Math.max(0.6, haversineKm(input.pickupLat, input.pickupLng, input.destinationLat, input.destinationLng)) * 1.25 * 10) / 10;
  const durationMinutes = Math.max(3, Math.round(distanceKm * 2.6 + 3));
  const fareEgp = officialFare(pickupZone, destinationZone, input.rideMode);

  const now = Date.now();
  const candidatesSnapshot = await db.collection("drivers").where("status", "==", "available").get();
  const candidates = candidatesSnapshot.docs.map((doc) => ({ id: doc.id, ref: doc.ref, ...doc.data() }))
    .filter((driver) => driver.verificationStatus === "approved" && Number.isFinite(driver.lat) &&
      Number.isFinite(driver.lng) && driver.lat >= CORRIDOR_MIN_LAT && driver.lat <= CORRIDOR_MAX_LAT &&
      driver.lng >= CORRIDOR_MIN_LNG && driver.lng <= CORRIDOR_MAX_LNG && Number.isFinite(driver.updatedAt) &&
      now - driver.updatedAt >= 0 && now - driver.updatedAt <= 45_000)
    .map((driver) => ({ ...driver, pickupDistanceKm: haversineKm(driver.lat, driver.lng, input.pickupLat, input.pickupLng) }))
    .sort((a, b) => a.pickupDistanceKm - b.pickupDistanceKm);
  if (!candidates.length) throw new HttpsError("failed-precondition", "لا توجد عربية متاحة بموقع محدث الآن. حاول بعد قليل.");

  let selectedDriver = candidates[0];
  if (typeof input.targetDriverId === "string" && input.targetDriverId) {
    selectedDriver = candidates.find((driver) => driver.id === input.targetDriverId);
    if (!selectedDriver) throw new HttpsError("failed-precondition", "العربية المختارة لم تعد متاحة. اختر الأقرب أو حدّث القائمة.");
    if (typeof input.vehicleId === "string" && selectedDriver.activeVehicleId !== input.vehicleId) {
      throw new HttpsError("failed-precondition", "العربية المختارة لم تعد هي العربية التي يعمل بها السائق.");
    }
  }
  const nearestDriver = candidates[0];
  const rideRef = db.collection("users").doc(uid).collection("rides").doc();
  const secretRef = rideRef.collection("private").doc("pickup_pin");
  const pickupPin = String(require("crypto").randomInt(1000, 10000));
  const targetExpiresAt = admin.firestore.Timestamp.fromMillis(now + 30_000);
  const ride = {
    userId: uid,
    pickupName,
    pickupLat: input.pickupLat,
    pickupLng: input.pickupLng,
    destinationName,
    destinationLat: input.destinationLat,
    destinationLng: input.destinationLng,
    distanceKm,
    durationMinutes,
    fareEgp,
    vehicleType: "shuttle",
    rideMode: input.rideMode,
    passengerCount: 1,
    seatsAvailable: 4,
    pinVersion: 2,
    buildingDetails,
    targetDriverId: selectedDriver.id,
    targetDriverExpiresAt: targetExpiresAt,
    nearestDriverId: nearestDriver.id,
    ...(selectedDriver.activeVehicleId ? { vehicleId: selectedDriver.activeVehicleId } : {}),
    status: "searching",
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  };
  const batch = db.batch();
  batch.set(rideRef, ride);
  batch.set(secretRef, {
    code: pickupPin,
    attempts: 0,
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  await batch.commit();
  return { rideId: rideRef.id, fareEgp, distanceKm, durationMinutes, nearestDriverId: nearestDriver.id, targetDriverId: selectedDriver.id };
});

exports.startRideWithPin = onCall({ region: "europe-west1" }, async (request) => {
  if (!request.auth) throw new HttpsError("unauthenticated", "يجب تسجيل الدخول.");
  const uid = request.auth.uid;
  const { userId, rideId, pin } = request.data || {};
  if (typeof userId !== "string" || typeof rideId !== "string" ||
      typeof pin !== "string" || !/^\d{4}$/.test(pin)) {
    throw new HttpsError("invalid-argument", "رمز الراكب أو بيانات الرحلة غير صالحة.");
  }

  const driverId = typeof request.auth.token.driverId === "string" && request.auth.token.driverId
    ? request.auth.token.driverId
    : uid;
  const driverRef = db.collection("drivers").doc(driverId);
  const rideRef = db.collection("users").doc(userId).collection("rides").doc(rideId);
  const secretRef = rideRef.collection("private").doc("pickup_pin");
  const result = await db.runTransaction(async (tx) => {
    const [driverSnap, rideSnap, secretSnap] = await Promise.all([
      tx.get(driverRef), tx.get(rideRef), tx.get(secretRef),
    ]);
    const driver = driverSnap.data() || {};
    const ride = rideSnap.data() || {};
    if (!driverSnap.exists || driver.verificationStatus !== "approved" ||
        (driverId !== uid && driver.userId !== uid)) {
      return "not-authorized-driver";
    }
    if (!rideSnap.exists || ride.driverId !== driverId) return "not-assigned";
    if (ride.status === "in_progress") return "already-started";
    if (ride.status !== "arrived") return "wrong-state";
    if (!secretSnap.exists) return "pin-unavailable";
    const secret = secretSnap.data() || {};
    const attempts = Number.isInteger(secret.attempts) ? secret.attempts : 0;
    if (attempts >= 5) return "locked";
    const expected = String(secret.code || "");
    const crypto = require("crypto");
    const matches = expected.length === pin.length && crypto.timingSafeEqual(
      Buffer.from(expected, "utf8"), Buffer.from(pin, "utf8")
    );
    if (!matches) {
      tx.update(secretRef, {
        attempts: attempts + 1,
        lastAttemptAt: admin.firestore.FieldValue.serverTimestamp(),
      });
      return "invalid-pin";
    }
    const arrivedAt = ride.arrivedAt && typeof ride.arrivedAt.toMillis === "function"
      ? ride.arrivedAt.toMillis()
      : Date.now();
    tx.update(rideRef, {
      status: "in_progress",
      waitingDurationSeconds: Math.max(0, Math.floor((Date.now() - arrivedAt) / 1000)),
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });
    tx.delete(secretRef);
    return "started";
  });

  if (["started", "already-started"].includes(result)) return { ok: true };
  const messages = {
    "not-authorized-driver": ["permission-denied", "حساب السائق غير معتمد أو غير مرتبط بهذا الحساب."],
    "not-assigned": ["permission-denied", "هذه الرحلة غير مسندة إلى حسابك."],
    "wrong-state": ["failed-precondition", "يجب تأكيد الوصول قبل بدء الرحلة."],
    "pin-unavailable": ["failed-precondition", "رمز بدء الرحلة غير متاح. تواصل مع الدعم."],
    locked: ["resource-exhausted", "تم إيقاف المحاولات مؤقتاً. تواصل مع الراكب أو الدعم."],
    "invalid-pin": ["permission-denied", "رمز الراكب غير صحيح."],
  };
  const [code, message] = messages[result] || ["internal", "تعذر بدء الرحلة."];
  throw new HttpsError(code, message);
});

exports.cleanupRidePickupPin = onDocumentUpdated(
  { document: "users/{userId}/rides/{rideId}", region: "europe-west1" },
  async (event) => {
    const before = event.data?.before.data();
    const after = event.data?.after.data();
    if (!before || !after || before.status === after.status ||
        !["completed", "cancelled", "no_drivers_available"].includes(after.status)) return;
    const rideRef = db.collection("users").doc(event.params.userId)
      .collection("rides").doc(event.params.rideId);
    await rideRef.collection("private").doc("pickup_pin").delete().catch(() => {});
    await rideRef.collection("chat").doc("summary").set({
      rideId: event.params.rideId,
      status: "closed",
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    }, { merge: true }).catch(() => {});
    const typingSnap = await rideRef.collection("typing").get().catch(() => null);
    if (typingSnap && !typingSnap.empty) {
      const batch = db.batch();
      typingSnap.docs.forEach((doc) => batch.delete(doc.ref));
      await batch.commit().catch(() => {});
    }
  }
);

exports.onChatMessageCreated = onDocumentCreated(
  { document: "users/{userId}/rides/{rideId}/messages/{messageId}", region: "europe-west1" },
  async (event) => {
    const msg = event.data?.data();
    if (!msg || typeof msg.text !== "string" || !msg.text.trim()) return;

    const { userId, rideId, messageId } = event.params;
    const rideRef = db.collection("users").doc(userId).collection("rides").doc(rideId);
    const rideSnap = await rideRef.get();
    if (!rideSnap.exists) return;

    const ride = rideSnap.data() || {};
    if (!["accepted", "assigned", "arrived", "in_progress"].includes(ride.status)) {
      return;
    }

    const senderRole = msg.senderRole === "driver" ? "driver" : "passenger";
    const senderId = typeof msg.senderId === "string" ? msg.senderId : "";
    let recipientUid = "";

    if (senderRole === "passenger") {
      const driverDocId = typeof ride.driverId === "string" ? ride.driverId : "";
      if (driverDocId) {
        const driverSnap = await db.collection("drivers").doc(driverDocId).get().catch(() => null);
        const driverData = driverSnap?.exists ? driverSnap.data() : null;
        recipientUid = (driverData && typeof driverData.userId === "string" && driverData.userId.trim())
          ? driverData.userId.trim()
          : driverDocId;
      }
    } else {
      recipientUid = userId;
    }

    // Update summary metadata & unread count atomically
    const summaryUpdate = {
      rideId,
      passengerId: userId,
      driverId: ride.driverId || "",
      lastMessage: msg.text.slice(0, 400),
      lastMessageAt: admin.firestore.FieldValue.serverTimestamp(),
      lastMessageSenderId: senderId,
      status: "active",
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    };
    if (senderRole === "passenger") {
      summaryUpdate.driverUnreadCount = admin.firestore.FieldValue.increment(1);
    } else {
      summaryUpdate.passengerUnreadCount = admin.firestore.FieldValue.increment(1);
    }
    await rideRef.collection("chat").doc("summary").set(summaryUpdate, { merge: true }).catch(() => {});

    // Clear sender's typing indicator when message arrives
    if (senderId) {
      await rideRef.collection("typing").doc(senderId).delete().catch(() => {});
    }

    if (!recipientUid || recipientUid === senderId) return;

    const tokensSnap = await db.collection("users").doc(recipientUid).collection("fcmTokens").get();
    if (tokensSnap.empty) return;

    const tokenEntries = [];
    tokensSnap.docs.forEach((doc) => {
      const token = doc.get("token");
      if (typeof token === "string" && token.trim().length > 0) {
        tokenEntries.push({ token: token.trim(), ref: doc.ref });
      }
    });
    if (tokenEntries.length === 0) return;

    const title = senderRole === "driver"
      ? "السائق أرسل لك رسالة جديدة"
      : "الراكب أرسل لك رسالة جديدة";
    const body = msg.text.length > 140 ? `${msg.text.slice(0, 137)}...` : msg.text;

    const response = await admin.messaging().sendEachForMulticast({
      tokens: tokenEntries.map((e) => e.token),
      notification: {
        title,
        body,
      },
      data: {
        type: "ride_chat_message",
        rideId,
        rideOwnerUid: userId,
        messageId,
        senderId,
        senderRole,
        senderName: typeof msg.senderName === "string" ? msg.senderName : "",
        title,
        body,
        openChat: "true",
      },
      android: {
        priority: "high",
        notification: {
          channelId: "shuttle_chat_messages",
          sound: "default",
          tag: `chat_${rideId}_${messageId}`,
        },
      },
    });

    const staleDeletes = [];
    response.responses.forEach((res, idx) => {
      if (!res.success && res.error) {
        const code = res.error.code || "";
        if (
          code === "messaging/registration-token-not-registered" ||
          code === "messaging/invalid-registration-token"
        ) {
          staleDeletes.push(tokenEntries[idx].ref.delete().catch(() => {}));
        }
      }
    });
    if (staleDeletes.length > 0) {
      await Promise.all(staleDeletes);
    }
  }
);

exports.deleteAllSafetyRecordingsCloudinary = onRequest({ region: "europe-west1" }, async (req, res) => {
  if (req.method !== "POST") {
    res.status(405).json({ ok: false, message: "طريقة الطلب غير مدعومة." });
    return;
  }

  const authHeader = req.headers.authorization || "";
  const idToken = authHeader.startsWith("Bearer ") ? authHeader.slice(7).trim() : "";
  if (!idToken) {
    res.status(401).json({ ok: false, message: "يجب تسجيل الدخول بحساب الإدارة أولاً." });
    return;
  }

  let decoded;
  try {
    decoded = await admin.auth().verifyIdToken(idToken, true);
  } catch (err) {
    res.status(401).json({ ok: false, message: "انتهت الجلسة، يرجى إعادة تسجيل الدخول." });
    return;
  }

  if (!isFleetAdministrator({ auth: { token: decoded } })) {
    res.status(403).json({ ok: false, message: "هذه العملية متاحة لحساب الإدارة فقط." });
    return;
  }

  // Delete any remaining Firestore safety recordings cleanly
  let firestoreDeleted = 0;
  try {
    while (true) {
      const snap = await db.collection("admin_safety_recordings").limit(400).get();
      if (snap.empty) break;
      const batch = db.batch();
      snap.docs.forEach((doc) => batch.delete(doc.ref));
      await batch.commit();
      firestoreDeleted += snap.size;
    }
  } catch (err) {
    console.error("Firestore safety recordings purge error:", err?.message || err);
  }

  const cloudName = process.env.CLOUDINARY_CLOUD_NAME || "pqmibwen";
  const apiKey = (process.env.CLOUDINARY_API_KEY || "").trim();
  const apiSecret = (process.env.CLOUDINARY_API_SECRET || "").trim();

  if (!apiKey || !apiSecret) {
    res.status(200).json({
      ok: true,
      firestoreDeleted,
      cloudinaryDeleted: 0,
      cloudinaryConfigured: false,
      message: "تم حذف سجلات قاعدة البيانات، لكن مفاتيح Cloudinary Admin غير مضبوطة على الخادم لحذف الملفات الصوتية المخزنة.",
    });
    return;
  }

  const authValue = Buffer.from(`${apiKey}:${apiSecret}`, "utf8").toString("base64");
  const resourceTypes = ["video", "raw", "image"];
  let cloudinaryDeleted = 0;

  try {
    for (const type of resourceTypes) {
      let nextCursor = null;
      do {
        const params = new URLSearchParams({
          prefix: "elfayomy/safety_recordings/",
          keep_original: "false",
          ...(nextCursor ? { next_cursor: nextCursor } : {}),
        });
        const resp = await fetch(
          `https://api.cloudinary.com/v1_1/${encodeURIComponent(cloudName)}/resources/${type}/upload?${params.toString()}`,
          {
            method: "DELETE",
            headers: {
              Authorization: `Basic ${authValue}`,
            },
          }
        );
        if (!resp.ok) {
          const text = await resp.text();
          console.warn(`Cloudinary prefix delete (${type}) status=${resp.status}: ${text}`);
          break;
        }
        const data = await resp.json().catch(() => ({}));
        const deletedMap = data?.deleted || {};
        cloudinaryDeleted += Object.values(deletedMap).filter((v) => v === "deleted").length;
        nextCursor = data?.next_cursor || null;
      } while (nextCursor);
    }

    res.status(200).json({
      ok: true,
      firestoreDeleted,
      cloudinaryDeleted,
      cloudinaryConfigured: true,
      message: "تم تصفير التسجيلات من قاعدة البيانات و Cloudinary بنجاح.",
    });
  } catch (err) {
    console.error("Cloudinary safety recordings purge error:", err?.message || err);
    res.status(500).json({
      ok: false,
      firestoreDeleted,
      cloudinaryDeleted,
      message: "تم حذف السجلات من قاعدة البيانات لكن تعذر إكمال الحذف من Cloudinary.",
    });
  }
});

require("./whatsapp")(admin, db, exports);


