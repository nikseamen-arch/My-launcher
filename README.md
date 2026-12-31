# My Launcher

<img src="docs/my-launcher-icon.png" width="96" alt="Иконка My Launcher">

Лаунчер для Android, сделанный прежде всего под Samsung Galaxy Fold: стеклянное оформление, погода на обоях, новости и трафик Wi-Fi рядом с рабочим столом.

Это **самостоятельная переделка** [Vulcan Launcher](https://github.com/krishnanunnir/vulcan-launcher) 0.37.3 (автор Krishnanunni R, лицензия MIT). Автор Vulcan к ней отношения не имеет: об ошибках этой программы пишите [сюда](https://github.com/nikseamen-arch/My-launcher/issues), а не ему.

## Что добавлено к Vulcan

- **Стекло:** темы для дока, меню приложений, папок, значков и настроек.
- **Fold:** у внутреннего экрана свой стол, своя сетка и свой док.
- **Погода на столе:** дождь, снег, туман, солнце и гроза поверх ваших обоев. Нужна программа «Часы и погода».
- **Новости:** страница слева от первого стола. Нужна программа Premium News.
- **Wi-Fi:** страница с трафиком и предупреждениями. Нужна программа WiFi Traffic.
- **Выдвижная панель дока:** приложения по касанию стола, три варианта индикатора уведомлений и сохранение жестов двойного тапа.
- **Умные папки:** сортировка приложений по назначению на самом телефоне, по желанию с помощью вашего Cloudflare AI.

Новости, Wi-Fi и погода работают только с программами того же автора и той же подписью. Без них лаунчер работает как обычный.

Всё остальное (сетки, жесты, наборы значков, поиск, резервная копия) досталось от Vulcan, описание в [docs/GUIDE.md](docs/GUIDE.md).

## Установка

APK лежит на странице [Releases](https://github.com/nikseamen-arch/My-launcher/releases). Это первый выпуск, возможны ошибки. Нужен Android 8 или новее.

## Интернет и данные

Рекламы и аналитики нет. В сеть лаунчер выходит только по вашему нажатию и только к вашему адресу Cloudflare AI. Разрешения описаны в [docs/PERMISSIONS.md](docs/PERMISSIONS.md).

## Для разработчиков

Основная ветка: `main`. Состояние проекта в [PROJECT.md](PROJECT.md), изменения в [CHANGELOG.md](CHANGELOG.md), устройство кода в [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md). Файлы сайта и магазинов в `docs/` и `fastlane/` остались от Vulcan и описывают его.

## Лицензия

[MIT](LICENSE), © Krishnanunni R и участники Vulcan Launcher.

---

**My Launcher** is an independent modification of [Vulcan Launcher](https://github.com/krishnanunnir/vulcan-launcher) (MIT), made mainly for the Samsung Galaxy Fold: glass themes, a separate layout for the inner screen, weather over your wallpaper, and news and Wi-Fi pages fed by companion apps. It is not affiliated with Vulcan's author; please report problems here, not to him.
