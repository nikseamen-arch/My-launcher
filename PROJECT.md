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
