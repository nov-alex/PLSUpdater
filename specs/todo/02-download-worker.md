# Задача 02: Фоновый воркер загрузки плейлиста
Status: Todo

## Цель
Создать класс `FileDownloadWorker extends Worker` для загрузки файла в
папку `Download` с двухуровневой проверкой актуальности на сервере.

## Требования
1. **Константы и входные данные (`InputData`):**
    - Ключ `KEY_FORCE_DOWNLOAD` (`"force_download"`, boolean, по умолчанию
      `false`). При ручном запуске передаётся `true`, при плановом по
      таймеру — `false`.
    - Константа имени задачи: `UNIQUE_WORK_NAME = "pls_periodic_download"`.
2. **Проверка обновлений на сервере (если `force_download == false` и
   целевой файл уже физически есть в папке `Download`):**
    - Открывает HTTP `GET` соединение по `playlist_url` через
      `HttpURLConnection` (таймауты подключения и чтения — 5 сек,
      `setInstanceFollowRedirects(true)`).
    - Подставляет условные заголовки из `PrefsManager` (если не пустые):
      `If-None-Match` (`etag`) и `If-Modified-Since` (`last_modified`).
    - **Вариант А (сервер поддерживает `304`):** если пришёл код
      **HTTP `304 Not Modified`**, закрывает соединение (`disconnect()`),
      записывает текущее время в `last_download_time`
      (`dd.MM.yyyy HH:mm:ss`), очищает `last_error` и возвращает
      `Result.success()`.
    - **Вариант Б (сервер вернул HTTP `200 OK`):** до чтения
      `InputStream` проверяет заголовки `ETag`, `Last-Modified` и
      `Content-Length`. Если хотя бы один заголовок есть в ответе и все
      присутствующие заголовки совпадают с сохранёнными в `PrefsManager`,
      закрывает соединение без чтения тела файла, обновляет
      `last_download_time` и возвращает `Result.success()`.
3. **Скачивание и запись в общую папку `Download`:**
    - Выполняется, если `force_download == true`, файла нет на диске,
      заголовки отсутствуют на сервере или метаданные изменились.
    - При коде ответа != `200` (и не `304` при `force_download == false`)
      записывает текст ошибки (`Ошибка HTTP: код <код>`) в `last_error`,
      ставит `is_service_enabled = false`, отменяет задачу
      `WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)`
      и возвращает `Result.failure()`.
    - Сохраняет данные в папку `Download` по пути `save_relative_path` с
      перезаписью (без копий вида `(1)`):
        - **Android 10+ (API 29+):** через `MediaStore.Downloads` с учётом
          `RELATIVE_PATH` (`Download/` или `Download/<подпапка>/`) и
          `DISPLAY_NAME`. Перед записью удаляет или перезаписывает
          существующую запись с тем же именем и путём.
        - **Android 9 и ниже (API 28-):** через `File` в
          `Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)`,
          создавая подпапки через `mkdirs()`.
    - При ошибке записи на диск сохраняет описание ошибки в `last_error`,
      ставит `is_service_enabled = false`, отменяет уникальную задачу и
      возвращает `Result.failure()`.
    - При успехе сохраняет свежие `etag`, `last_modified`, `content_length`,
      обновляет `last_download_time`, очищает `last_error` и возвращает
      `Result.success()`.

## Критерии приёмки
- [ ] Поддержаны ответы `304 Not Modified` и сверка заголовков при
  `200 OK`.
- [ ] Файл корректно перезаписывается в `Download` на Android 9 и
  Android 10+ без дубликатов.
- [ ] При любой ошибке задача отменяется, а причина записывается в
  `PrefsManager`.
