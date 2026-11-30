# iptv

مشغّل IPTV لأندرويد (Kotlin + Jetpack Compose + Media3).

## البناء من Android Studio
1. File ▸ Open ▸ اختر مجلد المشروع، وانتظر Gradle Sync (يحتاج إنترنت أول مرة).
2. وصّل الموبايل (USB debugging) واضغط Run، أو:
3. Build ▸ Build APK(s) لإخراج ملف APK.
   - للنسخة النهائية: Build Variants ▸ release (موقّعة بمفتاح debug تلقائيًا للاستخدام الشخصي).
   - الملف يطلع في app/build/outputs/apk/

الحد الأدنى: Android 7.0 (API 24).

## مهم للأداء على الجهاز الضعيف
ثبّت نسخة **release** وليس debug: نسخة debug بطيئة جدًا على 2 رام.
Android Studio ▸ Build Variants ▸ اختر `release` ▸ Run.
