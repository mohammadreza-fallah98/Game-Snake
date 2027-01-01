# Fantasy Snake / Android — معماری فنی

> آخرین به‌روزرسانی: 2027-01-01 · استک: Android (Java) + OpenGL ES 2.0 + Blender

## فهرست
۰-الف نمودار · ۰-ب پورت‌ها · ۰-ج فایل‌های build · ۹ Stack · ۱۰ پوشه‌ها · ۱۱ الگوها · ۱۲ API · ۱۳ امنیت · ۱۴ داده · ۱۵ Cross-cutting · ۱۶ پیکربندی · ۱۷ راه‌اندازی · ۱۸ تست · ۱۹ Build · ۲۰ موجودیت‌های پایه · ۲۱ تفاوت‌ها · ۲۲ شکاف‌ها · ۲۳ تاریخچه

## ۰-الف. خلاصه‌ی فنی و نمودار کلی

| لایه | فناوری | نسخه | نقش |
|---|---|---|---|
| زبان | Java (سطح 1.8) | JDK 21 برای build | کل برنامه |
| رسم | OpenGL ES | 2.0 | صحنه‌ی سه‌بعدی |
| مدل‌سازی | Blender + Python | 5.2.2 | تولید مدل‌ها در زمان توسعه |
| صدا | SoundPool | اندروید | جلوه‌ها و موسیقی |
| ساخت صدا | Python (کتابخانه‌ی استاندارد) | 3 | تولید فایل‌های WAV در زمان توسعه |
| ذخیره | SharedPreferences | — | رکورد هر سطح، سطح و قطع صدا |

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

    EIT["ایتا<br/>eitaa-web-app.js و میزبان برنامک"]

    BL -->|"فایل‌های .mesh"| AS
    SND -->|"فایل‌های WAV"| AS
    AND -->|"ورودی و به‌روزرسانی"| CORE
    JS -->|"ورودی و به‌روزرسانی"| CORE
    AND -->|"خواندن"| AS
    SRV -->|"ارسال فایل‌ها با HTTP"| JS
    AS -->|"کپی هنگام build"| SRV
    AND -->|"ذخیره‌ی رکورد"| PREF
    JS -->|"ذخیره‌ی رکورد"| LS

    EIT <-->|"رویدادهای برنامک"| JS

    class BL,SND,EIT client
    class CORE,AS,AND,JS,SRV app
    class PREF,LS data
    style AND stroke:#1d4ed8,stroke-width:4px
