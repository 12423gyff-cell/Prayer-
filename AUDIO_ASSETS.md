# سجل وتدقيق الأصول الصوتية — «رفيق الصلاة والسنن»

تاريخ التدقيق: 2026-11-28  
ملف الفهرس المعتمد: `app/src/main/assets/audio_manifest.json` (`schema_version = 1.1`، `status = verified_real_audio_assets`)

## ملخص المعالجة والمعايرة الصوتية
- **المصدر 1**: `حان الان موعد اقامه الصلاه.zip` — استُخرجت منه جميع الملفات الثمانية (8 إعلانات صوتية عربية).
- **المصدر 2**: `اصوات الاذان وفي ملف اخر صوت الدعاء الذي بعد الاذان.zip` — استُخرجت منه 25 تسجيلاً فريداً للأذان + ملف الدعاء بعد الأذان (`after-athan-dua.mp3`).
- **معايرة الصوت والجودة**: جميع الملفات الصوتية الفعلية (**34 ملفاً**: 25 أذاناً + 8 إعلانات + 1 دعاء) عولجت عبر `ffmpeg` بفلتر تمرير عالٍ (`highpass=f=75`) ومعايرة جهارة قياسية (`loudnorm=I=-14:TP=-1.0:LRA=11`) بتردد `44.1 kHz` بصيغة `MP3` غير مضغوط داخل الحزمة (`noCompress` في `app/build.gradle.kts`) لضمان فتح `AssetFileDescriptor` وتشغيل قوي ونقي دون تقطيع أو تشويه.
- **مجرى الصوت**:
  - وقت التنبيه الفعلي: مجرى المنبه (`AudioAttributes.USAGE_ALARM`) بأقصى مستوى داخلي للمشغل (`1.0f`) مع احترام الوضع الصامت ووضع عدم الإزعاج.
  - المعاينة داخل الإعدادات: مجرى الوسائط (`AudioAttributes.USAGE_MEDIA`).
- **الحجم الإجمالي للأصول الصوتية المضمّنة**: `47.25 MB`.

## حالات الاستبعاد والتكرار المكتشفة بشفافية
1. **ملفان مذكوران في `athan/index.tsv` غير موجودين فعلياً داخل الأرشيف** (لم يُنشأ لهما أي بديل وهمي):
   - `athan/fajr/168411.mp3`
   - `athan/fajr/Developer_Athan-3_Fajr.mp3`
2. **ملفان مكرران مطابقان صوتياً (نفس بصمة PCM SHA-256)** تم استبعاد النسخة المكررة منهما لمنع التكرار في قائمة المؤذنين:
   - `athan/fajr/168410.mp3` (مطابق صوتياً لـ `athan/fajr/052-1.mp3`)
   - `athan/turkish/1006.mp3` (مطابق صوتياً لـ `athan/turkish/006.mp3`)

---

## 1. قائمة المؤذنين الموحدة (25 تسجيلاً حقيقياً)

