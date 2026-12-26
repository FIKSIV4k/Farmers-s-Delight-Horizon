# SliceBoard CraftEngine Bridge

Адаптер для SliceBoard 2.0.0 и CraftEngine 26.8.1 на Paper/Purpur 26.2.

## Для чего нужен мост

Оригинальный SliceBoard 2.0.0 жёстко зависит от ItemsAdder и вызывает его API при обработке мебели и кастомных предметов. Мост заменяет только требуемую SliceBoard поверхность API:

- CustomStack.byItemStack(...) и getInstance(...) перенаправляются на CraftEngineItems;
- события мебели CraftEngine преобразуются в события, которые ожидает SliceBoard;
- взаимодействия с мебелью обрабатываются только для основной руки, чтобы не выполнить нарезку дважды.

Плагин не требует установленного ItemsAdder. Пакеты dev.lone.itemsadder.api внутри JAR — только небольшой слой совместимости, не сам ItemsAdder.

## Сборка

Требуется JDK 21+ и Maven.

    mvn --batch-mode clean package

Результат: target/SliceBoardBridge-1.0.0.jar.

## Установка

1. Установить CraftEngine 26.8.1.
2. Установить SliceBoardBridge-1.0.0.jar.
3. Установить патченный SliceBoard-2.0.0-CraftEngine.jar, у которого в plugin.yml зависимость SliceBoardBridge.
4. Убедиться, что ID доски и ножей в конфиге SliceBoard совпадают с ID в наборе Farmer's Delight.

Порядок загрузки: CraftEngine → SliceBoardBridge → SliceBoard.

## Проверенные API CraftEngine 26.8.1

Используются публичные классы и методы:

- CraftEngineItems.getCustomItemId(ItemStack)
- CraftEngineItems.byId(String)
- BukkitItemDefinition.buildBukkitItem()
- FurnitureInteractEvent.player()/hand()/furniture()
- FurnitureBreakEvent.player()/furniture()
- BukkitFurniture.id()/getBukkitEntity()
- Key.asString()

Проверка API выполнялась по предоставленному пользователем JAR CraftEngine 26.8.1. Живой запуск на Purpur пока не подтверждён; проверять на резервной копии сервера.
