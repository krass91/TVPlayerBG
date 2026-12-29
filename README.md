# TVPlayerBG 📺

**🇧🇬 Български** · [🇬🇧 English ↓](#-english)

**Модерен IPTV плейър за Android TV, Amazon Fire TV Stick, таблет и телефон** — на **български и английски език**, с красив интерфейс, жива картина, вградена направо в началния екран, 4K канали с картина и звук, многоканален ТВ гид, архив за връщане на предавания и запис (DVR).

> 📦 **Готови APK за инсталиране** (Android 7.0+, arm64-v8a / armeabi-v7a / x86_64, ~74 MB):
>
> | APK | За какво |
> |---|---|
> | **[TVPlayerBG-1.6.0.apk](TVPlayerBG-1.6.0.apk)** | **За всички устройства — Android TV, Amazon Fire TV Stick, таблет и телефон.** Нов: избор на език **Български / English**; включва всички поправки за Fire TV, EPG от локален файл и DVR запис. |
> | [TVPlayerBG-1.5.1.apk](TVPlayerBG-1.5.1.apk) | Стара версия — само на български (Android TV). |
> | [TVPlayerBG-1.5.3.apk](TVPlayerBG-1.5.3.apk) | Стара версия — само на български (Amazon Fire TV Stick). |
>
> 🖼️ **Рекламни и чисти снимки:** папка [screenshots/](screenshots/)
>
> 📄 Пълна техническа документация: [docs/README_FULL.md](docs/README_FULL.md) · Рекламен текст: [docs/PROMO_TEXT.md](docs/PROMO_TEXT.md) · **English description:** [English](#-english)

![TVPlayerBG — модерен IPTV плейър за България](screenshots/promo_00_cover.png)

---

## 📲 Сваляне през Downloader (Fire TV / Android TV)

Инсталирайте **Downloader** (by AFTVnews) от Amazon Appstore / Google Play, отворете полето за URL и въведете адреса:

| Какво | URL за Downloader |
|---|---|
| **APK (приложение)** | `https://github.com/krass91/TVPlayerBG/releases/download/v1.6.0/TVPlayerBG-1.6.0.apk` |
| **Изходен код (ZIP)** | `https://github.com/krass91/TVPlayerBG/releases/download/v1.6.0/TVPlayerBG-1.6.0-source.zip` |
| **Целият GitHub клон (ZIP)** | `https://github.com/krass91/TVPlayerBG/archive/refs/heads/main.zip` |

Натиснете **Go** → изчакайте изтеглянето → **Install** (при първо инсталиране разрешете „Инсталиране от неизвестни източници“). За кода: след изтегляне на ZIP файла го отворете с файлов мениджър (или го копирайте на компютър и го разархивирайте).

> 🔐 SHA-256 на `TVPlayerBG-1.6.0.apk`: `D5D77C399EAD86C8C3496E38CB5EE186E5678AAFC94B87A5AA7955DE4F4D97D5`

---

## 🆕 Новини във версия 1.6.0

- 🌍 **Избор на език: Български / English.** В **Настройки → Интерфейс** има карта **„Език“** с два бутона — **Български** и **English**. Промяната се прилага **веднага**, без рестартиране, и се запазва за следващото стартиране. Целият интерфейс — начален екран, канали, ТВ гид, архив, източници, настройки, съобщения за грешки и зареждане — е преведен на английски. При чисто нова инсталация на устройство с език, различен от български, приложението стартира автоматично на английски.
- 📱 **Един APK за всички устройства.** Версия 1.6.0 обединява стабилната Android TV версия (1.5.1) и поправките за Amazon Fire TV Stick (1.5.2 / 1.5.3):
  - вграден файлов браузър, когато устройството няма системен избор на файлове (Fire TV и TV кутии без файлов мениджър);
  - разрешения и достъп до файлове („Достъп до файлове“ в Настройки → Данни);
  - управление с дистанционното без автоматична клавиатура (OK върху поле, за да пишете);
  - **EPG гид от локален файл** (`.xml` / `.xml.gz`);
  - **запис (DVR)** на текущото предаване и списък със записи;
  - бутоните **|<< / >>|** (Rewind / Fast Forward) на Fire TV дистанционното.
- 📦 Всички стари версии (1.5.1 и 1.5.3) остават в хранилището за съвместимост.

---

## 📸 Снимки

| Начало — живата картина е вградена в интерфейса | 4K канали по категории |
|---|---|
| ![Начало](screenshots/promo_01_home.png) | ![Канали](screenshots/promo_02_channels.png) |
| **4K канал на цял екран** | **Многоканален ТВ гид** |
| ![4K на цял екран](screenshots/promo_03_fullscreen_4k.png) | ![ТВ гид](screenshots/promo_04_tv_guide.png) |
| **Архив и връщане назад** | **ТВ гид следва избрания канал** |
| ![Архив](screenshots/promo_05_archive.png) | ![ТВ гид — избран канал](screenshots/05_tv_guide_current_channel.png) |

Чисти снимки (без надписи): [Начало](screenshots/01_home.png) · [Канали](screenshots/02_channels.png) · [4K цял екран](screenshots/03_fullscreen_4k.png) · [ТВ гид](screenshots/04_tv_guide.png) · [Архив — списък](screenshots/06_archive_list.png) · [Архив — плейър](screenshots/07_archive_player.png)

### 🇬🇧 Снимки на английския интерфейс

Цялата папка: [screenshots/en/](screenshots/en/) — чисти снимки и рекламни карти (English promo cards).

| Home (EN) | Channels 4K (EN) |
|---|---|
| ![Home EN](screenshots/en/01_home.png) | ![Channels EN](screenshots/en/02_channels.png) |
| **4K fullscreen (EN)** | **TV guide (EN)** |
| ![Fullscreen EN](screenshots/en/03_fullscreen_4k.png) | ![TV guide EN](screenshots/en/04_tv_guide.png) |
| **Archive player (EN)** | **Language: Български / English** |
| ![Archive EN](screenshots/en/07_archive_player.png) | ![Language EN](screenshots/en/08_language.png) |

---

## 🌍 За чуждия пазар

- **English UI** — цялият интерфейс е преведен на английски (410+ низа, дати, съобщения за грешки). При **чисто нова инсталация** на устройство с език различен от български приложението стартира автоматично на **английски**; при съществуваща инсталация остава български, докато не изберете English от **Настройки → Интерфейс → Език**.
- **English promo kit** — рекламни карти с английски надписи: [screenshots/en/promo_00_cover.png](screenshots/en/promo_00_cover.png), [promo_01_home.png](screenshots/en/promo_01_home.png), [promo_02_channels.png](screenshots/en/promo_02_channels.png), [promo_03_fullscreen_4k.png](screenshots/en/promo_03_fullscreen_4k.png), [promo_04_tv_guide.png](screenshots/en/promo_04_tv_guide.png), [promo_05_archive.png](screenshots/en/promo_05_archive.png), [promo_06_language.png](screenshots/en/promo_06_language.png).
- **English promo text** — готови текстове за Telegram и групи: [docs/PROMO_TEXT.md](docs/PROMO_TEXT.md).

---

## ✨ Какво може приложението

- 🌍 **Български и английски интерфейс** — превключване с един бутон в **Настройки → Интерфейс**, веднага и без рестартиране.
- 📃 **Три вида източници:** M3U плейлист (по URL, файл от устройството или поставен текст), **MAG Stalker** портал (Portal URL + MAC) и **Xtream Codes** (сървър, потребител, парола).
- 🖼️ **Жива картина в интерфейса:** избраният канал се вижда и чува направо в началния екран — в панел **вдясно** на TV/таблет (на телефон — отгоре), докато разглеждате. При избор на друг канал картината и звукът се сменят автоматично.
- 📺 **4K / HEVC / HDR канали с картина и звук:** хардуерно декодиране през SurfaceView, вградени **FFmpeg аудио** (AC-3, E-AC-3, DTS, DTS-HD, TrueHD, MP2/MP3) и **dav1d AV1** декодери, плюс автоматичен **MPV** fallback при нужда.
- 🗓️ **Многоканален ТВ гид:** грид с колона канали, 24-часова линия, програмни блокове, линия „сега“ и детайлна лента. **Следва избраната категория**, отваря се директно на канала, който гледате, и маркира избрания канал с **бял контур**. EPG от XMLTV URL, локален файл (`.xml` / `.xml.gz`), Xtream `xmltv.php` или Stalker.
- ⏪ **Архив (catch-up):** за канали, за които сървърът пази записи (Xtream `tv_archive`, Stalker `tv_archive`, M3U с `catchup` тагове) — списък на предаванията + медиа плейър с прогрес, **−10/+10 сек**, пауза и бутон **„На живо“**.
- ⏺️ **Запис (DVR):** на цял екран — бутон **„Запис“** / **„Спри записа“**; записва живия поток като `.ts` файл на устройството; списък, възпроизвеждане и изтриване в **Настройки → Данни → „Записи (DVR)“**.
- 🎮 **Дистанционно и Android TV:** D-pad навигация, **CH+/CH−**, **0–9** за номер на канал, **MENU** — списък с канали, **GUIDE** — ТВ гид, **Back** — назад; контролите на цял екран се **скриват автоматично след 15 секунди** без натискане и остава само картината.
- ❤️ **Любими, история, търсене**, категории (чипове), продължи гледането, мини плейър, **вграден файлов браузър** за локални M3U и EPG файлове.
- 🎨 **Интерфейс** в модерен тъмен стил: странична навигация, hero изглед, стъклени карти и светещо лого **tvplayerbg**.

---

## 📃 Как работи с плейлиста (M3U / M3U8)

### 1. Добавяне на листата
Отворете **Източници → Добави източник → M3U плейлист**. Имате три начина:

| Начин | Какво да направите |
|---|---|
| **По URL** | Поставете адреса на листата (`.m3u`, `.m3u8`, gzip) — напр. `http://…/playlist.m3u8` |
| **Файл от устройството** | Изберете `.m3u` / `.m3u8` файл от паметта (на телефон/Google TV — системният избор; на Amazon Fire TV и TV кутии без файлов мениджър — вграденият файлов браузър с достъп до „Изтегляния“). При първо използване разрешете „Достъп до файлове“ (от **Настройки → Данни** или от самия браузър). |
| **Поставен текст** | Копирайте съдържанието на листата и го поставете в полето |

По избор добавете **EPG гид (URL или локален файл)** за този източник (XMLTV `.xml` / `.xml.gz`), след което натиснете **„Запази и зареди EPG“**. Ако не зададете EPG за източника, се използва глобалният адрес от **Настройки → Данни → EPG гид**.

### 2. Зареждане и категории
- Приложението изтегля листата (или я взима от кеша) и показва всички канали — **4097 канала** в примерната листа се зареждат за секунди.
- Групите от листата (`group-title` / `#EXTGRP`) стават **категории** — чипове като *Всички, 4K, HD, Новини, Спорт, Кино…*, по които филтрирате в **Начало** и **Канали**.
- Всеки канал получава лого (ако листата има `tvg-logo`), номер, име и група; можете да го добавите в **Любими** с ♥.
- Големите листи се пазят в частна папка на приложението и се обновяват с бутона **„Обнови“** в Канали или от Източници.

### 3. Гледане — картината е вградена в интерфейса
1. Отворите ли **Начало**, приложението автоматично пуска избрания канал в **панела вдясно** (на телефон — отгоре) — **със звук**.
2. Като местите фокуса/докоснете друг канал (в Начало, в категориите или в списъка), картината и звукът в панела се сменят към него — виждате и чувате какво дават, преди да го отворите на голям екран.
3. **„Гледай“ / OK** върху канал от който и да е списък (Начало, Канали, Любими, Търсене, ТВ гид) отваря канала **на цял екран**; ако вече върви като преглед, потокът продължава без рестарт.
4. На цял екран има бутони: **Канали** (списък), **ТВ гид**, **Архив** (ако каналът има архив), **Запис** (DVR), предишен/следващ канал, пауза, звук и режим на картината (Побиране / Разтягане / Пълно). След **15 секунди** без натискане контролите изчезват — остава само картината; всяко натискане ги връща.
5. На **Начало** бутоните са: **„Гледай сега“** (цял екран), ♥ (любим) и **„Цял екран“**.

### 4. ТВ гид (програмата)
- Отваря се от таба **ТВ гид** или с бутона **„ТВ гид“** на цял екран (или с копчето `GUIDE` на дистанционното).
- Показва **каналите от текущо избраната категория** (напр. само „4K“ или „Новини“), позиционира се **директно на канала, който гледате**, а неговият таб е с **бял контур**.
- Управление: **▲▼** канал, **◀▶** предаване, **OK** — гледай (ако предаването е минало и е в архива — „Гледай запис“), **CH+/CH−** — предишен/следващ ден, **Back** — затваряне.
- EPG съвпадение: по `tvg-id` / име на канал; поддържат се XMLTV файлове и Xtream `xmltv.php` / Stalker archive table.

### 5. Архив — връщане на предаване
- Ако сървърът на канала има архив (Xtream `tv_archive`, Stalker `tv_archive` или M3U с `catchup` / `catchup-source` / `catchup-days` тагове), на цял екран се появява бутон **„Архив“**.
- Списъкът показва завършилите предавания, които сървърът пази (дата, час, заглавие, описание). Изборът им пуска записа като медиа файл: прогрес бар, позиция/продължителност, **−10 сек / +10 сек**, пауза и **„На живо“** за връщане към ефира.
- В ТВ гида завършилите предавания в архива са с бутон **„Гледай запис“**.

### 6. Други източници (същата логика)
- **MAG Stalker:** Portal URL + MAC адрес (handshake, профил, genres, канали, `create_link`, архив).
- **Xtream Codes:** сървър, потребител, парола — категории, канали, EPG и архив (`timeshift`).

---

## 🎮 Дистанционно (TV)

| Бутон | Действие |
|---|---|
| D-pad / OK | Навигация, избор, отваряне на канал |
| **CH+ / CH−** (Page Up/Down) | Следващ / предишен канал (в ТВ гид — ден) |
| **0–9** | Въвеждане на номер на канал (OK потвърждава, Back отказва) |
| **MENU** | Списък с канали на цял екран |
| **GUIDE** | ТВ гид на цял екран |
| **Media Play/Pause** | Пауза / пускане |
| **\|<< / >>\|** (Rewind / Fast Forward, Fire TV) | Предишен / следващ канал (в архив — −10 / +10 сек) |
| **Back** | Затваря overlay / изход от цял екран |

---

## ⬇️ Инсталация

1. Изтеглете APK файла (от бутона **Code → Download ZIP**, през **Downloader** с URL по-горе или директно):
   - **[TVPlayerBG-1.6.0.apk](TVPlayerBG-1.6.0.apk)** — за Android TV, Amazon Fire TV Stick, таблет и телефон
   - стари версии: [1.5.1 за Android TV](TVPlayerBG-1.5.1.apk) · [1.5.3 за Fire TV Stick](TVPlayerBG-1.5.3.apk) (само на български)
2. Копирайте го на телевизора / телефона (USB, Google Drive, „Изпрати до TV“, Downloader и др.) и го отворете.
3. Ако Android поиска — разрешете „Инсталиране от неизвестни източници“.
4. Инсталирайте и отворете **TVPlayerBG**. На Android TV приложението се появява в лентата с приложения с банер и икона.
5. За английски интерфейс: **Настройки → Интерфейс → Език → English**.

> ℹ️ Приложението **не съдържа** вградени канали или плейлисти — вие добавяте свои собствени източници.

---

## 🛠 Технологии и структура

| Компонент | Използвано |
|---|---|
| Език | Kotlin + Jetpack Compose (Material 3) |
| Видео плейър | AndroidX Media3 / ExoPlayer 1.8.0 + FFmpeg audio и dav1d AV1 decoder разширения |
| Fallback плейър | libmpv (`io.github.abdallahmehiz:mpv-android-lib 0.1.12`) |
| HTTP | OkHttp (MAG/Referer/Cookie заглавки) |
| Android | minSdk 24 (7.0), targetSdk 36, compileSdk 37 |
| ABI | arm64-v8a, armeabi-v7a, x86_64 |
| Build | Gradle 9.7.1, AGP 9.1.0, Kotlin/Compose plugin 2.4.20, JDK 21 |
| Езици на интерфейса | Български (по подразбиране), English |

```
TVPlayerBG/
├─ TVPlayerBG-1.6.0.apk        APK за Android TV, Fire TV Stick, таблет и телефон (BG + EN)
├─ TVPlayerBG-1.5.1.apk        стара версия за Android TV (BG)
├─ TVPlayerBG-1.5.3.apk        стара версия за Amazon Fire TV Stick (BG)
├─ app/
│  ├─ src/main/java/com/tvplayerbg/app/
│  │  ├─ AppController.kt       състояние, възпроизвеждане, преглед, архив, запис
│  │  ├─ player/                MpvEngine.kt, TvRenderersFactory.kt, RecordingManager.kt
│  │  ├─ net/                   M3U, Stalker, Xtream клиенти, EPG
│  │  ├─ repo/                  SourceRepository (канали, EPG, архив)
│  │  ├─ store/                 Prefs
│  │  ├─ util/                  AppText.kt / EnStrings.kt (превод BG→EN), StorageAccess, LocaleHelper
│  │  └─ ui/                    Home, Channels, GuideGrid, PlayerUi, TvOverlays, Settings…
│  ├─ src/main/res/             шрифтове (DM Sans, Montserrat Bold), лога, layout
│  ├─ libs/                     FFmpeg/dav1d decoder AAR файлове
│  └─ keystore/                 тестов release ключ (tvplayerbg-release.jks)
├─ tests/mock_iptv_server.py    локален тестов сървър (M3U, Xtream, Stalker, EPG, архив)
├─ tools/                       generate_brand.py, make_promo.py
├─ screenshots/                 чисти и рекламни снимки
└─ docs/                        пълна документация и рекламен текст (BG + EN)
```

### Билд от кода

```powershell
$env:JAVA_HOME = "<път до JDK 21>"
.\gradlew.bat assembleRelease
# резултат: app\build\outputs\apk\release\app-release.apk
```

Подписването използва тестовия ключ в `app/keystore/tvplayerbg-release.jks` (парола `tvplayerbg2026`, alias `tvplayerbg`) — сменете го с ваш собствен ключ, ако публикувате в Google Play.

---

## 📄 Лиценз

Личен проект. Ползвайте свободно, но без гаранции. Приложението не съдържа канали, плейлисти или съдържание — всички източници се добавят от потребителя.

---
---

# 🇬🇧 English

# TVPlayerBG 📺

**A modern IPTV player for Android TV, Amazon Fire TV Stick, tablets and phones** — available in **Bulgarian and English**, with a beautiful dark interface, a live preview built right into the home screen, 4K channels with picture and sound, a multi-channel TV guide, catch-up archive and DVR recording.

> 📦 **Ready-to-install APKs** (Android 7.0+, arm64-v8a / armeabi-v7a / x86_64, ~74 MB):
>
> | APK | Description |
> |---|---|
> | **[TVPlayerBG-1.6.0.apk](TVPlayerBG-1.6.0.apk)** | **For all devices — Android TV, Amazon Fire TV Stick, tablet and phone.** New: **Български / English** language selector; includes all Fire TV fixes, EPG from a local file and DVR recording. |
> | [TVPlayerBG-1.5.1.apk](TVPlayerBG-1.5.1.apk) | Older version — Bulgarian only (Android TV). |
> | [TVPlayerBG-1.5.3.apk](TVPlayerBG-1.5.3.apk) | Older version — Bulgarian only (Amazon Fire TV Stick). |
>
> 🖼️ **Promo and clean screenshots:** [screenshots/](screenshots/)
>
> 📄 Full technical documentation (Bulgarian): [docs/README_FULL.md](docs/README_FULL.md) · Promo text: [docs/PROMO_TEXT.md](docs/PROMO_TEXT.md)

## 📲 Download via Downloader (Fire TV / Android TV)

Install **Downloader** (by AFTVnews) from the Amazon Appstore / Google Play, open the URL field and enter one of these addresses:

| What | URL for Downloader |
|---|---|
| **APK (app)** | `https://github.com/krass91/TVPlayerBG/releases/download/v1.6.0/TVPlayerBG-1.6.0.apk` |
| **Source code (ZIP)** | `https://github.com/krass91/TVPlayerBG/releases/download/v1.6.0/TVPlayerBG-1.6.0-source.zip` |
| **Full GitHub branch (ZIP)** | `https://github.com/krass91/TVPlayerBG/archive/refs/heads/main.zip` |

Press **Go** → wait for the download → **Install** (allow “Install from unknown sources” on first use). For the code, open the downloaded ZIP with a file manager, or copy it to a computer and unzip it.

> 🔐 SHA-256 of `TVPlayerBG-1.6.0.apk`: `D5D77C399EAD86C8C3496E38CB5EE186E5678AAFC94B87A5AA7955DE4F4D97D5`

## 🆕 What's new in 1.6.0

- 🌍 **Language selector: Български / English.** **Settings → Interface** has a new **Language** card with two buttons — **Български** and **English**. The change applies **instantly**, without restarting, and is remembered on the next launch. The whole interface is translated — home, channels, TV guide, archive, sources, settings, error messages and loading states. On a fresh install on a device whose language is not Bulgarian, the app starts in English automatically; existing installations keep Bulgarian until English is selected.
- 📱 **One APK for every device.** Version 1.6.0 combines the stable Android TV build (1.5.1) with the Amazon Fire TV Stick fixes (1.5.2 / 1.5.3):
  - built-in file browser when the device has no system file picker (Fire TV and TV boxes without a file manager);
  - storage permissions and a “File access” card in Settings → Data;
  - remote-friendly text fields (press OK on a field to start typing — the keyboard no longer pops up on focus);
  - **EPG guide from a local file** (`.xml` / `.xml.gz`);
  - **DVR recording** of the current programme with a recordings list;
  - **|<< / >>|** (Rewind / Fast Forward) keys on Fire TV remotes.
- 📦 Older versions (1.5.1 and 1.5.3) stay in the repository for compatibility.

## ✨ Features

- 🌍 **Bulgarian and English UI** — switch with one click in **Settings → Interface**, instantly and without restarting.
- 📃 **Three source types:** M3U playlists (URL, local file or pasted text), **MAG Stalker** portals (Portal URL + MAC) and **Xtream Codes** accounts (server, username, password).
- 🖼️ **Live preview inside the interface:** the selected channel plays with sound in a panel **on the right** on TV/tablet (on top on phones) while you browse. Changing the focused channel switches picture and sound automatically.
- 📺 **4K / HEVC / HDR with picture and sound:** hardware decoding via SurfaceView, bundled **FFmpeg audio** decoders (AC-3, E-AC-3, DTS, DTS-HD, TrueHD, MP2/MP3) and **dav1d AV1**, plus automatic **MPV** fallback when needed.
- 🗓️ **Multi-channel TV guide:** grid with channel column, 24-hour timeline, programme blocks, “now” line and a details bar. It **follows the selected category**, opens on the channel you are watching and marks it with a **white outline**. EPG from an XMLTV URL, a local file (`.xml` / `.xml.gz`), Xtream `xmltv.php` or Stalker.
- ⏪ **Archive (catch-up):** for channels with server-side archive (Xtream `tv_archive`, Stalker `tv_archive`, M3U `catchup` tags) — list of past programmes and a media player with progress, **−10/+10 s**, pause and a **“Live”** button.
- ⏺️ **DVR recording:** in fullscreen press **Record** / **Stop recording** to save the live stream as a `.ts` file on the device; play or delete recordings in **Settings → Data → Recordings (DVR)**.
- 🎮 **Remote and Android TV:** D-pad navigation, **CH+/CH−**, **0–9** channel numbers, **MENU** — channel list, **GUIDE** — TV guide, **Back** — back; fullscreen controls **auto-hide after 15 seconds** of inactivity, and any key brings them back.
- ❤️ **Favourites, history, search**, category chips, continue watching, mini player, **built-in file browser** for local M3U and EPG files.
- 🎨 **Modern dark interface:** side navigation, hero layout, glass cards and a glowing **tvplayerbg** logo.

## 📸 Screenshots (English interface)

Full folder: [screenshots/en/](screenshots/en/) — clean screenshots and promo cards.

| Home | Channels — 4K |
|---|---|
| ![Home](screenshots/en/01_home.png) | ![Channels](screenshots/en/02_channels.png) |
| **4K fullscreen** | **TV guide** |
| ![4K fullscreen](screenshots/en/03_fullscreen_4k.png) | ![TV guide](screenshots/en/04_tv_guide.png) |
| **Catch-up archive list** | **Archive player** |
| ![Archive list](screenshots/en/06_archive_list.png) | ![Archive player](screenshots/en/07_archive_player.png) |
| **Settings → Language** | **Promo cover** |
| ![Language](screenshots/en/08_language.png) | ![Cover](screenshots/en/promo_00_cover.png) |

## 📃 How it works with your playlist (M3U / M3U8)

1. Open **Sources → Add source → M3U playlist**. You can add it **by URL** (`.m3u`, `.m3u8`, gzip), as a **file from the device** (system picker where available, otherwise the built-in file browser with access to “Downloads”), or by **pasting the playlist text**.
2. Optionally add an **EPG guide** (XMLTV `.xml` / `.xml.gz`) for the source or set a global one in **Settings → Data → EPG guide**. Xtream sources use their server's `xmltv.php` automatically.
3. Channels load and group into **categories** automatically (All, 4K, HD, News, Sport, Movies…). MAG Stalker portals and Xtream Codes accounts are supported the same way.
4. On **Home**, the selected channel plays with sound in the right-hand panel (top panel on phones); moving focus to another channel switches picture and sound live.
5. **Watch / OK** on any channel (Home, Channels, Favourites, Search, TV guide) opens it **fullscreen**; if it is already playing as a preview, playback continues without a restart.
6. **TV guide** shows the channels of the current category, opens on the channel you are watching and highlights it. Remote: **▲▼** channel, **◀▶** programme, **OK** watch (past programmes with archive: “Watch recording”), **CH+/CH−** previous/next day, **Back** close.
7. **Archive:** pick a finished programme and watch it with a progress bar, **−10 / +10 s**, pause and a **Live** button.
8. On fullscreen, **Channels**, **TV guide**, **Archive** (when available), **Record** (DVR), previous/next channel, pause, sound and picture mode (Fit / Stretch / Fill) are available. Controls hide after **15 seconds** and any key brings them back.

## 🎮 Remote (TV)

| Button | Action |
|---|---|
| D-pad / OK | Navigate, select, open a channel |
| **CH+ / CH−** (Page Up/Down) | Next / previous channel (in the TV guide — day) |
| **0–9** | Enter a channel number (OK confirms, Back cancels) |
| **MENU** | Fullscreen channel list |
| **GUIDE** | Fullscreen TV guide |
| **Media Play/Pause** | Pause / resume |
| **\|<< / >>\|** (Rewind / Fast Forward, Fire TV) | Previous / next channel (in archive — −10 / +10 s) |
| **Back** | Close an overlay / exit fullscreen |

## ⬇️ Installation

1. Download **[TVPlayerBG-1.6.0.apk](TVPlayerBG-1.6.0.apk)** (from the repository, the release page, or via **Downloader** with the URL above).
2. Copy it to your TV / phone (USB, Google Drive, Send to TV, Downloader, etc.) and open it.
3. Allow “Install from unknown sources” if Android asks.
4. Install and open **TVPlayerBG**. On Android TV it appears in the apps row with its banner and icon.
5. For the English interface: **Settings → Interface → Language → English**.

> ℹ️ The app **does not contain** any built-in channels or playlists — you add your own sources and are responsible for the content you watch.

## 🛠 Tech stack

Kotlin + Jetpack Compose (Material 3) · AndroidX Media3 / ExoPlayer 1.8.0 with FFmpeg audio and dav1d AV1 decoder extensions · libmpv fallback · OkHttp · minSdk 24 (Android 7.0), targetSdk 36, compileSdk 37 · arm64-v8a, armeabi-v7a, x86_64 · Gradle 9.7.1, AGP 9.1.0, Kotlin/Compose 2.4.20, JDK 21.

```powershell
$env:JAVA_HOME = "<path to JDK 21>"
.\gradlew.bat assembleRelease
# output: app\build\outputs\apk\release\app-release.apk
```

## 📄 License

Personal project. Free to use, without any warranty. The app does not include channels, playlists or content — all sources are added by the user.
