# JUST THEME — نسخة معدّلة من لانشر سكون (Sukoon)

**دي نسخة معدّلة من مشروع Sukoon الأصلي، ومش المشروع الأصلي نفسه.**

- المشروع الأصلي: **Sukoon** — <https://github.com/MultiX0/sukoon-tv> — صاحبه **MultiX0**، منشور تحت رخصة **MIT**.
- النسخة دي: **JUST THEME** — تعديل على كود Sukoon، وبرضه تحت رخصة **MIT**. نص الرخصة كامل في [LICENSE](LICENSE)، وفيه سطر حقوق المشروع الأصلي وسطر حقوقنا.
- كل الفضل في الفكرة والتصميم والكود الأساسي لصاحب المشروع الأصلي. إحنا زوّدنا التعديلات اللي تحت بس، والكود الأصلي محفوظ زي ما هو (نفس الأسلوب، نفس الرسم بالـCanvas، نفس ملفات الموارد، مفيش إعادة هيكلة).

الاسم الظاهر على الجهاز بقى **JUST THEME**. اسم الحزمة فضل زي ما هو `dev.multix.tvhome`، وده مقصود: عشان أي بناء جديد يتثبّت فوق النسخة القديمة من غير ما تمسحها.

## اللي اتضاف في النسخة دي

1. **شاشة سكون بخلفية سودا** بعد ٥ دقايق سكون: ساعة كبيرة + عدّاد الصلاة الجاية + الطقس، وأي زر يرجع.
2. **صفحة استخدام** جوه الإعدادات: وقت كل تطبيق النهاردة والأسبوع (بتطلب إذن الوصول للاستخدام).
3. **تحديد مدينة الطقس** من الإعدادات، والدرجة بتظهر جنب التاريخ.
4. **الاسم JUST THEME**.
5. **زرار التحديث** بقى بيشوف مستودعنا (Malik-tech286/just-theme) بدل المستودع الأصلي.
6. **رقم الإصدار 1.2.0**.

### مكان التغيير في الكود

| التغيير | الملف |
| --- | --- |
| شاشة السكون | `launcher/app/src/main/java/dev/multix/tvhome/ui/ScreensaverView.kt` + `HomeActivity.kt` |
| صفحة الاستخدام | `core/Stats.kt` + `ui/SettingsPanel.kt` |
| مدينة الطقس | `ui/SettingsPanel.kt` + `core/` |
| الاسم | `launcher/app/build.gradle.kts` (`brandName`) |
| لينك التحديث | `update/Updater.kt` — `const val REPO = "Malik-tech286/just-theme"` |
| الإصدار | `launcher/app/build.gradle.kts` (`versionName`، والـversionCode بيتحسب منه: 1.2.0 = 10200) |

وفيه حاجات كانت موجودة في نفس النسخة قبل كده: مواقيت الصلاة للدمام تحت الساعة، مؤشر CPU/RAM، مؤشر الشبكة واختبار سرعة، صفحة الذاكرة، لوحة الإشعارات، ومجلدات التطبيقات. كل النصوص إنجليزي وعربي (`values` و`values-ar`).

## التحديث من داخل التطبيق

الإعدادات ← حول ← «تحقق من التحديثات» بيقرأ إصدارات المستودع ده: **github.com/Malik-tech286/just-theme**، مش مستودع المشروع الأصلي. الثابت في `launcher/app/src/main/java/dev/multix/tvhome/update/Updater.kt`:

```kotlin
const val REPO = "Malik-tech286/just-theme"
```

يعني زر التحديث في التطبيق بينزّل أحدث إصدار من هنا. التثبيت محتاج نفس مفتاح التوقيع اللي اتثبتت بيه النسخة الموجودة على الجهاز.

## البناء

محتاج JDK 17+ وAndroid SDK (platform 36 وbuild-tools 36).

```bash
cd launcher
echo "sdk.dir=/path/to/android-sdk" > local.properties
./gradlew :app:assembleRelease -PversionName=1.2.0
# الناتج: app/build/outputs/apk/release/app-release.apk
```

التوقيع: `launcher/keystore.properties` بيشاور على `launcher/keystore/release.jks`. الاتنين مش موجودين في المستودع ومش هيتعملهم commit أبدًا.

## الإصدارات (GitHub Actions)

`.github/workflows/release.yml` بيبني APK موقّع وينشره كـ release asset، وبيشتغل في ٣ حالات: أي push على `main`، أو tag شكله `v*`، أو يدوي من Actions ← Release ← Run workflow (وبتكتب رقم الإصدار).

محتاج ٤ أسرار في المستودع (Settings ← Secrets and variables ← Actions):

| السر | إيه ده |
| --- | --- |
| `SUKOON_KEYSTORE_B64` | مفتاح التوقيع مشفّر base64 |
| `SUKOON_STORE_PASSWORD` | باسورد المخزن |
| `SUKOON_KEY_ALIAS` | اسم المفتاح |
| `SUKOON_KEY_PASSWORD` | باسورد المفتاح |

لازم نفس المفتاح في كل بناء، وإلا أندرويد هيرفض التحديث فوق النسخة المثبتة. الـworkflow بيتحقق من التوقيع بعد البناء وبيمسح المفتاح من الماكينة بعد كده.

## اللي لازم يتعرف

- الكود اتبني بنجاح كـrelease (R8 + shrinkResources)، بس مفيش جهاز أندرويد في بيئة البناء، فالتشغيل الفعلي على الجهاز (الإشعارات، استخدام التطبيقات، سرعة الشبكة، شاشة السكون) محتاج تجربة عندك.
- المفتاح اللي في المستودع ده مش مفتاح المطوّر الأصلي، فالتطبيق مش هيتثبت فوق نسخة موقّعة بمفتاح المشروع الأصلي، والتحديث الذاتي مش بياخد إصدارات المستودع الأصلي.
- الـAPK اللي بينزل من الإصدارات هو release مصغّر.

## الرخصة والفضل

الكود الأصلي: **Sukoon** لصاحبه **MultiX0** — <https://github.com/MultiX0/sukoon-tv> — رخصة MIT.
التعديلات: **Malik Mohammed** (<https://github.com/Malik-tech286>) — نفس الرخصة.

الخطوط (Inter, IBM Plex Sans Arabic, Cairo وغيرها) تحت SIL Open Font License، والخلفيات من Wikimedia Commons وNASA وESA وESO، وكل ملف ومؤلف ورخصته متسجلين في `wallpapers/ATTRIBUTION.md` و`launcher/licenses` زي ما كانوا في المشروع الأصلي.
