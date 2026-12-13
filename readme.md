Поддерживает актуальным плейлист с локального медиасервера на телевизоре. 

Интерфейс простой, предполагается, что работать будет все время в фоне
![MainActivity](/doc/MainActivity.jpg)


Написан с использованием агента Codex. Можно использовать Codex Web, добавляем задачу,
архивируем проект, удаляем все, чтоб не тратить токены:
`/.gradle` 
`/.idea`
`/app/src/androidTest`
`/app/src/test`
`/app/.gitignore`
`/build`
`/doc`
`/gradle`  (кроме `libs.versions.toml`)
`/keystore`
`.gitignore`
`gradle*`
`LICENSE`
`local.properties`
`readme.md`

Новую задачу добавить в spesc/todo и написать агенту:
`Выполни задачу по регламенту из AGENTS.md` или `Выполни задачу 07 по регламенту из AGENTS.md`

Сборка
`gradle assembleRelease`
