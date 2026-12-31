![Reroute Banner](fastlane/metadata/android/en-US/images/featureGraphic.png)

<p align="center">
  <a href="README.md">English</a> · <strong>Русский</strong> · <a href="README_ZH.md">简体中文</a>
</p>

# Reroute

**Бесплатный инструмент с открытым исходным кодом (MIT) без root для китайских прошивок Android (Vivo / iQOO OriginOS и OPPO / OnePlus / Realme ColorOS): переназначение кнопки питания на Gemini/ChatGPT, Circle to Search, разблокировка пуш-уведомлений, живые бейджи на иконках и системный тулкит.**

[![Release](https://img.shields.io/github/v/release/lkeen553A/reroute?style=flat-square&color=10B981)](https://github.com/lkeen553A/reroute/releases/latest)
[![F-Droid Repo](https://img.shields.io/badge/F--Droid-Official%20Repo-10B981?style=flat-square)](https://lkeen553A.github.io/reroute/)
[![Obtainium](https://img.shields.io/badge/Obtainium-1--Tap%20Add-34D399?style=flat-square)](https://apps.obtainium.imranr.dev/redirect?r=obtainium%3A%2F%2Fapp%2F%7B%22id%22%3A%22dev.reroute.app%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Flkeen553A%2Freroute%22%2C%22author%22%3A%22lkeen553A%22%2C%22name%22%3A%22Reroute%22%7D)
[![Telegram](https://img.shields.io/badge/Telegram-%40reroute__app-26A5E4?style=flat-square)](https://t.me/reroute_app)
[![YouTube](https://img.shields.io/badge/YouTube-Demos-FF0000?style=flat-square)](https://www.youtube.com/@reroute_android)
[![License: MIT](https://img.shields.io/badge/License-MIT-34D399?style=flat-square)](LICENSE)
[![Zero Telemetry](https://img.shields.io/badge/Telemetry-Zero-0D9488?style=flat-square)](#приватность-и-ноль-телеметрии)
[![VirusTotal Lite](https://img.shields.io/badge/VirusTotal%20Lite-0%2F65%20Clean-10B981?style=flat-square)](https://www.virustotal.com/gui/file/2fb20abe88624f9692d366e401e770f8aa2d8443099465574f073ba68c4c9b7f/detection)

> **Установка и автообновления:**
> - **Официальный F-Droid репозиторий (F-Droid / Droid-ify / Neo Store):** откройте [lkeen553A.github.io/reroute](https://lkeen553A.github.io/reroute/) (добавление в 1 тап и QR-код) или добавьте `https://lkeen553A.github.io/reroute/fdroid/repo?fingerprint=B1787D166BA0336E9F8AEE727ABFBFAA60C0D399AC0AF4A86B314BD495B9D509`
> - **Obtainium (в 1 тап):** [Добавить Reroute в Obtainium](https://apps.obtainium.imranr.dev/redirect?r=obtainium%3A%2F%2Fapp%2F%7B%22id%22%3A%22dev.reroute.app%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Flkeen553A%2Freroute%22%2C%22author%22%3A%22lkeen553A%22%2C%22name%22%3A%22Reroute%22%7D)
> - **Прямые подписанные APK:** **Lite (`~703 КБ`, universal, 0/65 VirusTotal)** или **Full (`13.4 МБ`, `arm64-v8a` с оффлайн ONNX AI)** в [GitHub Releases](https://github.com/lkeen553A/reroute/releases/latest)
> - **Видео-демо (YouTube):** [Полный обзор 47с (OriginOS & ColorOS)](https://youtu.be/WvKw7zb1R9I) · [Кнопка питания → Gemini](https://youtube.com/shorts/6UlZGGrBtgg) · [Фикс пушей и установщик](https://youtube.com/shorts/NRVV_QhZZv8) · [5 главных фиксов CN-ROM](https://youtube.com/shorts/tLrDKexFx5k) · [Circle to Search](https://youtube.com/shorts/cxkwH4roEmM)
> - **Telegram-канал релизов:** [@reroute_app](https://t.me/reroute_app)

---

## Демо и скриншоты (Vivo X300 Ultra · CN OriginOS 7 / Android 17)

<p align="center">
  <img src="docs/media/reroute_demo.gif" alt="Демо Reroute на Vivo X300 Ultra (OriginOS 7)" width="280" />
</p>

| Главный экран и жесты | Система и прозрачные права |
| :---: | :---: |
| ![Home Dashboard & Gestures](docs/screenshots/reroute_01_home_gestures.png) | ![System & Transparent Permissions](docs/screenshots/reroute_02_system_privacy.png) |
| **Оффлайн AI-студия и CN-ROM утилиты** | **Стиль и заметки о релизах** |
| ![Tools & Device Utilities](docs/screenshots/reroute_03_tools_ai.png) | ![Style Studio & Built-In Guide](docs/screenshots/reroute_04_studio_notes.png) |

---

## Основные возможности

### Переназначение аппаратных кнопок и жестов (без root)
- **Удержание кнопки питания 0.5 с:** перехватывает встроенного китайского ассистента (Jovi / BlueLM / Breeno) и открывает **Google Gemini**, **Gemini с микрофоном**, **Gemini Live**, **ChatGPT Voice**, **Perplexity**, **Claude**, **MUSE / активного системного ИИ-ассистента Android** (в том числе с экрана блокировки) или любое выбранное приложение — с точной подстройкой тайминга в миллисекундах.
- **Двойное удержание питания:** сохраняет стандартное меню выключения и перезагрузки Android.
- **Двойное нажатие питания:** переназначает штатный ярлык кошелька (Wallet) на **Circle to Search / поиск по экрану**, **перевод экрана**, **фонарик**, **скриншот**, **разделение экрана** или любое приложение.
- **Бесконечные рабочие столы 120 Гц (OriginOS):** плавная прокрутка с последнего стола на первый вслед за пальцем на 120 Гц без отскока назад (док и строка состояния остаются живыми).
- **Дополнительные триггеры:** двойной стук по задней крышке (акселерометр с калибровкой), удержание нижней панели навигации (автоскрытие при клавиатуре и в полноэкранных играх/видео), боковой ползунок громкости, комбинации кнопок громкости, плитки в шторке и виджет рабочего стола.

### Разблокировка пуш-уведомлений и фоновой работы (Anti-Sleep)
- Живой аудит по каждому приложению: исключение из **Doze**, **Standby Bucket**, фоновой сети, **`POST_NOTIFICATIONS`**, **Google FCM**, а также OEM **Автозапуска** и **Связанного запуска** (OriginOS PEM / ColorOS Athena).
- Применение выбранных фиксов в 1 тап через **Shizuku** (с предварительным списком команд) или экспорт готового **ADB-скрипта** для ПК. Есть безопасный откат.

### Живые бейджи на иконках рабочего стола
- Рисует аккуратные числовые счётчики (`1`, `5`, `99+`) или цветные точки в тон иконки поверх штатного лаунчера OriginOS и ColorOS — работает для Telegram, WhatsApp, Discord, Gmail и **клонированных (двойных) приложений**.
- Отслеживает пролистывание экранов, поддерживает папки и док.

### Установщик пакетов Reroute Installer (APK / XAPK / APKS / APKM)
- Установка обычных и сплит-пакетов с проверкой подписи (`apksig`), отображением `targetSdk` и копированием **SHA-256 сертификата подписи** в 1 тап.
- **Блокировка установщиком по умолчанию через Shizuku в 1 тап** (с определением OriginOS `priority=1` и откатом к системному в 1 тап), плюс обход ограничения `low-target-SDK` на Android 14–17 и фоллбэк для ColorOS/OriginOS.

### Системные утилиты для OriginOS / ColorOS
- **Системный Мультизвук (AudioService Multi-Audio):** одновременный звук из нескольких приложений (музыка + видеозапись камеры, голосовые Telegram, игры, навигатор без паузы) на Android 11–17 в 1 тап через Shizuku или ADB.
- **Безопасный деблоатер (Anti-Brick):** отключение ненужных китайских системных приложений с защитой браузера/клавиатуры/лаунчера и откатом в 1 тап.
- **Private DNS (DoT) + плитка в шторке:** пресеты Cloudflare (`1.1.1.1`), Quad9, AdGuard, Google DNS или свой хост.
- **A-GPS и GNSS-монитор:** настройка SUPL/NTP серверов и живой статус спутников.
- **Монитор зарядки (ваттметр):** реальные Ватты, напряжение, ток, температура и график зарядки.
- **ServiceGuard:** следит за службой Accessibility и мягко уведомляет, если батарейный менеджер прошивки её отключил.
- **Словарь китайских меню (CN → EN):** поиск перевода китайских пунктов OriginOS/ColorOS.
- **Super Pocket Cards**, плитки **Caffeine** и **Mobile Network**.

### Оффлайн AI-инструменты и кастомный Wake Word (версия Full)
- **Оффлайн Wake Word (`ONNX Runtime`):** локальная активация голосом (`Silero VAD` + `openWakeWord`) с обучением своей фразы прямо на телефоне, плюс перехват `Hi Jovi` / `Xiao V`.
- **Оффлайн AI Photo Eraser & 3× Upscaler:** удаление лишних объектов и прохожих с фото локально (`LaMa`, `SlimSAM`, `YOLOX`), без отправки фото в облако.
- **Оффлайн диктофон** и **Style Studio** (наборы иконок Aurora/Lumi/Anime и шрифты).

---

## Lite vs Full

Обе сборки имеют один `applicationId` (`dev.reroute.app`) и подписаны одним релизным сертификатом RSA-4096 — можно свободно переключаться без потери настроек:

| Сборка | Размер | Архитектура | Что внутри | VirusTotal |
| --- | --- | --- | --- | --- |
| **Reroute Lite** | **~703 КБ** | Universal | Все жесты и кнопка питания, Circle to Search, фикс пушей, живые бейджи, Private DNS, A-GPS, деблоатер, ваттметр, словарь, установщик APK/XAPK (без ONNX-библиотек) | [0/65 Clean](https://www.virustotal.com/gui/file/2fb20abe88624f9692d366e401e770f8aa2d8443099465574f073ba68c4c9b7f/detection) |
| **Reroute Full** | **13.4 МБ** | `arm64-v8a` | Всё из Lite **+** встроенный ONNX Runtime для оффлайн Wake Word и оффлайн AI-ластика / апскейлера фото | [67/68 Clean](https://www.virustotal.com/gui/file/2b6c5869bff5377509b5df8ae2ac4759a6966466ef278b2a3521c1f981958577) |

---

## Приватность и ноль телеметрии

- **Ноль аналитики, ноль трекеров, ноль рекламных SDK, ноль аккаунтов и идентификаторов устройства.**
- Не запрашивает `QUERY_ALL_PACKAGES` (использует ограниченный `<queries>`).
- Доступ в сеть (`INTERNET`) используется только по явному разрешению пользователя:
  1. Проверка обновлений на **GitHub Releases** (`update-lite.json` / `update-full.json`, максимум 1 раз в 24 часа, без ID устройства и cookies; можно отключить в настройках; в сборке F-Droid вырезано полностью).
  2. Скачивание опциональных локальных AI-моделей (только при нажатии кнопки в AI Studio / Wake Word).
  3. Открытие страницы добровольной поддержки в браузере по клику пользователя.

---

## Как закрепить Reroute на OriginOS (чтобы система не выгружала)

1. **Ограниченные настройки (Android 13+):** *Настройки → Приложения → Reroute → меню (⋮) → Разрешить ограниченные настройки*, затем включите **Reroute · Gesture Service** в *Спец. возможностях (Accessibility)*.
2. **Автозапуск:** *iManager → Управление приложениями → Автозапуск* — включите **Автозапуск** и **Связанный запуск** для **Reroute** и **Google**.
3. **Батарея:** *О приложении → Батарея → Фоновое энергопотребление → Высокое фоновое энергопотребление* для **Reroute** и **Google**.
4. **Замок в недавних:** откройте список недавних приложений и поставьте **Замок** на карточке **Reroute**.
5. **Окна на экране блокировки:** в правах **Reroute** и **Google** включите *Всплывающие окна в фоне* и *Показ на экране блокировки*.

---

## Как помочь проекту

Reroute полностью бесплатен и открыт под лицензией MIT — без подписок, рекламы и скрытых функций:
- **Поставьте ★ Star на GitHub** — это занимает 2 секунды и реально помогает другим владельцам OriginOS/ColorOS находить проект.
- **Сообщайте о багах и особенностях ваших прошивок** в [GitHub Issues](https://github.com/lkeen553A/reroute/issues) или [Telegram @reroute_app](https://t.me/reroute_app) — PR и идеи всегда приветствуются!
- **Добровольная поддержка (по желанию):**
  - **Карта / DonationAlerts:** [donationalerts.com/r/reroute_app](https://www.donationalerts.com/r/reroute_app)
  - **Крипта (BTC, USDT TRC20, TON, ETH/BSC, SOL):** [копирование в 1 тап на странице проекта](https://lkeen553a.github.io/reroute/#support)
