# Задача: Адаптация ресурсов и манифеста под minSdk 24 и Android TV
Status: Done

## Контекст и цель
Минимальная версия SDK проекта понижается до `minSdk = 24` (Android 7.0).
Необходимо обновить настройки сборки, устранить ошибки компиляции ресурсов
AAPT (связанные с `<adaptive-icon>`), обеспечить совместимость иконок со
старыми версиями Android и настроить `AndroidManifest.xml` для отображения
приложения в лаунчере Android TV.

Соблюдать все архитектурные и UI-ограничения из корневого `spec.md`.

---

## Требования и план работ

### 1. Исправление адаптивных иконок (API 26+ vs API 24-25)
- Проверить директорию `app/src/main/res/mipmap-anydpi/`.
- Перенести все XML-файлы с тегом `<adaptive-icon>` (`ic_launcher.xml`,
  `ic_launcher_round.xml`) в директорию `res/mipmap-anydpi-v26/`.
- Удалить пустую директорию `res/mipmap-anydpi/`, чтобы избежать ошибки
  компиляции `<adaptive-icon> elements require a sdk version of at least 26`.
- Проверить наличие растровых fallback-иконок (`ic_launcher.png`) в
  директориях `mipmap-mdpi`, `mipmap-hdpi`, `mipmap-xhdpi`, `mipmap-xxhdpi`,
  `mipmap-xxxhdpi` для устройств с API 24-25. Если каких-то PNG не хватает,
  сообщить пользователю в отчёте о необходимости сгенерировать их через
  Android Studio (Image Asset Studio).

### 2. Настройка баннера, сети и AndroidManifest.xml для Android TV
- Проверить наличие ТВ-баннера (`banner.png` или векторного/shape drawable
  `ic_banner.xml` размером `320x180dp`) в `res/drawable/` или
  `res/drawable-xhdpi/`. При отсутствии создать базовый XML-баннер с
  названием приложения или логотипом.
- В `AndroidManifest.xml` внутри тега `<application>` убедиться в наличии
  атрибута `android:banner="@drawable/..."`.
- Проверить наличие деклараций совместимости с Android TV:
  - `<uses-feature android:name="android.software.leanback" android:required="false" />`
  - `<uses-feature android:name="android.hardware.touchscreen" android:required="false" />`
- В главной `Activity` добавить категорию запуска для ТВ-лаунчера:
  `<category android:name="android.intent.category.LEANBACK_LAUNCHER" />`
  (сохранив `android.intent.category.LAUNCHER` для совместимости).
- **Сетевая безопасность (Cleartext HTTP):** если приложение загружает
  плейлисты или медиапотоки по незашифрованному `http://`, создать
  `res/xml/network_security_config.xml` с разрешением
  `cleartextTrafficPermitted="true"` и подключить его в `AndroidManifest.xml`
  через `android:networkSecurityConfig="@xml/network_security_config"` (для
  корректной работы на Android 9+ / API 28+).

### 3. Обновление minSdk и проверка совместимости API 24 в Gradle и коде
- Открыть `app/build.gradle.kts` (или `app/build.gradle`) и **изменить**
  значение `minSdk` (или `minSdkVersion`) на `24`.
- Проверить весь Kotlin/Java код на наличие вызовов API, добавленных в
  Android 8.0+ (API 26–29), и обернуть их в проверку `Build.VERSION.SDK_INT`
  либо заменить на совместимые аналоги из `androidx.core`.
- Если в коде используются классы `java.time.*`, включить в `compileOptions`
  поддержку `isCoreLibraryDesugaringEnabled = true` и добавить зависимость
  `coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.4")` (или
  актуальную версию из каталога зависимостей проекта).

---

## Критерии приёмки (Definition of Done)
- В `app/build.gradle.kts` установлено значение `minSdk = 24`.
- В проекте отсутствует папка `res/mipmap-anydpi/` с тегами `<adaptive-icon>`.
- В `AndroidManifest.xml` настроены `android:banner`, `LEANBACK_LAUNCHER`,
  `uses-feature` для телевизоров и `networkSecurityConfig` (при работе с HTTP).
- Сборка ресурсов (`./gradlew processDebugResources`) проходит без ошибок
  `error:` (если запуск Gradle не запрещён локальными правилами агента).
