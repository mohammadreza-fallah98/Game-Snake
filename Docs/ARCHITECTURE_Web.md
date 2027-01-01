# Fantasy Snake / Web — معماری فنی

> آخرین به‌روزرسانی: 2027-01-01 · استک: Java + TeaVM 0.17.1 + WebGL

## فهرست
۰-الف نمودار · ۰-ب پورت‌ها · ۰-ج فایل‌ها · ۹ Stack · ۱۰ پوشه‌ها · ۱۱ الگوها · ۱۲ API · ۱۳ امنیت · ۱۴ داده · ۱۵ Cross-cutting · ۱۶ پیکربندی · ۱۷ راه‌اندازی · ۱۸ تست · ۱۹ Build · ۲۰ موجودیت‌های پایه · ۲۱ تفاوت‌ها · ۲۲ شکاف‌ها · ۲۳ تاریخچه

## ۰-الف. خلاصه‌ی فنی و نمودار کلی

| لایه | فناوری | نسخه | نقش |
|---|---|---|---|
| زبان | Java (سطح 17) که TeaVM آن را به JavaScript تبدیل می‌کند | TeaVM 0.17.1 | منطق، صحنه، رسم و HUD |
| رسم | WebGL 1 و Canvas 2D | مرورگر | صحنه‌ی سه‌بعدی و نوشته‌ها |
| صفحه | HTML، CSS و JavaScript | — | دکمه‌ها، تنظیمات، ورودی و بارگذاری |
| صدا | Web Audio | مرورگر | جلوه‌ها و موسیقی |
| ذخیره | localStorage | مرورگر | رکورد، سطح، مرحله، زبان و صدا |

```mermaid
flowchart LR
    classDef client fill:#f1f5f9,stroke:#64748b,color:#0f172a
    classDef app fill:#ecfdf5,stroke:#059669,color:#0f172a
    classDef data fill:#fff7ed,stroke:#ea580c,color:#0f172a

    subgraph DEV["زمان توسعه"]
        BL["Blender<br/>tools/blender/make_models.py"]
        SND["Python<br/>tools/audio/make_sounds.py"]
    end
    CORE["game و scene<br/>منطق و صحنه (Java خالص، مشترک)"]
    AS["مدل، shader، صدا، متن و تصویر<br/>app/src/main"]
    subgraph APP["اپ اندروید (بدون پورت و شبکه)"]
        AND["رسم، دکمه‌ها و صدای اندروید"]
        PREF[("SharedPreferences")]
    end
    subgraph WEB["نسخه‌ی وب در مرورگر"]
        JS["رسم WebGL، دکمه‌ها و صدای وب"]
        LS[("localStorage")]
    end
    SRV["وب‌سرور فایل ثابت<br/>jwebserver :8080"]

    BL -->|"فایل‌های .mesh"| AS
    SND -->|"فایل‌های WAV"| AS
    AND -->|"ورودی و به‌روزرسانی"| CORE
    JS -->|"ورودی و به‌روزرسانی"| CORE
    AND -->|"خواندن"| AS
    SRV -->|"ارسال فایل‌ها با HTTP"| JS
    AS -->|"کپی هنگام build"| SRV
    AND -->|"ذخیره‌ی رکورد"| PREF
    JS -->|"ذخیره‌ی رکورد"| LS

    class BL,SND client
    class CORE,AS,AND,JS,SRV app
    class PREF,LS data
    style JS stroke:#1d4ed8,stroke-width:4px
```

## ۰-ب. پورت‌ها و نحوه‌ی بالا آمدن

| جزء | محیط | پورت | آدرس | محل تنظیم |
|---|---|---|---|---|
| وب‌سرور محلی | توسعه | 8080 | `http://127.0.0.1:8080` | `run-web.bat` |
| میزبانی عمومی | Production | — | هنوز ندارد | پوشه‌ی `Release/Web` روی هر میزبان فایل ثابت قابل‌قرارگیری است |

بازی باید با HTTP باز شود؛ باز کردن مستقیم `index.html` کار نمی‌کند، چون مرورگر اجازه‌ی خواندن فایل‌های کنار آن را نمی‌دهد.

## ۰-ج. فایل‌های build و اجرا

| فایل | چه می‌کند | ورودی | خروجی | نکته |
|---|---|---|---|---|
| `run-web.bat` | JDK و Gradle را پیدا می‌کند، task `site` را اجرا می‌کند و با `jwebserver` بازی را بالا می‌آورد | `build` برای فقط ساختن | `Release/Web/` | فقط روی همین کامپیوتر در دسترس است؛ JDK 18 به بالا لازم است |
| `web/settings.gradle.kts` · `web/build.gradle.kts` | build جدا از اندروید؛ تبدیل Java به `game.js` و چیدن فایل‌های سایت | task `site` | `Release/Web/` | TeaVM بار اول از Maven Central دریافت می‌شود |

## ۹. Stack و نسخه‌ها

| مورد | نسخه | محل |
|---|---|---|
| TeaVM (plugin و `teavm-jso-apis`) | 0.17.1 | `web/build.gradle.kts` |
| Gradle | 9.1.0 | نصب محلی |
| JDK | 18 به بالا (آزموده با 21) | `JAVA_HOME` |

