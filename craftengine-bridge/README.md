# SliceBoard CraftEngine Bridge 1.1.0

Адаптер для **CraftEngine 26.12.1 + Purpur 26.2**.

## Почему это Paper plugin

CraftEngine 26.12.1 устанавливается как Paper plugin и описывает зависимости в `paper-plugin.yml`. Поэтому мост также использует `paper-plugin.yml` и объявляет CraftEngine в `dependencies.server` с `join-classpath: true`. Не заменяйте его на старый `plugin.yml` с `depend: CraftEngine`.

## Что делает мост

- Подписывается на CraftEngine `CustomBlockInteractEvent` и `CustomBlockBreakEvent`.
- Обрабатывает именно `farmersdelight:cutting_board`, потому что в пакете Farmer's Delight это custom block, а не furniture.
- Обрабатывает только `RIGHT_CLICK` главной рукой; разрушение не провоцирует повторную нарезку.
- Создаёт невидимый ItemDisplay-якорь с PDC для совместимости со старой моделью SliceBoard, находит его локально около доски и удаляет после разрушения.
- Вызывает совместимые события SliceBoard через classloader самого SliceBoard.

## Сборка

Требуется JDK 25 и Maven:

    mvn --batch-mode clean verify

Результат: `target/SliceBoardBridge-1.1.0.jar`.

## API CraftEngine 26.12.1

Используются реальные API-сигнатуры, проверенные по предоставленному JAR:
- `CustomBlockInteractEvent.action()/hand()/bukkitBlock()/customBlock()/player()`
- `CustomBlockBreakEvent.player()/bukkitBlock()/customBlock()`
- `BukkitServerPlayer.platformPlayer()`
- `BlockDefinition.id()`
- `Key.asString()`

Тест на запущенном сервере Purpur в CI невозможен; обязательно проверяйте на копии сервера.
