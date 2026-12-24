# GigaAssist — цифровой помощник на базе GigaChat API (Cloud.ru)

## Назначение
Приложение заменяет системного цифрового помощника на Android. Вызывается долгим нажатием кнопки «Домой» или свайпом. Обращается к Cloud.ru Foundation Models (OpenAI-совместимый GigaChat API) с личным API-ключом пользователя.

## Особенности
* **Вызов помощника:** `GigaAssistVoiceInteractionService` / `GigaAssistSession` (`VoiceInteractionService`) с Compose-оверлеем ответа и кнопками «Открыть чат» / «Повторить». Сбор текста экрана — `AssistStructureParser`, скриншот — через `getScreenshot()` (reflection) и `image_url` в запросе.
* **Чат** (`AssistantActivity`, лаунчер): история сообщений, отправка текста кнопкой-иконкой, TTS-озвучка ответов, переход в настройки по шестерёнке. Контекст экрана из активности пока недоступен (заглушка).
* **Настройки** (`SettingsScreen`, `LazyColumn`): прокручиваемый экран с ключом cloud.ru, голосовым вводом, озвучкой, обновлениями и системными действиями.
* **API-ключ:** сохраняется в `EncryptedSharedPreferences` (`Repository.saveApiKey`). После сохранения поле очищается, ключ не отображается в интерфейсе; при повторном входе показывается пометка «API-ключ сохранён». Кнопка «Проверить» реально проверяет ключ запросом `GET /v1/models`.
* **Сеть:** `GigaChatClient` (Retrofit + OkHttp + Moshi) работает с `https://foundation-models.api.cloud.ru/v1/`:
  * авторизация — `Authorization: Bearer <API-ключ>` напрямую, без OAuth-обмена;
  * модель — `GigaChat/GigaChat-4-708B-A41`;
  * `POST /v1/chat/completions` — чат, `GET /v1/models` — проверка ключа;
  * таймауты: connect 15 с, read 60 с, write 30 с;
  * ошибки API и HTTP показываются в чате/настройках с кодом и телом ответа.
