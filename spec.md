# Техническая спецификация проекта (Android TV)

## 1. Целевая платформа и стек технологий
- **Платформа:** Android TV (управление исключительно с D-pad / ТВ-пульта,
  без тач-событий).
- **Минимальная версия SDK:** `minSdk = 24` (Android 7.0). Любые системные API
  из Android 8.0+ (API 26+) оборачивать в проверку `Build.VERSION.SDK_INT`
  или использовать аналоги из `androidx.core` (`ContextCompat`, `ViewCompat`).
- **Поддержка Java 8+ API (Desugaring):** для использования `java.time.*` и
  современных API коллекций на API 24-25 в `app/build.gradle.kts` должен быть
  включён `isCoreLibraryDesugaringEnabled = true`.
- **Сетевой трафик (HTTP/HTTPS):** для работы `http://` ссылок (плейлисты,
  локальные серверы) на API 28+ использовать настройку безопасности сети
  через `res/xml/network_security_config.xml`.
- **Проверка сети:** Наличие сети проверять через
  `ConnectivityManager` и `NetworkCapabilities` (с поддержкой Ethernet,
  Wi-Fi и `NET_CAPABILITY_INTERNET`, без `NET_CAPABILITY_VALIDATED` и без
  устаревшего `NetworkInfo`).
- **UI-фреймворк:** Классический Android View (XML) + библиотека
  `androidx.appcompat:appcompat`.
- **Строгое ограничение:** Библиотеку **Material Components
  (`com.google.android.material.*`) не используем**. Запрещено добавлять
  зависимости и теги `TextInputLayout`, `MaterialButton`,
  `ShapeableImageView` и аналогичные.
- **Темы оформления:** Использовать только темы семейства `Theme.AppCompat`
  (например, `Theme.AppCompat.NoActionBar`).


## 2. Правила XML-разметки и ресурсов (AppCompat)
- **Обычный `EditText`:** для цвета подсказки использовать ТОЛЬКО
  `android:textColorHint`. Атрибуты `android:hintTextColor` и
  `app:hintTextColor` не существуют в SDK/AppCompat и вызывают ошибку
  компиляции AAPT.
- **Атрибуты AppCompat (`app:`):** для обратной совместимости использовать
  префикс `app:` вместо `android:` там, где это требует AppCompat
  (`app:srcCompat` для `ImageView`, `app:backgroundTint`, `app:tint`,
  `app:fontFamily`).
- **Скругления, рамки и фоны:** не выдумывать атрибуты из Material Design
  (`cornerRadius`, `boxStrokeColor`, `strokeWidth`). Для стилизации границ и
  скругления углов создавать XML `shape` drawable в папке `res/drawable/`.
- **Адаптивные иконки (`<adaptive-icon>`):** размещать строго в директории
  `res/mipmap-anydpi-v26/` (никогда в `res/mipmap-anydpi/`), а для API 24-25
  обеспечить наличие растровых PNG в `res/mipmap-*dpi/`.
- **Отступы (Overscan):** учитывать безопасную зону телевизора (Safe Area) —
  внешние отступы корневых контейнеров должны быть не менее `24dp`
  сверху/снизу и `48dp` слева/справа.


## 3. Навигация с ТВ-пульта (D-pad и Фокус)
- **Фокусируемость:** Все интерактивные элементы (`Button`, `EditText`,
  кликабельные контейнеры) обязаны иметь `android:focusable="true"` и
  `android:focusableInTouchMode="true"` (для `EditText`).
- **Визуальная индикация фокуса:** Каждый интерактивный элемент обязан иметь
  фон-селектор (`selector` в `res/drawable/`) с явно описанным состоянием
  `android:state_focused="true"`, чтобы пользователь видел, где находится
  курсор пульта. Не полагаться на стандартный `ripple` (эффект нажатия
  пальцем).
- **Порядок навигации:** При сложной сетке элементов явно задавать переходы
  фокуса с помощью `android:nextFocusUp`, `android:nextFocusDown`,
  `android:nextFocusLeft`, `android:nextFocusRight`, чтобы фокус не терялся
  и не застревал.
- **Списки:** Для списков использовать `RecyclerView` с контролем фокуса
  (или компоненты `androidx.leanback`, если они подключены в проекте).

## 4. Фоновые задачи (WorkManager на Android TV)
- **Политика обновления:** запрещено использовать устаревший
  `ExistingPeriodicWorkPolicy.REPLACE`. Применять
  `ExistingPeriodicWorkPolicy.UPDATE` (или `CANCEL_AND_REENQUEUE`, если нужен
  полный сброс таймера).
- **Сетевые ограничения (`Constraints`):** использовать только
  `NetworkType.CONNECTED`. Запрещено использовать `NetworkType.UNMETERED`, так
  как проводной Ethernet на многих ТВ-боксах определяется как тарифицируемый.
- **Питание и простой:** запрещено ставить `setRequiresCharging(true)` (на ТВ
  нет батареи). Для тяжёлых задач обновления добавлять
  `setRequiresDeviceIdle(true)` и задержку `setInitialDelay(...)`, чтобы не
  нагружать слабый процессор приставки в момент включения экрана.

## 5. Правила выполнения задач и валидация (Definition of Done)
- При выполнении любой задачи из директории `spec/todo/` строго
  руководствоваться правилами из этого корневого `spec.md`.
- **Проверка сборки:** После любого изменения в `res/` запускать
  `./gradlew processDebugResources` (если это не запрещено локальными
  правилами агента в `.codex/` или настройках среды).
- **Критерий успеха:** Задача не считается выполненной при наличии ошибок
  компиляции (`error:`). Системные предупреждения `[warn]` уровня
  `deprecated` от внутренних плагинов сборки (`com.android.build`,
  `org.jetbrains.kotlin`, Gradle) ошибкой не считаются.
