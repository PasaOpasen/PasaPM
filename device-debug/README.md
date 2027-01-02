# Проверка на телефоне

Эта папка хранит локальные команды для повторной проверки Pasa PM по USB. Код приложения сюда не кладётся.

## Что нужно перед сессией

1. Телефон подключён, отладка по USB включена, `adb devices` показывает `device`.
2. На телефоне стоит сборка `com.pasa.pm`.
3. Телефон разблокирован. Если появился PIN, его вводит человек.

Не удаляйте установленное приложение ради проверки: удаление стирает локальную базу. Сначала сохраните копию.

## Быстрый старт

```bash
cd /home/pasa/Hobby/PasaPM
python3 device-debug/pasa_adb.py prepare
python3 device-debug/pasa_adb.py status
python3 device-debug/pasa_adb.py dump
python3 device-debug/pasa_adb.py shot resplans
python3 device-debug/pasa_adb.py tab Респланы
python3 device-debug/pasa_adb.py tab Команды
python3 device-debug/pasa_adb.py tab Найм
python3 device-debug/pasa_adb.py settings
python3 device-debug/pasa_adb.py fab
```

Скриншоты и XML складываются в `device-debug/out/`.

## Полезные системные проверки

```bash
adb shell pidof com.pasa.pm
adb shell dumpsys window | grep -E "isKeyguardShowing|mCurrentFocus"
adb shell dumpsys activity activities | grep com.pasa.pm
```

## Как смотреть экран

Сначала `dump`, потом `shot`. После нажатия вкладки или кнопки подождите около секунды: дерево доступности иногда обновляется раньше картинки.

`adb shell input text` кириллицу не вводит. Ищите элемент через dump и нажимайте по координатам.

Не делайте длинный свайп от центра экрана вниз: он может открыть шторку или задеть системный жест.

## Чего не делать без отдельной просьбы

- Не удаляйте приложение.
- Не восстанавливайте копию поверх данных пользователя.
- Не удаляйте проекты, команды, кандидатов и файл копии пользователя.
- Не угадывайте PIN.