| المعرف | اسم المؤذن المعروض | الملف | المدة | الحجم |
|---|---|---|---|---|
| `muezzin_abdulbasit` | عبدالباسط عبدالصمد | `audio/adhan/adhan_abdulbasit.mp3` | 3:20 د | 1.53 MB |
| `muezzin_abdulbasit_fajr` | عبدالباسط عبدالصمد (أذان الفجر) | `audio/adhan/adhan_abdulbasit_fajr.mp3` | 4:53 د | 3.43 MB |
| `muezzin_alafasy_fajr_1` | مشاري بن راشد العفاسي (الفجر 1) | `audio/adhan/adhan_alafasy_fajr_1.mp3` | 3:07 د | 2.14 MB |
| `muezzin_alafasy_2` | مشاري بن راشد العفاسي (الأذان 2) | `audio/adhan/adhan_alafasy_2.mp3` | 4:17 د | 3.01 MB |
| `muezzin_husary` | محمود خليل الحصري | `audio/adhan/adhan_husary.mp3` | 2:07 د | 0.97 MB |
| `muezzin_rifaat` | محمد رفعت | `audio/adhan/adhan_rifaat.mp3` | 3:23 د | 1.55 MB |
| `muezzin_shuaisha` | أبو العينين شعيشع | `audio/adhan/adhan_shuaisha.mp3` | 3:56 د | 1.80 MB |
| `muezzin_naina` | أحمد نعينع | `audio/adhan/adhan_naina.mp3` | 3:30 د | 1.60 MB |
| `muezzin_albanna` | محمود علي البنا | `audio/adhan/adhan_albanna.mp3` | 2:46 د | 1.27 MB |
| `muezzin_almujallad_1` | أحمد نواف المجلاد (الفجر 1) | `audio/adhan/adhan_almujallad_1.mp3` | 3:41 د | 2.66 MB |
| `muezzin_almujallad_2` | أحمد نواف المجلاد (الفجر 2) | `audio/adhan/adhan_almujallad_2.mp3` | 3:12 د | 2.61 MB |
| `muezzin_aldamardash` | محمد الدمرداش (جامع الملك فهد بحائل) | `audio/adhan/adhan_aldamardash.mp3` | 2:56 د | 2.02 MB |
| `muezzin_ahmed_alkourdi` | أحمد الكردي | `audio/adhan/adhan_ahmed_alkourdi.mp3` | 3:17 د | 2.26 MB |
| `muezzin_ahmed_alhaddad` | أحمد الحداد | `audio/adhan/adhan_ahmed_alhaddad.mp3` | 2:34 د | 1.77 MB |
| `muezzin_dubai` | أذان دبي | `audio/adhan/adhan_dubai.mp3` | 3:55 د | 1.80 MB |
| `muezzin_ajman` | أذان عجمان | `audio/adhan/adhan_ajman.mp3` | 2:19 د | 1.07 MB |
| `muezzin_kuwait` | أذان الكويت | `audio/adhan/adhan_kuwait.mp3` | 2:22 د | 1.09 MB |
| `muezzin_malaysia_fajr` | أذان ماليزيا (الفجر) | `audio/adhan/adhan_malaysia_fajr.mp3` | 3:18 د | 1.51 MB |
| `muezzin_georgia` | أذان جورجيا | `audio/adhan/adhan_georgia.mp3` | 5:15 د | 3.61 MB |
| `muezzin_turkey_1` | أذان تركيا 1 | `audio/adhan/adhan_turkey_1.mp3` | 2:58 د | 1.36 MB |
| `muezzin_turkey_2` | أذان تركيا 2 | `audio/adhan/adhan_turkey_2.mp3` | 0:47 د | 0.36 MB |
| `muezzin_fajr_4002` | مؤذن الفجر (تسجيل 2) | `audio/adhan/adhan_fajr_4002.mp3` | 3:34 د | 1.64 MB |
| `muezzin_various_4005` | مؤذن الحرم (تسجيل 4005) | `audio/adhan/adhan_various_4005.mp3` | 4:41 د | 2.15 MB |
| `muezzin_dev_1` | الأذان المختار 1 | `audio/adhan/adhan_selected_1.mp3` | 2:24 د | 1.66 MB |
| `muezzin_dev_2` | الأذان المختار 2 | `audio/adhan/adhan_selected_2.mp3` | 2:12 د | 1.51 MB |

---

## 2. الإعلانات الصوتية العربية (8 ملفات حقيقية)

| المعرف | النص المعروض | نوع التشغيل | الصلاة المستهدفة | الملف | المدة |
|---|---|---|---|---|---|
| `ann_fajr` | حان الآن وقت صلاة الفجر | فريضة (يتبعه أذان ثم دعاء) | `fard_fajr` | `audio/announcements/ann_fajr.mp3` | 5.0 ث |
| `ann_dhuhr` | حان الآن وقت صلاة الظهر | فريضة (يتبعه أذان ثم دعاء) | `fard_dhuhr` | `audio/announcements/ann_dhuhr.mp3` | 4.7 ث |
| `ann_asr` | حان الآن وقت صلاة العصر | فريضة (يتبعه أذان ثم دعاء) | `fard_asr` | `audio/announcements/ann_asr.mp3` | 5.6 ث |
| `ann_maghrib` | حان الآن وقت صلاة المغرب | فريضة (يتبعه أذان ثم دعاء) | `fard_maghrib` | `audio/announcements/ann_maghrib.mp3` | 4.6 ث |
| `ann_isha` | حان الآن وقت صلاة العشاء | فريضة (يتبعه أذان ثم دعاء) | `fard_isha` | `audio/announcements/ann_isha.mp3` | 5.9 ث |
| `ann_jumuah` | حان الآن موعد صلاة الجمعة | جمعة (يتبعه أذان ثم دعاء) | `fard_jumuah` | `audio/announcements/ann_jumuah.mp3` | 5.5 ث |
| `ann_sunrise` | حان الآن وقت صلاة الشروق | شروق اختياري (إعلان فقط دون أذان) | `sunrise` | `audio/announcements/ann_sunrise.mp3` | 4.4 ث |
| `ann_general_sunnah` | حان الآن موعد إقامة الصلاة | جميع السنن والنوافل (إعلان فقط دون أذان) | `default_sunnah` | `audio/announcements/ann_general_sunnah.mp3` | 3.9 ث |

---

## 3. الدعاء بعد الأذان (1 ملف حقيقي)

| المعرف | الاسم المعروض | قاعدة التشغيل | الملف | المدة | الحجم |
|---|---|---|---|---|---|
| `dua_after_adhan` | الدعاء بعد الأذان | المرحلة 3 تلقائياً بعد انتهاء الأذان في الفرائض والجمعة (قابل للإيقاف من الإعدادات) | `audio/dua/after_adhan_dua.mp3` | 16.8 ث | 263 KB |
