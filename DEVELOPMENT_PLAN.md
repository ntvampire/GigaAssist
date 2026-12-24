# План разработки GigaAssist

## Цель
Реализация Android-приложения — цифрового помощника на базе Cloud.ru Foundation Models (OpenAI-совместимый GigaChat API) с пакетом `ru.gigaassist`. Текущая опубликованная версия — `v1.1.10`.

## Репозиторий и обновления
Проект размещён в публичном репозитории GitHub `ntvampire/GigaAssist`. В приложении реализовано автообновление (`UpdateManager`):
* анонимная проверка актуальной версии через GitHub API (`releases/latest`, при необходимости — список релизов);
* скачивание APK из assets релиза во внутренний `cacheDir`;
* выдача файла через `FileProvider` (`cache-path` в `res/xml/file_paths.xml`, authority `ru.gigaassist.fileprovider`);
* запуск системного установщика (`ACTION_VIEW` + `application/vnd.android.package-archive`) с разрешением `REQUEST_INSTALL_PACKAGES` и переходом в `ACTION_MANAGE_UNKNOWN_APP_SOURCES`, если установка из неизвестных источников запрещена;
* пункт «Проверить обновления» в настройках с отображением фактической ошибки (HTTP/сеть/разрешение).

## Этапы реализации

### 1. Каркас Gradle-проекта — готово
* `settings.gradle.kts`, `app/build.gradle.kts` (Kotlin DSL).
* `minSdk 24`, `compileSdk/targetSdk 34`, JDK 17, AGP 8.9.0, Kotlin 2.1.0, Compose BOM 2024.06.00.
* `applicationId = "ru.gigaassist"`, `versionCode = 10`, `versionName = "1.1.10"`.

### 2. AndroidManifest.xml — готово
* `AssistantActivity` — лаунчер (`MAIN/LAUNCHER`) и приём `ACTION_ASSIST`.
* `MainActivity` — хост экрана настроек (`exported=false`).
* `VoiceInteractionService` с `BIND_VOICE_INTERACTION_SERVICE` и метаданными `voice_interaction`.
* `FileProvider` для установки APK.
* Разрешения: `INTERNET`, `ACCESS_NETWORK_STATE`, `QUERY_ALL_PACKAGES`, `RECORD_AUDIO`, `REQUEST_INSTALL_PACKAGES`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`.

### 3. Экран настроек — готово (кроме привязки голоса/TTS)
* Прокручиваемый экран `LazyColumn`, тема Material3.
* Раздел ключа cloud.ru: поле ввода (маскированный ввод), кнопка «Проверить», кнопка «Сбросить ключ».
* Ключ сохраняется в `EncryptedSharedPreferences`; после сохранения поле очищается, сохранённый ключ не отображается (метка «API-ключ сохранён / Ключ скрыт»).
* «Проверить» вызывает `GET /v1/models` и показывает результат проверки или фактическую ошибку API.
* Радио «Голосовой ввод» (Системный / On-device STT) и чекбокс «Озвучка ответов в чате» сохраняются в `voice_mode` / `tts_in_chat`.
* Кнопки «Выбрать GigaAssist помощником», «Выключить оптимизацию батареи» (с проверкой статуса и fallback), «Проверить обновления», вывод версии.

### 4. Сетевой слой — готово
* Cloud.ru Foundation Models: `BASE_URL = "https://foundation-models.api.cloud.ru/v1/"`.
* Авторизация: `Authorization: Bearer <API-ключ cloud.ru>` напрямую, OAuth-обмен не используется.
* Модель: `GigaChat/GigaChat-4-708B-A41`.
* `GET /v1/models` — проверка ключа, `POST /v1/chat/completions` — запросы чата (Retrofit + OkHttp + Moshi).
* Таймауты: connect 15 с, read 60 с, write 30 с. Логирование `Authorization` скрыто (`redactHeader`).
* Ошибки HTTP/API возвращаются в `Result` и показываются в UI (код, сообщение, тело ответа до 300 символов).

### 5. Поток ассистента — частично готово
* Реализован `VoiceInteractionService` / `VoiceInteractionSession` с Compose-оверлеем ответа.
* Рекурсивный обход `AssistStructure` для текста экрана.
* Захват скриншота через reflection (`getScreenshot()`) и отправка base64 PNG в `image_url` при каждом вызове системного помощника.
* Отправка запроса в Cloud.ru и отображение ответа в оверлее; TTS-озвучка ответа.
* **Не реализовано:** голосовой ввод (`RecognizerIntent` / on-device STT) — настройка `voice_mode` сохраняется, но распознавание ещё не подключено; `tts_in_chat` не управляет вызовом TTS.

### 6. Чат — готово (с ограничениями)
* `AssistantActivity`: история сообщений, приветствие, отправка текста иконкой, TTS.
* Убран дублирующий оверлей на главном экране.
* Контекст экрана/скриншот из активности пока не передаются (заглушка).
* Ошибки API показываются в сообщении ассистента.

### 7. Graceful degradation — частично готово
* Отображаются фактические сетевые ошибки и ошибки API.
* Очередь сообщений offline не реализована (не входила в v1.1.10).

### 8. CI/CD и релиз — готово
* `.github/workflows/release.yml`: триггеры `push` в `main`, теги `v*`, `workflow_dispatch`.
* `android-actions/setup-android@v3` ставит `platform-tools`, `platforms;android-34`, `build-tools;34.0.0`.
* В CI через `settings.gradle.kts` подключается зеркало Google Maven Central (обход 429), сборка до 3 попыток с паузой 20 с.
* Keystore из `RELEASE_KEYSTORE_BASE64` в `$RUNNER_TEMP`; пароли и алиас из GitHub Secrets.
* APK переименовывается в `GigaAssist-v<versionName>.apk`, релиз `v<versionName>` создаётся/обновляется автоматически; при ошибке лог уходит в артефакт `build-logs`.
* Опубликован `v1.1.10`; пользователям старых версий (≤1.1.9) нужна однократная ручная установка 1.1.10 из-за старого сломанного апдейтера.

### 9. Документация — актуально на v1.1.10
* `README.md`, `PROJECT_OVERVIEW.md`, `DEVELOPMENT_PLAN.md` отражают текущее состояние.
* Осталось ручное тестирование на устройствах и выбор GigaAssist помощником по умолчанию.
