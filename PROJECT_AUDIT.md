# تدقيق المشروع — PROJECT_AUDIT.md

تاريخ التدقيق: 2026-11-28  
نطاق التدقيق: الفحص الكامل لمساحة العمل الابتدائية قبل تنفيذ تطبيق **«رفيق الصلاة والسنن»**.

---

## 1. التقنية والبنية الحالية (قبل التنفيذ)

- **اللغة والواجهة**: Kotlin + Jetpack Compose (Material Design 3) مع Android Gradle Plugin `9.1.1` وKotlin `2.4.21` وCompose BOM `2024.09.00`.
- **إعدادات SDK**: `minSdk = 24`، `targetSdk = 36`، `compileSdk = 36.1`.
- **أدوات البناء والاعتماديات المتاحة في `libs.versions.toml`**:
  - Jetpack Room (`2.7.0`) مع KSP (`2.3.5`) — مُفعّلة مسبقاً.
  - Preferences DataStore (`1.1.7`) — متوفرة ومعلّقة في `app/build.gradle.kts`.
  - Navigation Compose (`2.8.9`) — متوفرة ومعلّقة في `app/build.gradle.kts`.
  - Coroutines (`1.10.2`), Lifecycle ViewModel/Runtime Compose (`2.8.7`).
  - اختبارات محلية: JUnit 4 (`4.13.2`), Robolectric (`4.16.1`), Coroutines Test (`1.10.2`), Compose UI Test.
  - مكتبات سحابية/شبكية مفعّلة في القالب (Firebase AI / App Check / Retrofit / OkHttp / Moshi) — سيتم تعطيل غير المستخدم منها التزاماً بقرار العمل الكامل دون إنترنت.

---

## 2. الملفات الموجودة فعلياً عند الفحص

### الملفات المصدرية والموارد الموجودة:
- قالب مشروع Android ابتدائي نظيف يحتوي فقط على `MainActivity.kt` (تعرض `Hello Android!`) وملفات السمة الافتراضية (`Color.kt`, `Theme.kt`, `Type.kt`) وأيقونة Android الافتراضية.
- ملفات إعداد Gradle (`build.gradle.kts`, `app/build.gradle.kts`, `settings.gradle.kts`, `gradle/libs.versions.toml`).
- اختبارات قالب فارغة (`ExampleUnitTest.kt`, `ExampleRobolectricTest.kt`).

### المرفقات التي وصلت فعلياً في مساحة العمل:
- **الصور المرجعية للواجهات**: صورتان عاليتا الدقة توضحان الواجهات الخمس لتطبيق «رفيق الصلاة والسنن» (الصفحة الرئيسية، مكتبة جميع الصلوات، تفاصيل الصلاة، قائمتي، تنبيه وقت الصلاة) بالهوية اللونية الفيروزية/العاجية/الذهبية.
- **صورتان توضيحيتان لأداء الصلاة**: لوحة مراحل الصلاة ولوحة صلاة الآيات.

### المرفقات المذكورة في النص ولم تُرفع بعد:
- ملف `قاعدة_بيانات_الصلوات_للتطبيق.json`: غير موجود في مساحة العمل.
- ملف `أمر_احترافي_لتطوير_رفيق_الصلاة_والسنن.txt`: غير موجود في مساحة العمل.
- ملفات محرك مواقيت الصلاة الخارجية: غير موجودة في مساحة العمل.
- تسجيلات الأذان والإعلانات الصوتية (MP3/OGG/WAV): غير موجودة في مساحة العمل.

---

## 3. الوظائف التي تعمل حالياً (قبل التنفيذ)

- هيكل Gradle وبناء Compose والـ KSP وRoom وRobolectric جاهزة للعمل.
- **لا توجد أي وظيفة فعلية للتطبيق بعد** (المشروع في حالة قالب البداية).

---

## 4. الوظائف الموجودة شكلياً فقط

- لا يوجد كود سابق معطوب أو واجهات شكلية موروثة؛ المشروع قالب فارغ، مما يمنحنا فرصة بناء معمارية نظيفة خالية من الأخطاء السابقة الـ 11 المذكورة في أمر التطوير (مواقيت ثابتة، عداد `01:35:20` ثابت، محرك غير مستدعى، `BootRescheduleReceiver` شكلي، مؤذن ثابت، إلخ).

