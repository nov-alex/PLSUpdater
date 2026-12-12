# Задача 04: Логика MainActivity и управление задачами
Status: Todo

## Цель
Связать разметку `activity_main.xml`, хранилище `PrefsManager` и воркер
`FileDownloadWorker` внутри `MainActivity.java`.

## Требования
1. **Инициализация экрана (`onCreate`):**
    - Подставляет сохранённые `playlist_url`, `save_relative_path` и
      `interval_minutes` в элементы UI.
    - Если `is_service_enabled == false` (первая установка или ранее
      остановлено/отменено): **НЕ запускает** `WorkManager`. Если
      `last_error` не пустой — выводит `Задача отменена: <last_error>`
      цветом `#FF6B6B`, иначе — `Статус: не запущено (укажите настройки и
     нажмите Старт)`.
    - Если `is_service_enabled == true`: гарантирует наличие периодической
      задачи в `WorkManager` (`ExistingPeriodicWorkPolicy.KEEP`).
    - Ставит стартовый фокус пульта: на `etUrl` (если URL пустой) или на
      `btnSyncNow` (если задача уже настроена).
2. **Выбор интервала (`btnIntervalDown` и `btnIntervalUp`):**
    - Диапазон от `15` до `720` минут (`0ч 15мин` .. `12ч 00мин`), шаг
      `5` минут. Формат вывода в `tvIntervalValue`:
      `String.format(Locale.ROOT, "%dч %02dмин", min / 60, min % 60)`.
    - Сразу сохраняет выбранное значение в `PrefsManager`. Если при этом
      `is_service_enabled == true`, перезапускает периодическую задачу
      `WorkManager` (`ExistingPeriodicWorkPolicy.REPLACE`) с новым
      интервалом и `force_download = false`.
3. **Кнопки «Старт» (`btnStart`) и «Обновить сейчас» (`btnSyncNow`):**
    - Проверяет, что URL начинается с `http://` или `https://` и путь не
      пустой (при ошибке выводит причину в `tvStatus` цветом `#FF6B6B`).
    - На Android 9 и ниже (`Build.VERSION.SDK_INT <= Build.VERSION_CODES.P`)
      проверяет `Manifest.permission.WRITE_EXTERNAL_STORAGE`. При
      отсутствии запрашивает разрешение (`ActivityCompat.requestPermissions`)
      и продолжает действие в `onRequestPermissionsResult` (при отказе
      выводит `Задача отменена: нет разрешения на запись`).
    - Если введённый URL или путь отличаются от сохранённых в
      `PrefsManager`, вызывает `prefsManager.clearCacheMetadata()`.
    - Сохраняет актуальные настройки в `PrefsManager`.
    - При «Старт»: ставит `is_service_enabled = true` и запускает
      `enqueueUniquePeriodicWork(UNIQUE_WORK_NAME, ExistingPeriodicWorkPolicy.REPLACE, ...)`
      с интервалом `interval_minutes`, ограничением
      `NetworkType.CONNECTED` и `force_download = true`.
    - При «Обновить сейчас»: запускает `OneTimeWorkRequest` с
      `force_download = true` (не меняя `is_service_enabled`).
4. **Кнопка «Стоп» (`btnStop`) и наблюдение (`LiveData`):**
    - При нажатии «Стоп»: ставит `is_service_enabled = false`, очищает
      `last_error`, вызывает `cancelUniqueWork(UNIQUE_WORK_NAME)` и
      выводит в `tvStatus` «Задача отменена пользователем».
    - Подписывается на `getWorkInfosForUniqueWorkLiveData(UNIQUE_WORK_NAME)`
      (а также на `LiveData` разовой задачи `OneTimeWorkRequest`):
        - Обновляет `tvLastSync` из `PrefsManager`.
        - При активной задаче (`ENQUEUED`, `RUNNING`, `BLOCKED`) и
          `is_service_enabled == true` выводит `Задача активна (<состояние>)`
          цветом `#6BCB77`, делает `btnStart` неактивной, `btnStop` активной
          (если фокус был на `btnStart`, переводит его на `btnStop`).
        - При отмене или ошибке (`CANCELLED`, `FAILED` или
          `is_service_enabled == false`) делает `btnStart` активной, `btnStop`
          неактивной, и если в `PrefsManager` есть `last_error`, выводит
          `Задача отменена: <last_error>` цветом `#FF6B6B`.

## Критерии приёмки
- [ ] После чистой установки фоновая задача не стартует до нажатия
  «Старт».
- [ ] При изменении URL/пути метаданные сбрасываются, а при ошибке
  проверки/загрузки статус переходит в «Задача отменена» с текстом
  ошибки.
- [ ] Интервал обновляется с шагом 5 минут и применяется к
  `WorkManager`.
- [ ] Фокус с пульта не теряется при смене состояния кнопок.
