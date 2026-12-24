# JUST THEME

<p align="center">
  <img src="docs/assets/readme/just-theme-home.jpg" alt="JUST THEME on the TV: a big clock over the wallpaper, the date with the weather, the next prayer with CPU, RAM and Wi-Fi, and the app dock" width="760">
</p>

<p align="center"><em>The home screen on the TV: big clock, date and weather, the next prayer with CPU, RAM and Wi-Fi, and the app dock.</em></p>

**English summary.** JUST THEME is a **modified version of the Sukoon launcher** for Android TV and Google TV, not the original project. It is built on [Sukoon](https://github.com/MultiX0/sukoon-tv) by **MultiX0**, published under the **MIT licence**, and this version stays under the same licence (full text in [LICENSE](LICENSE)). On top of the original it adds: a black screensaver (big clock, next prayer countdown and the weather after five minutes idle), a per-app usage page inside Settings, a weather city setting, the JUST THEME name, a speed test in the network page (a 3 MB download from Cloudflare that shows the result), a speed figure on the home screen that keeps itself up to date with a one-tap download / upload / ping test next to it, a one-tap RAM clean button, and an update check that reads **this** repository's releases instead of the upstream one. Current version: **1.3.2**.

**Install:** download the APK from [Releases](https://github.com/Malik-tech286/just-theme/releases/latest) and sideload it on the TV (`adb install -r just-theme.apk`, or copy it to the device and open it). Updates install over the old version because every build is signed with the same key.

The Arabic text below is the main documentation.

---

# JUST THEME — نسخة معدّلة من لانشر سكون (Sukoon)

**دي نسخة معدّلة من مشروع Sukoon الأصلي، ومش المشروع الأصلي نفسه.**

- المشروع الأصلي: **Sukoon** — <https://github.com/MultiX0/sukoon-tv> — صاحبه **MultiX0**، منشور تحت رخصة **MIT**.
- النسخة دي: **JUST THEME** — تعديل على كود Sukoon، وبرضه تحت رخصة **MIT**. نص الرخصة كامل في [LICENSE](LICENSE)، وفيه سطر حقوق المشروع الأصلي وسطر حقوقنا.
- كل الفضل في الفكرة والتصميم والكود الأساسي لصاحب المشروع الأصلي. إحنا زوّدنا التعديلات اللي تحت بس، والكود الأصلي محفوظ زي ما هو.

لانشر هادي وسريع لشاشة الأندرويد TV: بيلمّ التطبيقات اللي بتستخدمها، بيوريك اللي شغال دلوقتي، وبيعرض مواقيت الصلاة والطقس والكلام اللي بيشتغل.

الاسم على الجهاز **JUST THEME**. اسم الحزمة فضل `dev.multix.tvhome` عشان أي بناء جديد يتثبّت فوق النسخة القديمة من غير ما تمسحها.

## اللي اتضاف في النسخة دي

1. **شاشة سكون بخلفية سودا** بعد ٥ دقايق سكون: ساعة كبيرة + عدّاد الصلاة الجاية + الطقس، وأي زر يرجع.
2. **صفحة استخدام** جوه الإعدادات: وقت كل تطبيق النهاردة والأسبوع (بتطلب إذن الوصول للاستخدام).
3. **تحديد مدينة الطقس** من الإعدادات، والدرجة بتظهر جنب التاريخ.
4. **الاسم JUST THEME**.
5. **زرار التحديث** بقى بيشوف مستودعنا (Malik-tech286/just-theme) بدل المستودع الأصلي.
6. **رقم الإصدار 1.3.2**.
7. **اختبار سرعة** في صفحة الشبكة: زرار بينزّل ٣ ميجا من Cloudflare وبيعرض السرعة التقريبية بالميجابت (بيشتغل بالضغط بس، ومبيشتغلش لوحده).
8. **مؤشر سرعة على الشاشة الرئيسية**: رقم السرعة جنب سطر الرام والـCPU والواي فاي، وبيتحدّث لوحده بقياس خفيف (٢٥٠ كيلوبايت) كل ٢٠ دقيقة على الواي فاي أو الكابل — على بيانات الموبايل مبيستهلكش من الرصيد.
9. **زرار «قياس السرعة» تحت الساعة**: ضغطة واحدة بتقيس التحميل والرفع والبنج وبتكتب النتيجة على الزرار (↓ · ↑ · ملي ثانية)، والرقم بيروح للمؤشر فوق.
10. **زرار «تنظيف الرام» تحت الساعة**: بيطلب من النظام يقفل تطبيقات الخلفية ويمسح كاش الواجهة، وبيقول عدد التطبيقات اللي طلب يقفلها (مش ميجا، لأن أندرويد مابيسمحش لتطبيق يقرأ رام تطبيق تاني).

الزرارين بيتنقلوا بالريموت: تحت من الساعة توصلهم، ويمين وشمال بينهم، وزرار OK بيشغّل اللي عليه التركيز، والتركيز بيبان (الزرار بيبقى أبيض وبيكبر شوية).

وفيه حاجات كانت موجودة في نفس النسخة قبل كده: مواقيت الصلاة للدمام تحت الساعة، مؤشر CPU/RAM، مؤشر الشبكة، صفحة الذاكرة، لوحة الإشعارات، ومجلدات التطبيقات. كل النصوص إنجليزي وعربي (`values` و`values-ar`).

## التثبيت

1. نزّل الـAPK من [أحدث إصدار](https://github.com/Malik-tech286/just-theme/releases/latest) (لينك مباشر ثابت: `https://github.com/Malik-tech286/just-theme/releases/latest/download/just-theme.apk`).
2. من الكمبيوتر: `adb install -r just-theme.apk` على تلفزيون على نفس الشبكة، أو حط الملف على فلاشة وافتحه من مدير الملفات على التلفزيون واسمح بالتثبيت من مصدر غير معروف.
3. أول ما يتثبت، دوس زرار الهوم واختار JUST THEME كواجهة افتراضية.

التحديثات بتتثبت فوق النسخة القديمة عادي، لأن كل بناء بيتوقّع بنفس المفتاح.

## التحديث من داخل التطبيق

الإعدادات ← حول ← «تحقق من التحديثات» بيقرأ إصدارات المستودع ده: **github.com/Malik-tech286/just-theme**. الثابت في `launcher/app/src/main/java/dev/multix/tvhome/update/Updater.kt`:

```kotlin
const val REPO = "Malik-tech286/just-theme"
```

## البناء

محتاج JDK 17+ وAndroid SDK (platform 36 وbuild-tools 36).

```bash
cd launcher
echo "sdk.dir=/path/to/android-sdk" > local.properties
./gradlew :app:assembleRelease -PversionName=1.2.0
# الناتج: app/build/outputs/apk/release/app-release.apk
```

التوقيع: `launcher/keystore.properties` بيشاور على `launcher/keystore/release.jks`. الاتنين مش في المستودع ومش هيتعملهم commit أبدًا.

### الإصدارات (GitHub Actions)

`.github/workflows/release.yml` بيبني APK موقّع وينشره كـ release asset. بيشتغل على أي push على `main`، أو tag شكله `v*`، أو يدوي من Actions ← Release ← Run workflow. محتاج ٤ أسرار في المستودع: `SUKOON_KEYSTORE_B64`، `SUKOON_STORE_PASSWORD`، `SUKOON_KEY_ALIAS`، `SUKOON_KEY_PASSWORD`. لازم نفس المفتاح في كل بناء، وإلا أندرويد هيرفض التحديث.

## اللي لازم يتعرف

- الكود اتبنى بنجاح كـrelease (R8 + shrinkResources)، بس مفيش جهاز أندرويد في بيئة البناء، فالتشغيل الفعلي على الجهاز (الإشعارات، استخدام التطبيقات، سرعة الشبكة، شاشة السكون) محتاج تجربة على التلفزيون.
- المفتاح المستخدم مش مفتاح المطوّر الأصلي، فالتطبيق مش هيتثبت فوق نسخة موقّعة بمفتاح المشروع الأصلي، والتحديث الذاتي مش بياخد إصدارات المستودع الأصلي.
- الـAPK اللي بينزل من الإصدارات هو release مصغّر.

## الرخصة والفضل

الكود الأصلي: **Sukoon** لصاحبه **MultiX0** — <https://github.com/MultiX0/sukoon-tv> — رخصة MIT.
التعديلات: **Malik Mohammed** (<https://github.com/Malik-tech286>) — نفس الرخصة.

الخطوط (Inter, IBM Plex Sans Arabic, Cairo وغيرها) تحت SIL Open Font License، والخلفيات من Wikimedia Commons وNASA وESA وESO، وكل ملف ومؤلف ورخصته متسجلين في `wallpapers/ATTRIBUTION.md` و`launcher/licenses` زي ما كانوا في المشروع الأصلي.
