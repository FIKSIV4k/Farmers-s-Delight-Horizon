# SliceBoard — CraftEngine

Русская инструкция по настройке SliceBoard 2.0.0 с CraftEngine 26.8.1.

## Установка

1. Установите CraftEngine 26.8.1 и Farmer's Delight Paperized — CraftEngine port.
2. Поместите SliceBoardBridge-1.0.0.jar в папку plugins/.
3. Поместите SliceBoard-2.0.0-CraftEngine.jar в папку plugins/.
4. Скопируйте config.yml в plugins/SliceBoard/.
5. Перезапустите сервер. Не используйте /reload.

Порядок загрузки: CraftEngine → SliceBoardBridge → SliceBoard.

## Настройка

Используется мебель farmersdelight:cutting_board и четыре ножа:
- farmersdelight:iron_knife
- farmersdelight:golden_knife
- farmersdelight:diamond_knife
- farmersdelight:netherite_knife

Важно: type: IA сохранён из-за формата оригинального SliceBoard 2.0.0. В этой сборке он обозначает кастомный предмет CraftEngine; в поле id указывается ID CraftEngine, не ItemsAdder.

Команда: /slice reload. Право: slice.reload.