## ۱۰. ساختار پوشه‌ها

```
web/
  src/main/java/com/fantasy/snake/web/
    WebMain.java       حلقه‌ی بازی، ورودی‌ها و ذخیره (همتای MainActivity)
    WebRenderer.java   WebGL (همتای GameRenderer)
    WebHud.java        نوشته‌ها و رادار (همتای HudView)
    Page.java          پل Java و JavaScript
    Styles.java        کمک‌کننده‌ی canvas
    Text.java          متن‌ها
  src/main/strings/    متن‌هایی که فقط وب دارد (fa و en)
  src/main/webapp/     index.html، style.css، shell.js
app/src/main/java/com/fantasy/snake/game و scene   کد مشترک؛ build وب همین‌ها را کامپایل می‌کند
```

جهت وابستگی: `web` به `game` و `scene` وابسته است و برعکس آن مجاز نیست.

## ۱۱. الگوها

- **منبع مشترک:** مدل‌ها، shaderها، صداها، تصویرها و `strings.xml` فقط در `app/src/main` هستند. task `site` آن‌ها را کپی و متن‌ها را به `strings.json` تبدیل می‌کند؛ اگر کلیدی ترجمه‌ی فارسی نداشته باشد build شکست می‌خورد.
- **کد مشترک:** هر چیزی در `game/` و `scene/` باید بدون `android.*` و بدون API ناسازگار با TeaVM بماند. build وب نگهبان این قاعده است.
- **تغییر دوتایی:** هر تغییر در رسم یا HUD باید هم در `render/` و `ui/` اندروید و هم در `WebRenderer` و `WebHud` انجام شود. تغییر قواعد بازی فقط یک بار لازم است.
- **مرز Java و JavaScript:** `shell.js` فقط صفحه است و از قواعد بازی خبر ندارد؛ ورودی‌ها را با یک تابع `act(name, value, text)` می‌فرستد.
- **اندازه‌ها:** مختصات HUD به dp است؛ `shell.js` اندازه‌ی هر dp را از اندازه‌ی زمین حساب می‌کند.

## ۱۲. قراردادهای API
API و سرور ندارد.

## ۱۳. امنیت
ورود و داده‌ی شخصی ندارد و به هیچ سرویس بیرونی درخواست نمی‌فرستد. متن‌ها با `textContent` در صفحه گذاشته می‌شوند.

## ۱۴. داده
کلیدهای `localStorage` با پیشوند `fantasy-snake.`: `best_score_1` تا `best_score_5`، `level`، `stage`، `unlocked_stage`، `muted`، `language`. اگر مرورگر ذخیره را ببندد بازی بدون رکورد اجرا می‌شود.

## ۱۵. Cross-cutting
دو زبان فارسی (پیش‌فرض) و انگلیسی؛ اعداد با `Intl.NumberFormat`. با پنهان شدن زبانه بازی متوقف می‌شود. `prefers-reduced-motion` لرزش دوربین را خاموش می‌کند.

## ۱۶. پیکربندی
تنظیم محیطی ندارد؛ پورت در `run-web.bat` است.

## ۱۷. راه‌اندازی
`shell.start()` ← دریافت `assets.json`، `strings.json`، shader، مدل و صدا ← `main()` در `game.js` ← ساخت `WebRenderer` و `GameSession` ← حلقه‌ی `requestAnimationFrame`. صفحه‌ی لوگو ۱.۵ ثانیه پس از بارگذاری محو می‌شود. مرورگر صدا را تا اولین لمس یا کلید کاربر پخش نمی‌کند.

## ۱۸. تست
قواعد و صحنه با همان تست‌های JUnit اندروید آزموده می‌شوند. لایه‌ی وب تست خودکار ندارد و در مرورگر دستی بررسی می‌شود.

## ۱۹. Build و استقرار
`run-web.bat build` پوشه‌ی کامل سایت را در `Release/Web/` می‌سازد.

## ۲۰. موجودیت‌های پایه
ندارد.

## ۲۱. تفاوت‌های عمدی

| تفاوت | دلیل | فایل |
|---|---|---|
| build وب پروژه‌ی Gradle جداست | ساخت اندروید به TeaVM وابسته نشود | `web/settings.gradle.kts` |
| کنترل با صفحه‌کلید | کامپیوتر صفحه‌ی لمسی ندارد | `shell.js` |

## ۲۲. شکاف‌های شناخته‌شده

| شکاف | اثر | راه‌حل پیشنهادی |
|---|---|---|
| میزبانی عمومی ندارد | فقط روی همین کامپیوتر اجرا می‌شود | GitHub Pages یا هر میزبان فایل ثابت |
| روی گوشی واقعی آزموده نشده | سرعت و لمس تأیید نشده | آزمایش پس از میزبانی |
| آفلاین نیست | بدون سرور باز نمی‌شود | service worker |

## ۲۳. تاریخچه‌ی تغییرات مهم

| تاریخ | تغییر | breaking؟ |
|---|---|---|
| 2027-01-01 | نسخه‌ی اول وب | خیر |
