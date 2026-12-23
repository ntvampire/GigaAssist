# GigaAssist — Цифровой помощник на базе GigaChat API

## Назначение
Приложение заменяет системного цифрового помощника на Android. Вызывается долгим нажатием кнопки «Домой» или свайпом вверх. Обращается к GigaChat API (cloud.ru) с личным API-ключом пользователя.

## Сборка проекта
1. JDK 17 (на ПК установлены JDK 17 и 21; сборка идёт на JDK 17: `D:\Projects\AndroidSDK\jdk-17`).
2. Android SDK: `D:\Projects\AndroidSDK` (platforms/android-34, build-tools 34.0.0), Gradle 8.11.1: `D:\Projects\Tools\Gradle\gradle-8.11.1\bin` (в PATH можно не добавлять — используется wrapper `gradlew`).
3. Debug-сборка (быстрая проверка):
   ```powershell
   cd D:\Projects\GigaAssist
   gradlew assembleDebug
   ```
   Результат: `app\build\outputs\apk\debug\app-debug.apk`.
4. Release-сборка (подписанный APK для установки на устройство и для релиза в GitHub):
   ```powershell
   $env:RELEASE_KEYSTORE_PATH="D:\Projects\Keys\gigaassist-release.jks"
   $env:RELEASE_KEYSTORE_PASSWORD="<пароль>"
   $env:RELEASE_KEY_ALIAS="gigaassist"
   $env:RELEASE_KEY_PASSWORD="<пароль>"
   gradlew assembleRelease
   ```
   Результат: `app\build\outputs\apk\release\app-release.apk` (подписан release-ключом).
   **Безопасность подписи:** keystore лежит ВНЕ репозитория (`D:\Projects\Keys\`, не в `D:\Projects\GigaAssist`), в git не попадает (`.gitignore` исключает `*.jks`/`*.keystore`/`*.env`). Пароли передаются только переменными окружения процесса сборки и нигде не записываются в файлы проекта (в `gradle.properties` и в коде секретов нет).
5. Проверка подписи собранного APK:
   ```powershell
   & "D:\Projects\AndroidSDK\build-tools\34.0.0\apksigner.bat" verify --print-certs "app\build\outputs\apk\release\app-release.apk"
   ```
6. **Сборка и отладка в CI (GitHub Actions):**
   * Релизный воркфлоу запускается автоматически при `push` в ветку `main` или при создании тега `v*`, а также вручную через `workflow_dispatch`.
   * Если сборка падает, логи Gradle сохраняются в артефакт `build-logs` (файл `build.log`). Скачать его можно на вкладке **Summary** упавшего прогона в разделе **Artifacts**.
   * Для диагностики среды сборки воркфлоу выводит версии Java, SDK и Gradle перед началом компиляции.
   * Переменные окружения для локальной сборки релиза (должны быть заданы в процессе сборки, не в файлах проекта):
     * `RELEASE_KEYSTORE_PATH` — путь к keystore-файлу.
     * `RELEASE_KEYSTORE_PASSWORD` — пароль от хранилища ключей.
     * `RELEASE_KEY_ALIAS` — алиас ключа подписи.
     * `RELEASE_KEY_PASSWORD` — пароль от приватного ключа.
   * В репозитории эти значения не хранятся; в CI они передаются через GitHub Secrets (`RELEASE_KEYSTORE_BASE64` и пароли).
6. Публикация для проверки на устройстве (релиз в GitHub с подписанным APK):
   ```powershell
   gh release create v1.1.0 "app\build\outputs\apk\release\app-release.apk" --title "GigaAssist 1.1.0" --notes "..."
   ```
   Проверка на устройстве — установкой `app-release.apk` из релиза (не debug).

## Автообновление
* Репозиторий **публичный** (обязательно, см. ниже почему). `UpdateManager` читает `repos/ntvampire/GigaAssist/releases/latest` **анонимно** (без токена; токен в приложение встраивать нельзя — утечка), сравнивает `tag_name` с `versionName`, скачивает APK из assets релиза во внутренний кэш (внешнее хранилище не нужно) и запускает установку через `FileProvider` + `ACTION_VIEW` (тип `application/vnd.android.package-archive`). Если системное «Установка из этого источника» выключено (API 26+) — открывает `ACTION_MANAGE_UNKNOWN_APP_SOURCES`.
* Почему публичный: приватный репо отдаёт анонимному GitHub API 403/404 на `releases/latest` → проверка обновлений из приложения ломается. Альтернатива (PAT в приложении) — утечка токена, не делаем. Rate limit без токена ~60 запросов/час с одного IP — для ручной «Проверить обновления» хватает; массовые установки — отдельный вопрос (не v1).
* Релиз-тег **обязан совпадать** с `versionName`: `v1.1.2` ↔ `versionName = "1.1.2"` (`versionCode` 4). Ритуал выпуска (доказанно эмиттит tag-событие, в отличие от `git push` тега из локальной среды, который у этого репо run не рождает — факт из отладки 2026-12-21):
  1. правка `app/build.gradle.kts` (versionCode/versionName) → `git commit` → `git push origin main` (этот push сам запускает `release.yml`: собрать+подписать+залить `GigaAssist-v<versionName>.apk` в релиз тега, clobber — тот же путь, что manual);
  2. `gh release create v<versionName> --repo ntvampire/GigaAssist` (создание тега ЧЕРЕЗ gh репо-эмиттит run; пустой релиз с тегом можно не наполнять — workflow зальёт APK clobber-ом; если тег уже есть — `gh release upload v<versionName> GigaAssist-v<versionName>.apk --clobber`).
  * Workflow `.github/workflows/release.yml`: триггеры `push: branches: [main]` (доказан: run создаётся в секунды), `push: tags: ['v*']` (оставлен для случая когда тег создан API/gh), `workflow_dispatch`. Имя APK берётся из `versionName` gradle (не из `GITHUB_REF_NAME`) — корректно на любом триггере. Fail-fast «тег ≠ versionName» выполняется только при push тега (`if: startsWith(github.ref, 'refs/tags/')`), на main-push/dispatch сборка идёт.
* Имя релизного APK в GitHub: `GigaAssist-v<tag>.apk` (например `GigaAssist-v1.1.0.apk`) — файл переименовывает workflow при загрузке в релиз; локально после `assembleRelease` остаётся `app/build/outputs/apk/release/app-release.apk`.
* Сборка/подпись в CI: keystore декодируется из secret `RELEASE_KEYSTORE_BASE64` в `$RUNNER_TEMP` (в репо и в логах не появляется), пароли — только из secrets (`RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`); в коде, `gradle.properties` и коммитах секретов нет. APK универсальный: arm64-v8a + armeabi-v7a + x86 + x86_64 (один файл на любую архитектуру устройства).

## Выбор помощника в системе
Чтобы назначить GigaAssist помощником по умолчанию:
1. Откройте **Настройки** → **Приложения** → **Приложения по умолчанию**.
2. Найдите пункт **Цифровой помощник по умолчанию**.
3. Выберите **GigaAssist**.

## Что работает и ограничения
* **Вызов:** Долгое нажатие «Домой» / свайп (системный механизм `ACTION_ASSIST`).
* **Контекст экрана:** всегда передаются текст view-иерархии (`AssistStructure`) И скриншот-изображение экрана (base64 PNG в `image_url` запроса GigaChat). Тумблера нет — изображение отправляется при каждом вызове системного помощника. Приём изображений в облаке cloud.ru подтверждён.
* **Голос:** Системное распознавание (`RecognizerIntent`) или on-device STT (настраивается).
* **Ограничения:**
    * В окнах с флагом `FLAG_SECURE` (банки, приватные вкладки) контекст экрана недоступен.
    * Скриншот может быть вырезан/пуст у части OEM и в `FLAG_SECURE`-окнах — тогда в запрос уходит только текст (изображение отсутствует), отправка остаётся «всегда», просто картинка null.
    * Фраза-триггер («Окей, GigaAssist») не поддерживается — это системное ограничение для сторонних приложений.
    * Работа под «белыми списками» интернета: локальные функции работают, но ответы GigaChat требуют доступа к хостам cloud.ru.

## Настройки приложения
Доступны через иконку шестеренки в полном чате:
* Ввод и проверка API-ключа cloud.ru.
* Выбор движка голосового ввода (Системный / On-device).
* Озвучка ответов (вкл/выкл в чате).
* Отключение оптимизации батареи для приложения (для стабильной работы сервиса в фоне).
* Информация о версии и ограничениях.