```

## ۰-ب. پورت‌ها و نحوه‌ی بالا آمدن

| جزء | محیط | پورت | آدرس | محل تنظیم |
|---|---|---|---|---|
| اپ اندروید | همه | ندارد — آفلاین است | — | — |

## ۰-ج. فایل‌های build و ساخت

| فایل | چه می‌کند | ورودی | خروجی | نکته |
|---|---|---|---|---|
| `settings.gradle.kts` · `build.gradle.kts` · `app/build.gradle.kts` | تعریف build اندروید | task مثل `:app:assembleDebug` | `app/build/outputs/apk/` | Gradle wrapper ندارد؛ Gradle نصب‌شده لازم است |
| `tools/gradle/mirror.init.gradle` | مخزن Google را از mirror هم می‌خواند | آرگومان `-I` به Gradle | — | فقط وقتی `dl.google.com` جواب نمی‌دهد |
| `deploy-android.bat` | نسخه را از `versionName` می‌خواند، SDK و JDK و Gradle را پیدا می‌کند، APK می‌سازد و در `Release/APK/` ذخیره می‌کند؛ اگر گوشی وصل باشد نصب و اجرا می‌کند | ندارد (دوبار کلیک) | `Release/APK/fantasy-snake-debug-<تاریخ>-<نسخه>.apk` | با کلید debug امضا می‌شود و برای انتشار نیست؛ چیزی را از گوشی حذف نمی‌کند |
| `run-web.bat` | نسخه‌ی وب را می‌سازد و اجرا می‌کند (`ARCHITECTURE_Web.md`) | `build` (اختیاری) | `Release/Web/` | برنامه‌ی اندروید را تغییر نمی‌دهد |
| `tools/android/find_sdk.ps1` | پوشه‌ی Android SDK را پیدا می‌کند: `ANDROID_HOME`، `local.properties`، `fallah.config.json`، مسیر پیش‌فرض | ندارد | مسیر SDK | کمکی `deploy-android.bat` |
| `tools/icon/make_icons.py` | آیکون‌های برنامه (معمولی، گرد، adaptive)، لوگوی داخل بازی و دو تصویر صفحه‌ی شروع را می‌سازد؛ به Pillow نیاز دارد | `Resource/logo.jpg` (مربع بدون قاب: آیکون و لوگو) و `Resource/logo main.jpg` (مربع قاب‌دار: صفحه‌ی شروع) | `res/mipmap-*` و `res/drawable-nodpi/` (`logo`، `splash_logo`، `splash_back`) | `Resource/` در `.gitignore` است؛ خروجی‌ها commit می‌شوند |
| `tools/audio/make_sounds.py` | همه‌ی صداها را می‌سازد | پوشه‌ی خروجی (اختیاری) | `res/raw/*.wav` | صداها را دستی ویرایش نکنید |
| `tools/blender/make_models.py` | همه‌ی مدل‌ها را می‌سازد و export می‌کند | پوشه‌ی assets، مسیر `.blend`، مسیر PNG | `*.mesh`، `.blend`، تصویر پیش‌نمایش | مدل‌ها را دستی ویرایش نکنید؛ همین اسکریپت منبع آن‌هاست |

## ۹. Stack و نسخه‌ها

| مورد | نسخه | محل |
|---|---|---|
| Android Gradle Plugin | 8.5.0 | `build.gradle.kts` |
| Kotlin plugin (کدی به Kotlin نیست) | 1.9.24 | `build.gradle.kts` |
| Gradle استفاده‌شده | 9.1.0 | نصب محلی |
| compileSdk / targetSdk / minSdk | 34 / 34 / 24 | `app/build.gradle.kts` |
| buildTools | 35.0.0 | `app/build.gradle.kts` |
| androidx core-ktx / appcompat (فعلاً استفاده نمی‌شوند) | 1.13.1 / 1.7.0 | `app/build.gradle.kts` |
| JUnit (فقط تست) | 4.13.2 | `app/build.gradle.kts` |

## ۱۰. ساختار پوشه‌ها

```
app/src/main/java/com/fantasy/snake/
  MainActivity.java   ترکیب view ها و اتصال رشته‌ها
  game/               قواعد؛ بدون import اندروید
  scene/              دوربین، مسیر بدن، چیدمان صحنه، ذرات؛ بدون import اندروید
  render/             OpenGL: shader، mesh، renderer
  ui/                 HUD، دکمه‌ها، انتخاب پیکربندی EGL
  audio/              پخش صدا با SoundPool
app/src/main/assets/  models/*.mesh و shaders/*.vert|frag
app/src/main/res/raw/ صداها (WAV)
app/src/test/         تست‌های JVM
tools/                blender/، audio/، android/ و gradle/
deploy-android.bat    build و نصب روی گوشی
Resource/             فایل .blend (در git نیست)
```

جهت وابستگی: `ui` و `render` ← `scene` ← `game`. دو پوشه‌ی `scene` و `game` عمداً Java خالص‌اند تا بدون گوشی تست شوند.

## ۱۱. الگوی هر لایه

### ۱۱-۱. منطق (`game/`)
- حالت فقط در `SnakeGame` است (`READY`، `PLAYING`، `PAUSED`، `GAME_OVER`) و با `update(seconds)` جلو می‌رود؛ خروجی آن `List<GameEvent>` است.
- آیتم‌ها جدا از خوراکی‌اند: `ItemField` ظاهر شدن، حرکت و انقضا را مدیریت می‌کند و زمین را فقط از رابط `ItemField.Board` می‌شناسد؛ اثرها در `Effects` و عددهای هر نوع در `ItemType` و `Difficulty` هستند.
- ترتیب هر فریم: زمان اثرها ← حرکت و ظاهر شدن آیتم‌ها ← مار دشمن (`Rival`) ← برخورد آیتم متحرک با سر ← قدم‌های مار (حرکت، سپس خوردن، سپس آیتم).
- `steer` فرمان مطلق نمای بالاست (پیچ، جهش یا ترمز)؛ `turn` فقط پیچ است. جهش ضریب فاصله‌ی قدم و ترمز توقف زمان قدم است؛ هر دو پیشرفت قدم جاری را حفظ می‌کنند تا سر نپرد.
- رویدادهای ورودی‌ها هم با `update` بعدی تحویل داده می‌شوند.
- `Rival` خانه‌هایش را خودش دارد و با `BodyPath` دوم رسم می‌شود؛ هنگام افزودن چیزی تازه به برد، `SnakeGame.isEmpty` باید آن را ببیند.
- برای تست، `setSpawning` و `place` فقط داخل همان package در دسترس‌اند.
- خانه‌ها **بازنشده** (unwrapped) نگه داشته می‌شوند و برای برخورد با `Cell.wrapped` تبدیل می‌شوند؛ به این دلیل میان‌یابی و دوربین هنگام عبور از لبه پرش ندارند.
- تصادف فقط از `Random` تزریق‌شده می‌آید تا تست تکرارپذیر باشد.

### ۱۱-۲. صحنه (`scene/`)
- در `PAUSED` زمان جلوه‌ها صفر می‌شود ولی دوربین به‌روز می‌ماند تا تغییر نما کار کند؛ `MainActivity.onPause` بازی را متوقف می‌کند.
- مسیر یک فریم: `GameSession.update` ← `SnakeGame.update` ← `BodyPath.update` ← `CameraRig.update` ← `SceneComposer.compose`.
- آیتم متحرک بین خانه‌ی قبلی و فعلی میان‌یابی می‌شود (`Item.moveProgress`).
- `HudState` تغییرناپذیر است و در چهار گروه `Tally`، `Powers`، `Notice` و `Radar` بسته‌بندی می‌شود.
- `SceneComposer` سه `DrawList` می‌سازد: `solids` (نوردیده)، `decals` (شفافیت معمولی) و `glows` (افزایشی). آیتم‌ها بازاستفاده می‌شوند تا هر فریم زباله‌ی حافظه ساخته نشود.
- جهان دوره‌ای است: هر شیء پیش از رسم با `CameraRig.wrapX/wrapZ` به نزدیک‌ترین تکرار مرکز دید برده می‌شود.
- `BodyPath` پیچ‌ها را گرد می‌کند و موج مارپیچ را بر حسب مسافت طی‌شده می‌دهد؛ موج به زمین چسبیده است.
- گذار بین دو نما روی زاویه، فاصله و هدف میان‌یابی می‌شود (نه روی مختصات چشم) تا دوربین هیچ‌وقت عمودی و تبهگن نشود.

### ۱۱-۳. رسم (`render/`)
- ترتیب رسم: آسمان (بدون depth) ← زمین ← `solids` ← `decals` ← `glows` ← ذرات.
- مختصات مدل: `-Z` جلو، `+Y` بالا، یک واحد = یک خانه.
- قالب `.mesh` (little-endian): `"SMSH"`، `uint16` نسخه، `uint16` رزرو، `uint32` تعداد رأس، `uint32` تعداد index؛ هر رأس ۲۸ بایت (موقعیت، نرمال، رنگ RGBA)؛ index از نوع `uint16`.
- **آلفای رنگ رأس** شفافیت نیست؛ سهم رنگ متغیر (`tint`) است. به همین دلیل بدن رنگ عوض می‌کند ولی چشم و شاخ ثابت می‌مانند.

### ۱۱-۴. UI و رشته‌ها
- همه‌ی حالت بازی فقط روی رشته‌ی GL تغییر می‌کند؛ UI ورودی را با `GLSurfaceView.queueEvent` می‌فرستد.
- رشته‌ی GL برای UI یک `HudState` تغییرناپذیر می‌فرستد.
- چیدمان ریشه `LTR` است چون دکمه‌های چپ و راست فیزیکی‌اند.
- `SettingsDialog` یک `AlertDialog` است (جهت آن از زبان گوشی می‌آید)؛ نتیجه با `IntConsumer` برمی‌گردد و سطح تازه با `queueEvent` به `GameSession.setDifficulty` داده می‌شود.

### ۱۱-۵. افزودن یک مدل تازه
۱. تابع سازنده را در `make_models.py` بنویسید و به `MODELS` اضافه کنید.
۲. اسکریپت را اجرا کنید:

```
blender -b --factory-startup -P tools/blender/make_models.py -- app/src/main/assets/models Resource/blender/snake_models.blend preview.png
```

۳. مقدار `{X}("{file}")` را به `MeshId` اضافه کنید و آن را در `SceneComposer` رسم کنید. `MeshDataTest` فایل تازه را خودکار بررسی می‌کند.

**Files:** `scene/MeshId.java` · `scene/MeshData.java` · `tools/blender/make_models.py`

### ۱۱-۷. افزودن یک آیتم تازه
۱. مقدار تازه در `game/ItemType` (نوع، عدد، عمر، سرعت، رنگ) و در فهرست وزن‌دار `ItemField` ← ۲. اثرش در `SnakeGame.interact/apply` ← ۳. مدل در `make_models.py` و `MeshId.of` ← ۴. نام و توضیح در هر دو `strings.xml` و `ui/ItemText` ← ۵. تست در `ItemRulesTest`.

**Files:** `game/ItemType.java` · `game/ItemField.java` · `game/Effects.java` · `ui/ItemText.java`

### ۱۱-۶. صدا
- تصمیم «چه صدایی، کِی» در `scene/SoundCues` است (Java خالص و تست‌شده)؛ `audio/GameAudio` فقط اجرا می‌کند و فقط از رشته‌ی UI صدا زده می‌شود.
- همه‌چیز با `SoundPool` پخش می‌شود؛ موسیقی با `loop = -1`. هر فایل باید 16-bit mono و بازشده‌اش کمتر از ۱ مگابایت باشد.
- موسیقی فقط وقتی پخش می‌شود که خواسته شده، بارگذاری شده، صدا وصل و برنامه جلوی کاربر باشد.
- افزودن صدا: تابع سازنده در `make_sounds.py` ← مقدار تازه در `SoundCues.Sound` ← بارگذاری در `GameAudio`.

**Files:** `scene/SoundCues.java` · `audio/GameAudio.java` · `tools/audio/make_sounds.py`

### ۱۱-۸. مرحله‌ها و محیط‌ها
- `game/Stage` قواعد عددی هر مرحله و `game/Arena` اندازه‌ی زمین و محاسبات دوره‌ای را می‌دهد؛ هیچ جا اندازه‌ی ثابت فرض نشود (`game.arena()`).
- `BodyPath`، `CameraRig` و `SceneComposer` اندازه را از `Arena` می‌گیرند؛ فاصله‌ی دوربین بالا با تغییر زمین دوباره حساب می‌شود.
- `scene/Theme` ظاهر هر مرحله است (رنگ‌ها، طرح زمین، نور، مدل‌ها)؛ `GameRenderer` آن را به uniformهای `ground.frag`، `sky.frag` و `lit.frag` می‌دهد. مدل‌های `prop_*` و `obstacle_*` سفیدند و رنگ محیط می‌گیرند.
- طرح‌های زمین باید دوره‌ای به اندازه‌ی زمین باشند تا روی مرز درز نیفتد.
- افزودن مرحله: `Stage.COUNT`، یک `Theme`، نام در هر دو `strings.xml` و `ui/StageText`.

**Files:** `game/Stage.java` · `game/Arena.java` · `scene/Theme.java` · `ui/StageText.java`

### ۱۱-۹. موجودات متحرک
`Rival` (کبری) و `Badger` (گورکن) کلاس جدا دارند چون قاعده‌ی برخوردشان با آیتم‌ها فرق دارد. گورکن به سمت شکار می‌رود و تنها موجودی است که روی بدن مار بازیکن می‌پرد؛ برش بدن از همان `shrink` انجام می‌شود تا میان‌یابی دم درست بماند.

**Files:** `game/Rival.java` · `game/Badger.java`

## ۱۲. قرارداد API
ندارد.

## ۱۳. امنیت
برنامه هیچ مجوز اندرویدی و دسترسی شبکه ندارد و داده‌ی شخصی جمع نمی‌کند.

## ۱۴. داده
SharedPreferences با نام `snake`: `best_score_1` تا `best_score_5` (رکورد هر سطح)، `level` (سطح)، `stage` (محل ادامه)، `unlocked_stage` و `muted` (قطع صدا) و `language` (پیش‌فرض `fa`؛ خالی = زبان گوشی، `en`). کلید قدیمی `best_score` رکورد سطح ۳ حساب می‌شود.

## ۱۵. Cross-cutting
- **زبان:** `res/values/strings.xml` (انگلیسی) و `res/values-fa/strings.xml`. انتخاب کاربر در `MainActivity.attachBaseContext` با `ui/AppLanguage` اعمال می‌شود (`Locale.setDefault` برای اعداد)؛ با تغییر زبان، `recreate` می‌شود و `GameSession` با `onRetainNonConfigurationInstance` حفظ می‌ماند. تقسیم زبان در app bundle خاموش است.
- **دسترس‌پذیری:** دکمه‌ها `contentDescription` دارند؛ اگر انیمیشن‌های سیستم خاموش باشند لرزش دوربین حذف می‌شود.
- **لبه‌ی صاف:** MSAA ×4 با fallback.

شناسه نصب و انتشار اندروید در app/build.gradle.kts برابر com.asra.marestan است. namespace کد Java همچنان com.fantasy.snake است.

## ۱۶. پیکربندی
تنظیمات کاربر وجود ندارد؛ اعداد قابل تنظیم ثابت‌های کلاس‌اند:

| موضوع | محل |
|---|---|
| اندازه‌ی برد، کمترین طول، زنجیره، جایزه‌ی طلایی | `game/SnakeGame.java` |
| سرعت و تعداد خطر هر سطح | `game/Difficulty.java` |
| امتیاز، عمر، سرعت و رنگ آیتم‌ها | `game/ItemType.java` |
| فاصله‌ی ظاهر شدن و مدت قدرت‌ها | `game/ItemField.java` · `game/Effects.java` |
| زاویه و فاصله‌ی دوربین‌ها | `scene/CameraRig.java` |
| دامنه و طول موج مارپیچ | `scene/BodyPath.java` |

## ۱۷. راه‌اندازی
`MainActivity.onCreate` (در باز شدن تازه، صفحه‌ی لوگو ۱.۵ ثانیه روی همه‌چیز می‌ماند): خواندن رکورد ← ساخت `GameSession` ← `GLSurfaceView` (نسخه‌ی ES و EGL پیش از `setRenderer`) ← افزودن HUD و دکمه‌ها. منابع GPU در `onSurfaceCreated` ساخته می‌شوند.

## ۱۸. تست

```
gradle :app:testDebugUnitTest
```

۸۸ تست JVM برای قواعد، مرحله‌ها، آیتم‌ها و سطح‌ها، جهش و ترمز و مار دشمن، مسیر بدن، دوربین، ماتریس‌ها، فایل‌های مدل و صدا، انتخاب صدا و معنای ورودی‌ها. نام‌گذاری: `subject_expectedBehaviour`. رسم OpenGL و لایه‌ی UI تست خودکار ندارند (§۲۲).

## ۱۹. Build و استقرار

راه معمول دوبار کلیک روی `deploy-android.bat` است. برای اجرای دستی در PowerShell (اگر Gradle در PATH است):

```
$env:ANDROID_HOME = 'C:\Android\Sdk'
gradle -I tools/gradle/mirror.init.gradle :app:assembleDebug
```

- خطای `Unable to establish loopback connection` در Java: متغیر `JAVA_TOOL_OPTIONS` را روی `-Djdk.net.unixdomain.tmpdir=<یک پوشه‌ی کوتاه موجود>` بگذارید.
- نسخه‌ی قابل نصب در `Release/APK/` نگه داشته می‌شود و با کلید debug امضا شده است؛ برای انتشار کلید release لازم است.

## ۲۰. موجودیت‌های پایه
ندارد.

## ۲۱. تفاوت‌های عمدی

| تفاوت | دلیل | فایل |
|---|---|---|
| سورس در ریشه است نه پوشه‌ی `Android/` | ساختار پروژه‌ی موجود | `app/` |
| Java و OpenGL ES خام، بدون موتور بازی | پروژه Java بود و وابستگی تازه اضافه نشد | `render/` |
| `Mat4` اختصاصی به‌جای `android.opengl.Matrix` | تست روی JVM | `scene/Mat4.java` |

## ۲۲. شکاف‌های شناخته‌شده

| شکاف | اثر | راه‌حل پیشنهادی |
|---|---|---|
| هنوز روی گوشی یا شبیه‌ساز اجرا نشده | حس کنترل، کارایی و ظاهر HUD تأیید نشده | نصب APK و آزمون دستی |
| صداها شنیده و روی گوشی آزموده نشده‌اند | بلندی و حلقه‌ی موسیقی تأیید نشده | آزمون روی گوشی |
| تعادل آیتم‌ها و سطح‌ها با بازیکن واقعی سنجیده نشده | ممکن است سخت یا آسان باشد | بازی کردن و تنظیم عددهای §۱۶ |
| HUD و صفحه‌ی تنظیمات دیده نشده‌اند | هم‌پوشانی احتمالی روی صفحه‌های کوچک | آزمون روی گوشی |
| Gradle wrapper ندارد | Gradle 9.1 باید روی سیستم باشد | افزودن wrapper |
| `targetSdk` برابر 34 و دو کتابخانه‌ی قدیمی بی‌استفاده | هشدار lint | به‌روزرسانی جداگانه |

## ۲۳. تاریخچه‌ی تغییرات مهم

| تاریخ | تغییر | breaking؟ |
|---|---|---|
| 2027-01-01 | نسخه‌ی وب کنار اندروید؛ پوشه‌های `game/` و `scene/` مشترک شدند و نباید import اندروید بگیرند | خیر |
| 2026-12-27 | آیکون و لوگو از تصویر بدون قاب؛ صفحه‌ی شروع با مربع قاب‌دار روی پس‌زمینه‌ی مات | خیر |
| 2026-12-25 | آیکون و لوگوی اختصاصی برنامه | خیر |
| 2026-12-25 | انتخاب زبان در برنامه و گورکن عسل‌خوار | خیر |
| 2026-12-25 | ۲۰ مرحله‌ی زمان‌دار، زمین متغیر، مانع ثابت، محیط‌ها و رادار ثابت | خیر |
| 2026-12-25 | جهش و ترمز در نمای بالا و مار دشمن | خیر |
| 2026-12-25 | شیشه‌های جادویی، خطرها، جایزه‌های متحرک، پنج سطح و تنظیمات؛ رکورد هر سطح جدا | خیر |
| 2026-12-25 | افزودن توقف و `deploy-android.bat` | خیر |
| 2026-12-25 | افزودن صدا و دکمه‌ی قطع و وصل | خیر |
| 2026-12-25 | رسم دوبعدی `Canvas` با بازی سه‌بعدی، دو نما و مدل‌های Blender جایگزین شد | خیر (فقط داده‌ی محلی) |
