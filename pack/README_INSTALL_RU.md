# Farmer's Delight Paperized для CraftEngine 26.12.1

Исходный набор ресурсов сервера для Purpur 26.2 + CraftEngine 26.12.1.

## Размещение

Папка набора должна лежать в:

`plugins/CraftEngine/resources/farmers_delight_paperized/`

Внутри находятся `pack.yml`, `configuration/`, `resourcepack/` и `script/`. В `pack.yml` задано `enable: true`.

После копирования выполните `/ce reload all` в консоли. CraftEngine должен загрузить конфигурации, сгенерировать модели и resource pack, провалидировать его, упаковать и отправить игрокам в соответствии с pack workflow.

**Не устанавливайте исходный ZIP набора в клиентскую папку resourcepacks.** Он не является готовым клиентским resource pack; клиент должен получить ZIP, который сгенерирует CraftEngine.

## Исправление

В модели корзины `template_basket.json` ссылка `textures.particle` исправлена на `#bottom`, чтобы использовать texture variable, переопределяемую моделями wooden/bamboo basket.

## Проверка

- YAML и JSON файлов набора проходят синтаксическую проверку.
- Проверены ссылки пользовательских моделей и texture paths.
- У моделей шкафчиков есть generation-блоки; это не отсутствующие файлы.
- Для полноценной проверки необходима генерация resource pack самим CraftEngine 26.12.1 и открытие его клиентом.