* **Обновления:** `UpdateManager` анонимно читает релизы GitHub, сравнивает `tag_name` с `versionName`, скачивает APK во внутренний `cacheDir`, отдаёт через `FileProvider` (`cache-path` в `file_paths.xml`) и запускает системный установщик. В манифесте объявлены `REQUEST_INSTALL_PACKAGES`; если установка из неизвестных источников запрещена — открывается `ACTION_MANAGE_UNKNOWN_APP_SOURCES`.
* **Системные действия:** «Выбрать GigaAssist помощником» (`ACTION_APPLICATION_DETAILS_SETTINGS`) и «Выключить оптимизацию батареи» (`ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, проверка статуса и fallback на системный список).
* **Ограничения и незавершённые функции:**
  * голосовой ввод (`RecognizerIntent` / on-device STT) пока не подключён — настройка `voiceMode` только сохраняется;
  * настройка «Озвучка ответов в чате» (`ttsInChat`) сохраняется, но TTS в чате/сервисе пока озвучивает ответы всегда (переключатель к логике TTS не привязан);
  * из `AssistantActivity` не передаются контекст экрана и скриншот (только из системного помощника);
  * в окнах с `FLAG_SECURE` контекст/скриншот недоступны;
  * работа под «белыми списками»: локальные функции работают, но ответы требуют доступа к `foundation-models.api.cloud.ru`.

## Сборка и установка
1. JDK 17 (локально: `D:\Projects\AndroidSDK\jdk-17`).
2. Android SDK: `D:\Projects\AndroidSDK` (`platforms;android-34`, `build-tools;34.0.0`), Gradle wrapper 8.11.1.
3. Debug-сборка:
   ```powershell
   cd D:\Projects\GigaAssist
   gradlew assembleDebug
   ```
   Результат: `app\build\outputs\apk\debug\app-debug.apk`.
4. Release-сборка (подписанный APK):
   ```powershell
   $env:RELEASE_KEYSTORE_PATH="D:\Projects\Keys\gigaassist-release.jks"
   $env:RELEASE_KEYSTORE_PASSWORD="<пароль>"
   $env:RELEASE_KEY_ALIAS="gigaassist"
   $env:RELEASE_KEY_PASSWORD="<пароль>"
   gradlew assembleRelease
   ```
   Результат: `app\build\outputs\apk\release\app-release.apk`.
   **Безопасность подписи:** keystore лежит вне репозитория (`D:\Projects\Keys\`), `.gitignore` исключает `*.jks`/`*.keystore`/`*.env`; пароли передаются только переменными окружения процесса сборки и не хранятся в файлах проекта.
5. Проверка подписи:
   ```powershell
   & "D:\Projects\AndroidSDK\build-tools\34.0.0\apksigner.bat" verify --print-certs "app\build\outputs\apk\release\app-release.apk"
   ```
6. **CI (GitHub Actions, `.github/workflows/release.yml`):**
   * триггеры: `push` в `main`, `push` тегов `v*`, `workflow_dispatch`;
   * `android-actions/setup-android@v3` ставит `platform-tools`, `platforms;android-34`, `build-tools;34.0.0`;
   * в CI (`CI=true`) в `settings.gradle.kts` перед Maven Central подключается зеркало Google `https://maven-central.storage-download.googleapis.com/maven2/` (обход `429 Too Many Requests`); сборка выполняется до 3 попыток с паузой 20 с;
   * keystore декодируется из `RELEASE_KEYSTORE_BASE64` в `$RUNNER_TEMP`, пароли берутся из GitHub Secrets;
   * APK переименовывается в `GigaAssist-v<versionName>.apk` и загружается/обновляется в GitHub Release тега `v<versionName>`;
   * при ошибке сборки лог `build.log` сохраняется артефактом `build-logs`.
7. **Релизный ритуал:** изменить `versionCode`/`versionName` в `app/build.gradle.kts` (тег обязан совпадать с `versionName`, например `v1.1.10` ↔ `1.1.10`) → `git commit` → `git push origin main`. Workflow сам соберёт, подпишет и создаст/обновит релиз.
8. **Установка на устройство:** взять `GigaAssist-v<версия>.apk` из GitHub Releases. Пользователям версий ≤ 1.1.9 нужно один раз установить 1.1.10 вручную (в старых версиях апдейтер был сломан), далее автообновление работает.

### Автообновление
* Репозиторий публичный; `UpdateManager` читает `repos/ntvampire/GigaAssist/releases/latest` анонимно (без PAT), при необходимости ищет более новый релиз в списке `releases?per_page=30`.
* APK скачивается в `context.cacheDir/update-<tag>.apk`; FileProvider authority — `ru.gigaassist.fileprovider`; установка запускается на main-потоке через `ACTION_VIEW` с типом `application/vnd.android.package-archive`.
* Ограничение: без токена GitHub API rate limit ~60 запросов/час на IP — для ручной проверки достаточно.

### Выбор помощника в системе
Настройки → Приложения → Приложения по умолчанию → Цифровой помощник по умолчанию → GigaAssist. В приложении также есть кнопка «Выбрать GigaAssist помощником» (открывает карточку приложения).

## Зависимости и конфигурация
* **Android:** `minSdk 24`, `compileSdk/targetSdk 34`, `applicationId ru.gigaassist`, JDK 17.
* **Сборка:** AGP 8.9.0, Kotlin 2.1.0, Compose BOM 2024.06.00, Gradle 8.11.1.
* **Библиотеки:** Compose Material3/Foundation, Navigation Compose 2.8.3, OkHttp 4.12.0, Retrofit 2.11.0, Moshi 1.15.1, `androidx.security:security-crypto 1.1.0-alpha06`, Material 1.12.0, AppCompat 1.7.0.
* **Разрешения:** `INTERNET`, `ACCESS_NETWORK_STATE`, `QUERY_ALL_PACKAGES`, `RECORD_AUDIO`, `REQUEST_INSTALL_PACKAGES`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`; FileProvider для установки APK.
* **Хранилище:** `EncryptedSharedPreferences` (`gigaassist_prefs`): `api_key`, `voice_mode`, `tts_in_chat` (устаревшие поля токена `access_token`/`token_type`/`expires_in` остались в `Repository`, но в сетевом слое больше не используются).
* **Секреты:** только через переменные окружения/GitHub Secrets (`RELEASE_KEYSTORE_*`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`); в коде и `gradle.properties` не хранятся.
* **Текущая версия:** `versionCode 10`, `versionName "1.1.10"`, опубликованный релиз — `v1.1.10` (`GigaAssist-v1.1.10.apk`).
