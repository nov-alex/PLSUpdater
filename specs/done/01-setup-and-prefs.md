# Задача 01: Настройка сборки, манифеста и хранилища
Status: Done

## Цель
Подключить необходимые зависимости, адаптировать `AndroidManifest.xml`
под Android TV и создать класс-обёртку для `SharedPreferences`.

## Требования
1. **Gradle (`app/build.gradle` или `app/build.gradle.kts`):**
    - Проверь текущий `compileSdk` и синтаксис файла сборки.
    - Добавь зависимость `androidx.work:work-runtime:<версия>`,
      подходящую под текущий `compileSdk` (без `-ktx`).
    - Проверь наличие `androidx.appcompat:appcompat` и добавь её при
      отсутствии. 
    - Убедись, что ресурсы тем наследуются от `Theme.AppCompat.*`
2. Проект создан через шаблон `Television` -> `No Activity`, поэтому `MainActivity.java` и
  `res/layout/activity_main.xml` нужно создать с нуля. 
3. **Манифест (`AndroidManifest.xml`):**
    - Пропиши разрешения:
        - `<uses-permission android:name="android.permission.INTERNET" />`
        - `<uses-permission android:name="android.permission.WRITE_EXTERNAL_STORAGE" android:maxSdkVersion="28" />`
    - Добавь аппаратные признаки:
        - `<uses-feature android:name="android.software.leanback" android:required="false" />`
        - `<uses-feature android:name="android.hardware.touchscreen" android:required="false" />`
    - В тег `<application>` добавь `android:banner="@mipmap/ic_launcher"`
      и `android:usesCleartextTraffic="true"`.
    - Зарегистрируй `.MainActivity` с `android:exported="true"` и двумя
      категориями: `android.intent.category.LAUNCHER` и
      `android.intent.category.LEANBACK_LAUNCHER` (создай минимальный
      класс `MainActivity.java` от `AppCompatActivity`, чтобы проект
      сразу компилировался).
3. **Класс `PrefsManager.java` (в основном пакете приложения):**
    - Управляет настройками в `SharedPreferences` (файл `pls_prefs`).
    - Поля и значения по умолчанию:
        - `playlist_url` (String, `""`)
        - `save_relative_path` (String, `"playlist.m3u"`)
        - `interval_minutes` (int, `15`)
        - `is_service_enabled` (boolean, `false`)
        - `etag` (String, `""`)
        - `last_modified` (String, `""`)
        - `content_length` (long, `-1L`)
        - `last_download_time` (String, `""`)
        - `last_error` (String, `""`)
    - Метод `clearCacheMetadata()`: сбрасывает `etag = ""`,
      `last_modified = ""`, `content_length = -1L` и `last_error = ""`.

## Критерии приёмки
- [ ] Библиотека `work-runtime` подключена без Kotlin-зависимостей.
- [ ] Ресурсы тем наследуются от `Theme.AppCompat.*`.
- [ ] В `AndroidManifest.xml` добавлены все разрешения и теги Android TV.
- [ ] Созданы `PrefsManager.java` и базовая `MainActivity.java`.
