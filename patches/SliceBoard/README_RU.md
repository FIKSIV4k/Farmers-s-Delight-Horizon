# Патч SliceBoard для CraftEngine 26.12.1

Оригинальный SliceBoard 2.0.0 использует API ItemsAdder для кастомных предметов и событий мебели. В Farmer's Delight Paperized разделочная доска реализована как Custom Block CraftEngine, поэтому простая замена зависимости в plugin.yml не работает.

Для совместимости:
- Paper plugin SliceBoardBridge слушает CraftEngine CustomBlockInteractEvent/CustomBlockBreakEvent.
- Bridge создаёт невидимую persistent ItemDisplay-сущность-якорь, чтобы не переписывать хранилище станций SliceBoard.
- Три класса dev.lone.itemsadder.api размещаются внутри JAR самого SliceBoard, чтобы listener находил event classes через собственный classloader.
- CustomStack перенаправляет чтение и создание кастомных предметов на CraftEngineItems.
- Конфигурация SliceBoard оставляет исторические ia_furniture_ids и type: IA, но использует ID CraftEngine.

Проверка на реальном Purpur 26.2 должна включать запуск, установку cutting_board, размещение продукта, нарезку ножом, получение результата и разрушение доски.
