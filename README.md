# الفيومي ترانسبورت — Fayoumi Transport

تطبيق نقل وحجز رحلات (راكب + سائق + إدارة) لمنطقة **دريم لاند** والمناطق المحيطة، مبني بـ **Android Native (Kotlin + Jetpack Compose + Material 3 + MapLibre + Firebase)**.

## الهوية الجديدة ونظام التصميم
- **الاسم الرسمي:** الفيومي ترانسبورت (`Fayoumi Transport`)
- **الألوان الأساسية:** Royal Blue `#2563FF`, Pressed `#1E4FD8`, Tint `#EAF1FF`, Deep Navy `#0B1B4D`, Background `#F4F7FD`, Dark Background `#0A1030`.
- **الأزرار:** Pill بالكامل (`999.dp`)، بطاقات `24.dp`، قوائم سفلية `28.dp`، حقول إدخال `16.dp`.
- **دعم كامل:** RTL للعربية (افتراضي) + Light & Dark mode تلقائي حسب إعدادات النظام.
- **شاشة البداية:** تم حذف فيديو `welcome_splash.mp4` بالكامل واستبداله بـ Splash أزرق متحرك بالـ Compose (`WelcomeVideoSplashScreen.kt`).

## الخريطة والموقع المباشر
- **الخرائط:** MapLibre Native بألوان العلامة التجارية الزرقاء (مسار `#2563FF` مع Halo `#CFE0FF`، أيقونة سيارة علوية مرسومة بـ Vector Bitmap تدور بسلاسة مع الـ heading عبر أقصر زاوية `359° → 1°`).
- **التوجيه (Routing):** يعتمد أولاً على **OSRM المجاني** (`router.project-osrm.org`) مع Cache، ويستخدم Mapbox فقط كـ Fallback لو الـ token موجود.
- **تتبع السائق (`DriverLocationService.kt`):**
  - تم إصلاح خطأ قاعدة البيانات: يستخدم الآن `R.string.firestore_database_id` بدلاً من القاعدة الافتراضية.
  - تم تقييد استعلام `collectionGroup("rides")` بـ `whereIn("status", ACTIVE_RIDE_STATUSES).limit(5)` لتوفير قراءات Firestore.
  - فلترة GPS: رفض النقاط الأقل دقة من `50m` والقفزات المستحيلة (`> 60 m/s`) وتثبيت الزاوية عند التوقف (`< 1 m/s`).

## البنية المجانية وحدود الاستخدام (Free-Tier Budget)
| الخدمة | البديل المجاني المستخدم | ملاحظات الاستخدام |
|---|---|---|
| الخرائط | MapLibre Native + OpenFreeMap / Vector Tiles | إظهار الـ Attribution مفعّل التزاماً بسياسة المزود. |
| التوجيه والـ ETA | OSRM (`router.project-osrm.org`) | مع Cache لتقليل الطلبات. للإنتاج الكبير يُنصح بـ self-host أو OpenRouteService Free Tier. |
| البحث عن العناوين | Photon / Nominatim (مع debounce) | الالتزام بحد `1 req/s` على Nominatim وتحييز النتائج لمصر. |
| قاعدة البيانات | Firebase Firestore (Spark Free Tier) | `50K` قراءة / `20K` كتابة يومياً — تم تقليلها بـ `limit` و`throttle` كل 3.5–10 ثوانٍ. |
| المهام الخلفية | Cloudflare Workers (Free Tier) | لنقل إرسال الإشعارات/التحقق دون الحاجة لخطة Blaze. |

## الإعداد والبناء
1. انسخ `.env.example` إلى `.env` واملأ القيم المطلوبة بدون رفع `.env` على Git.
2. تأكد من وجود `google-services.json` داخل `app/`.
3. شغّل البناء أو الاختبارات:
   ```bash
   ./gradlew.bat compileDebugKotlin
   ./gradlew.bat testDebugUnitTest
   ```

## خطوات يدوية مطلوبة من المالك
- تدوير (Rotate) أي مفاتيح مكشوفة سابقاً (مثل `mapbox_access_token` أو مفاتيح Twilio).
- نقل فحص الأدمن من الإيميل الثابت في `firestore.rules` و`functions/index.js` إلى Custom Claims أو قائمة UIDs.
- نشر قواعد Firestore والفهارس (`firestore.rules` و`firestore.indexes.json`) بعد مراجعتها واختبارها بالـ Emulator.
- إزالة الاعتماد على Cloud Functions المدفوعة (Blaze) عند الانتقال الكامل للـ Cloudflare Worker.
