# My Launcher

Основа: Vulcan Launcher v0.37.1 (MIT, © Krishnanunni R), https://github.com/krishnanunnir/vulcan-launcher
Лицензия в LICENSE сохраняется.

- applicationId: com.premiumnews.launcher (пакет кода остаётся dev.vulcanlauncher)
- Подпись: ключ Premium News (alias premiumnews), секреты KEYSTORE_BASE64 и KEYSTORE_PASSWORD
- Сборка: GitHub Actions, workflow APK
- INTERNET в лаунчер не добавляется: новости он читает из Premium News на телефоне

## План
1. Страница новостей слева (свайп вправо с первого стола), с выключателем: макет A + AI-резюме из C.
2. Стили Light Frost / Smoked Glass / Graphite для нижней панели и подложек виджетов.
3. Виджеты (часы, WiFi-traffic, FoldCounter, радио) под те же стили.

Макеты: https://claude.ai/artifact/8BeJ3cZsPVHceidU9bqprt

## Страница новостей

Свайп вправо с первого стола. Читает ленту из Premium News 1.8.0+ (`content://com.premiumnews.reader.feed`, только та же подпись). Настройки → Страница «Сейчас»: выключатель и выбор «Новости / Карточки». У лаунчера по-прежнему нет доступа в интернет.

## Оформление «стекло»

`model/GlassStyle.kt` (темы graphite / smoked / frost и общие ползунки), `ui/Glass.kt` (рисование). Док рисует стекло сам (`GlassBox`), размытие Samsung только размывает. На странице новостей одно размытие на всю страницу, карточки без своего. Этапы ТЗ: 1 темы и 2 новости готовы; 3 меню приложений (`pageGlass` в `Drawer.kt`) тоже; дальше 4 подложка значков, 5 превью и оставшиеся регуляторы. Не трогать без просьбы: виджеты, раскладки Fold, картинки в режиме «Без фото».

## Подложка под значки (этап 4)

`iconGlass` (по умолчанию включён): `icons/GlassIcon.kt` кладёт логотип на стекло темы; цветной фон значка окрашивает стекло. С набором значков не действует. Настройка: Оформление → форма значков → вторая вкладка. Бюджет настроек 154 (согласие владельца: «делай с выключателем»).
