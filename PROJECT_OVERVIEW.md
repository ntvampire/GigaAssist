# GigaAssist — Обзор проекта и план разработки

## 1. Назначение
Приложение заменяет системного цифрового помощника на Android. Вызывается долгим нажатием кнопки «Домой» или свайпом. Обращается к Cloud.ru Foundation Models (OpenAI-совместимый API GigaChat) с личным API-ключом пользователя.

## 2. Текущее состояние (v1.1.10)
* Опубликован подписанный релиз `v1.1.10` (`GigaAssist-v1.1.10.apk`), CI собирает и публикует релиз при push в `main`.
* Реализованы: экран настроек (`LazyColumn`), чат с отправкой текста, сервис цифрового помощника с оверлеем, захват контекста/скриншота в сервисе, реальный клиент Cloud.ru Foundation Models, проверка API-ключа через `/v1/models`, сохранение ключа и настроек в `EncryptedSharedPreferences`, автообновление из GitHub Releases, системные кнопки выбора помощника и отключения оптимизации батареи.
* Исправлено в 1.1.8–1.1.10: обновление APK (FileProvider `cache-path` + `REQUEST_INSTALL_PACKAGES`), кнопка батареи (`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`), сохранение ключа без показа в UI, дубль приветствия в чате, переход сети на реальный API Cloud.ru.

## 3. Утверждённые решения (не пересматривать без пользователя)
1. **Объём первой версии:**
   * `VoiceInteractionService` — регистрация в списке «Цифровой помощник».
   * Голосовой ввод через `RecognizerIntent` + on-device STT и озвучка ответа (`TextToSpeech`).
   * Чат-экран (история диалога).
   * Экран настроек (ключ cloud.ru, голос, озвучка, обновления).
   * Контекст экрана: текст view-иерархии ВСЕГДА; скриншот (изображение экрана) ВСЕГДА при вызове системного помощника (приём изображений cloud.ru подтверждён; тумблера нет).
2. **UI:** Jetpack Compose (Kotlin), Gradle Kotlin DSL; экран настроек прокручиваемый (`LazyColumn`).
3. **Вызов ассистента:** долгое нажатие «Домой» / свайп; механизм `ACTION_ASSIST` + `VoiceInteractionService`; фразы-триггера нет (системное ограничение).
4. **Поверхность вызова:** оверлей-панель системного помощника (`GigaAssistSession`) и полный экран чата `AssistantActivity` (лаунчер, иконка в меню приложений).
5. **Настройки:**
   * Ключ cloud.ru: ввод, реальная проверка через Cloud.ru Foundation Models (`GET /v1/models`), хранение в `EncryptedSharedPreferences`, без отображения ключа после сохранения.
   * Голосовой ввод: Системный / On-device STT (сохраняется в `voice_mode`).
   * Озвучка ответов: вкл/выкл в чате (сохраняется в `tts_in_chat`).
   * «Выбрать GigaAssist помощником» (карточка приложения/системные настройки).
   * «Выключить оптимизацию батареи» (`ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` с fallback).
   * Автообновление из релизов GitHub.
   * Отображение текущей версии.
6. **Сетевой слой:** Cloud.ru Foundation Models, base URL `https://foundation-models.api.cloud.ru/v1/`, заголовок `Authorization: Bearer <API-ключ cloud.ru>` (без OAuth-обмена), модель `GigaChat/GigaChat-4-708B-A41`, таймауты connect 15 с / read 60 с / write 30 с.
7. **Ограничения:**
   * `FLAG_SECURE` окна: контекст экрана недоступен.
   * Скриншоты троттлятся у многих OEM.
   * Работа под «белыми списками»: локальная часть работает, но ответы требуют доступности `foundation-models.api.cloud.ru`.

## 4. Структура проекта
* `ru.gigaassist.service.GigaAssistVoiceInteractionService` / `GigaAssistSession` — сервис и оверлей системного помощника.
* `ru.gigaassist.ui.MainActivity` — хост экрана настроек (не лаунчер, `exported=false`).
* `ru.gigaassist.ui.AssistantActivity` — лаунчер/экран чата; контекст экрана из активности пока заглушен.
* `ru.gigaassist.ui.SettingsScreen` — экран настроек (`LazyColumn`).
* `ru.gigaassist.assist.AssistStructureParser` — сбор текста view-иерархии `AssistStructure`.
* `ru.gigaassist.network.GigaChatClient` / `ApiService` / `NetworkConstants` — сетевой слой Cloud.ru Foundation Models (Retrofit + OkHttp + Moshi).
* `ru.gigaassist.data.Repository` — `EncryptedSharedPreferences` (API-ключ, `voice_mode`, `tts_in_chat`; устаревшие поля токена не используются).
* `ru.gigaassist.update.UpdateManager` — проверка обновлений, скачивание APK в `cacheDir`, установка через FileProvider.
* `ru.gigaassist.update.UpdateChecker` — устаревшая заготовка, в приложении не используется.

## 5. Чек-лист реализации
1. [x] Каркас Gradle-проекта (настройка зависимостей, темы, манифест).
2. [x] Регистрация сервисов и разрешений в `AndroidManifest.xml`.
3. [x] Экран настроек (ключ cloud.ru с реальной проверкой, голос, озвучка, обновления, системные ссылки).
4. [x] Сетевой слой Cloud.ru Foundation Models (Bearer-ключ, модель, обработка и вывод ошибок).
5. [x] Утилита обхода `AssistStructure` для контекста экрана.
6. [x] Оверлей системного помощника: UI, связь с сервисом, отправка запроса, отображение ответа.
7. [x] Захват скриншота при вызове системного помощника (base64 PNG в `image_url`).
8. [~] Голосовой ввод (`RecognizerIntent` / on-device STT): настройка сохраняется, сама логика распознавания ещё не подключена.
9. [~] TTS: озвучка ответов работает, но чекбокс `tts_in_chat` пока не управляет её включением.
10. [x] Автообновление из релизов GitHub (в 1.1.10).
11. [x] Сборка и публикация релиза через GitHub Actions (v1.1.10).
12. [ ] Тестирование на реальных устройствах и выбор помощника в системе (ручная проверка пользователем).

## 6. Открытые задачи
* Подключить фактическое распознавание речи (`RecognizerIntent` и on-device STT) и использовать сохранённый `voice_mode`.
* Привязать `tts_in_chat` к озвучке в чате и сервисе.
* Передача контекста экрана/скриншота из `AssistantActivity` (сейчас только из системного помощника).
* Убрать устаревшие поля токена из `Repository` при следующей чистке (не влияют на работу).

## 7. Сборка
1. JDK 17, Android SDK `D:\Projects\AndroidSDK` (`platforms;android-34`, `build-tools;34.0.0`), Gradle wrapper 8.11.1.
2. Debug: `.\gradlew assembleDebug` → `app\build\outputs\apk\debug\app-debug.apk`.
3. Release: задать `RELEASE_KEYSTORE_PATH`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD` в окружении → `.\gradlew assembleRelease`.
4. CI: `.github/workflows/release.yml` (setup-android@v3, зеркало Maven Central в CI, до 3 попыток сборки, keystore из GitHub Secrets, загрузка APK в GitHub Release).
5. Выбор помощником: Настройки → Приложения → Приложения по умолчанию → Цифровой помощник по умолчанию → GigaAssist.