---

## 5. الأخطاء والمخاطر المكتشفة في القالب الابتدائي

1. `applicationId` مضبوط على `com.example` و`app_name` مضبوط على `My Application`.
2. الأيقونة الافتراضية هي أيقونة Android الخضراء (`.webp`) وليست أيقونة «رفيق الصلاة والسنن».
3. لا توجد خطوط عربية مضمنة (`Tajawal` / `Noto Sans Arabic`).
4. لا توجد صلاحيات التنبيهات أو المنبهات أو إعادة التشغيل أو الموقع في `AndroidManifest.xml`.
5. مكتبات Firebase وRetrofit وOkHttp مفعّلة في `app/build.gradle.kts` رغم أن التطبيق يعمل بالكامل دون إنترنت.
6. عدم توفر ملف JSON المخصص أو ملفات MP3 الصوتية حالياً يستلزم:
   - بناء قاعدة JSON بنيوية متكاملة بالمخطط الصحيح مع إمكانية الاستبدال والاستيراد عبر SAF دون اختلاق نصوص شرعية.
   - بناء `audio_manifest.json` صادق (خالٍ من أي ملفات وهمية أو صامتة) مع دعم استيراد التسجيلات المحلية عبر SAF.

---

## 6. الملفات والمكونات المطلوب إنشاؤها وتعديلها

- **التهيئة والهوية**: `app/build.gradle.kts`, `settings.gradle.kts`, `metadata.json`, `AndroidManifest.xml`, `strings.xml`, الخطوط المحلية (`res/font/`), الأيقونة المتكيفة (`ic_launcher_*`), وطبقة السمة (`Color.kt`, `Type.kt`, `Theme.kt`).
- **البيانات والمحتوى**: `app/src/main/assets/prayers_database.json`, `app/src/main/assets/audio_manifest.json`, كائنات Room (Entities, DAOs, AppDatabase), ومستودع DataStore (`UserSettingsRepository`), ومطبّع اللغة العربية (`ArabicNormalizer`).
- **المحرك الفلكي**: `PrayerTimeEngine` (معادلات شمسية كاملة + طرق الحساب + العصر الجمهور/الحنفي + الشروق والضحى والثلث الأخير من الليل + قائمة مدن مدمجة + التاريخ الهجري).
- **الصوت والجدولة**: `AudioManifestRepository`, `PrayerAudioManager` (AudioFocus + تسلسل الإعلان ثم الأذان للفرائض وإعلان فقط للسنن + إيقاف فوري), `ReminderScheduler`, `PrayerAlarmReceiver`, `BootRescheduleReceiver`, `NotificationHelper`, و`PermissionStatusChecker`.
- **الواجهات والـ ViewModels**: `AppContainer`, `RafiqNavigation`, `HomeScreen`, `MyListScreen`, `PrayerLibraryScreen`, `PrayerDetailScreen`, `SettingsScreen`, `PrayerAlertActivity`.
- **الاختبارات والتقارير**: اختبارات JUnit وRobolectric للبيانات والمواقيت والصوت والجدولة، وتقارير `DATA_AUDIT.md`, `AUDIO_ASSETS.md`, `QA_REPORT.md`, `README.md`.

---

## 7. ترتيب التنفيذ والإصلاحات

1. تهيئة Gradle والهوية البصرية والأيقونة والخطوط العربية و`AndroidManifest.xml`.
2. بناء قاعدة بيانات JSON المدمجة وطبقات Room وDataStore ومطبّع البحث بالمرادفات.
3. تنفيذ واختبار محرك مواقيت الصلاة الفلكي والعداد التنازلي والانتقال لليوم التالي.
4. بناء فهرس `audio_manifest.json` ومدير الصوت المتسلسل (`PrayerAudioManager`).
5. بناء جدولة التنبيهات (`ReminderScheduler`) والمستقبلات (`PrayerAlarmReceiver`, `BootRescheduleReceiver`) وشاشة التنبيه (`PrayerAlertActivity`).
6. بناء الشاشات الخمس + شاشة الإعدادات وربطها بالـ ViewModels.
7. تشغيل اختبارات القبول (JUnit + Robolectric)، بناء الـ APK الفعلي، وتوثيق النتائج في التقارير النهائية.
