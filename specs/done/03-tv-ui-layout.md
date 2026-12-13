# Задача 03: Вёрстка экрана для Android TV (D-Pad)
Status: Done

## Цель
Подготовить XML-разметку `activity_main.xml` и селекторы фокуса для
удобного управления с пульта телевизора.

## Стек компонентов
- Используем классический Android View (XML) / Material Components (указать нужное).
- Не смешивать атрибуты стандартного SDK (`android:`) и библиотеки Material (`app:`).

## Требования
1. **Селекторы фокуса (`res/drawable/`):**
    - Создай drawable-селекторы для кнопок и полей ввода, чтобы при
      фокусе с пульта (`state_focused="true"`) элемент выделялся яркой
      рамкой или контрастным фоном, а в неактивном состоянии
      (`state_enabled="false"`) выглядел приглушённым.
2. **Разметка `res/layout/activity_main.xml`:**
    - Корневой контейнер: `ScrollView` с фоном `#121212`, внутри
      вертикальный `LinearLayout` (`gravity="center_horizontal"`,
      `paddingStart="48dp"`, `paddingEnd="48dp"`, `paddingTop="27dp"`,
      `paddingBottom="27dp"`).
    - Элементы сверху вниз (единая колонка шириной `500dp`):
        1. `TextView` (`id="@+id/tvTitle"`): текст «PLSUpdater»,
           `#FFFFFF`, `24sp`, `bold`, отступ снизу `16dp`.
        2. `EditText` (`id="@+id/etUrl"`):
           `hint="URL плейлиста (http:// или https://)"`,
           `inputType="textUri"`, `singleLine="true"`, ширина `500dp`,
           цвет текста `#FFFFFF`, `textColorHint="#888888"`,
           `focusable="true"`, отступ снизу `12dp`.
        3. `EditText` (`id="@+id/etPath"`):
           `hint="Путь в папке Download (например: playlist.m3u)"`,
           `inputType="text"`, `singleLine="true"`, ширина `500dp`,
           цвет текста `#FFFFFF`, `textColorHint="#888888"`,
           `focusable="true"`, отступ снизу `12dp`.
        4. Строка выбора интервала (`LinearLayout`,
           `id="@+id/layoutInterval"`, `orientation="horizontal"`, ширина
           `500dp`, `gravity="center_vertical"`, отступ снизу `16dp`):
            - `TextView`: текст «Интервал обновления:», `#E0E0E0`, `16sp`,
              `layout_weight="1"`.
            - `Button` (`id="@+id/btnIntervalDown"`): текст `▼`, ширина
              `56dp`, `focusable="true"`.
            - `TextView` (`id="@+id/tvIntervalValue"`): текст по умолчанию
              «0ч 15мин», ширина `130dp`, `gravity="center"`, `#FFFFFF`,
              `18sp`, `bold`.
            - `Button` (`id="@+id/btnIntervalUp"`): текст `▲`, ширина
              `56dp`, `focusable="true"`.
        5. `TextView` (`id="@+id/tvStatus"`): текст по умолчанию «Статус: не
           запущено», `#E0E0E0`, `16sp`, ширина `500dp`, `gravity="center"`,
           отступ снизу `8dp`.
        6. `TextView` (`id="@+id/tvLastSync"`): текст по умолчанию
           «Последнее обновление: никогда», `#B0B0B0`, `14sp`, ширина
           `500dp`, `gravity="center"`, отступ снизу `20dp`.
        7. Кнопка разового обновления (`Button`, `id="@+id/btnSyncNow"`):
           текст «Обновить сейчас», ширина `500dp`, `focusable="true"`,
           отступ снизу `12dp`.
        8. Горизонтальный ряд кнопок управления (`LinearLayout`,
           `orientation="horizontal"`, ширина `500dp`,
           `gravity="center"`):
            - `Button` (`id="@+id/btnStart"`): текст «Старт», ширина `0dp`,
              `layout_weight="1"`, `focusable="true"`, отступ справа `8dp`.
            - `Button` (`id="@+id/btnStop"`): текст «Стоп», ширина `0dp`,
              `layout_weight="1"`, `focusable="true"`, отступ слева `8dp`.
3. **Навигация D-Pad:**
    - Явно задай `nextFocusUp`, `nextFocusDown`, `nextFocusLeft`,
      `nextFocusRight`:
        - от `btnIntervalDown` / `btnIntervalUp` вниз (`nextFocusDown`)
          фокус переходит на `btnSyncNow`;
        - от `btnSyncNow` вверх (`nextFocusUp`) — на `btnIntervalUp`, а
          вниз (`nextFocusDown`) — на `btnStart` (или `btnStop`, если
          `btnStart` неактивна);
        - между `btnStart` и `btnStop` настроены `nextFocusRight` /
          `nextFocusLeft`, а вверх (`nextFocusUp`) с обеих кнопок фокус
          возвращается на `btnSyncNow`.

## Критерии приёмки
- [ ] Разметка `activity_main.xml` и селекторы фокуса созданы без ошибок
  ресурсов.
- [ ] Кнопка «Обновить сейчас» расположена над парой кнопок «Старт» и
  «Стоп» и выровнена по общей ширине `500dp`.
- [ ] Все интерактивные элементы имеют `focusable="true"` и связные
  переходы D-Pad.
