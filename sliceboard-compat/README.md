# SliceBoardCompat

Небольшой ItemsAdder API facade для SliceBoard 2.0.x. Классы не должны устанавливаться отдельным plugin JAR: их нужно внедрить в JAR самого SliceBoard, чтобы Bukkit загрузил их тем же classloader, что и SliceBoard listeners.

## Сборка

Требуется JDK 25 и Maven:

    mvn --batch-mode clean verify

Результат: `target/SliceBoardCompat-1.0.0.jar`.

## Патч оригинального SliceBoard

Из корня репозитория:

    python tools/patch_sliceboard.py --input SliceBoard-2.0.0.jar --compat sliceboard-compat/target/SliceBoardCompat-1.0.0.jar --output SliceBoard-2.0.2-CraftEngine.jar --config pack/SliceBoard/config.yml

Facade поддерживает только методы, которые реально вызывает SliceBoard: `CustomStack.byItemStack`, `CustomStack.getInstance`, `getNamespacedID`, `getItemStack` и два события мебели.
