package dev.horizon.delight;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.EventExecutor;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Adds actual cooking-pot gameplay to the decorative Farmer's Delight Paperized block.
 * Uses CraftEngine's CustomBlockInteractEvent and CraftEngineItems API without linking
 * against CraftEngine internals at compile time.
 */
public final class HorizonDelightPlugin extends JavaPlugin implements Listener {
    private static final String CRAFT_ENGINE = "CraftEngine";
    private static final String COOKING_POT_ID = "farmersdelight:cooking_pot";
    private static final String CUSTOM_BLOCK_INTERACT =
            "net.momirealms.craftengine.bukkit.api.event.CustomBlockInteractEvent";

    private static final int[] INPUT_SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20};
    private static final int COOK_SLOT = 22;
    private static final int HELP_SLOT = 4;
    private static final int GUI_SIZE = 27;

    private Plugin craftEngine;
    private Class<?> craftEngineItemsApi;
    private final List<CookingRecipe> recipes = new ArrayList<>();

    @Override
    public void onEnable() {
        if (!getDataFolder().exists() && !getDataFolder().mkdirs()) {
            getLogger().severe("Не удалось создать папку данных HorizonDelight.");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }
        this.craftEngine = Bukkit.getPluginManager().getPlugin(CRAFT_ENGINE);
        if (craftEngine == null || !craftEngine.isEnabled()) {
            getLogger().severe("CraftEngine не загружен — HorizonDelight отключён.");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }

        try {
            this.craftEngineItemsApi = Class.forName(
                    "net.momirealms.craftengine.bukkit.api.CraftEngineItems",
                    true,
                    craftEngine.getClass().getClassLoader()
            );
            loadRecipes();
            registerCustomBlockEvent();
        } catch (ReflectiveOperationException | LinkageError exception) {
            getLogger().log(Level.SEVERE, "Не удалось подключиться к CraftEngine 26.12.x.", exception);
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }

        Bukkit.getPluginManager().registerEvents(this, this);
        getLogger().info("HorizonDelight включён: рецептов котла — " + recipes.size());
    }

    private void registerCustomBlockEvent() throws ReflectiveOperationException {
        Class<?> raw = Class.forName(CUSTOM_BLOCK_INTERACT, true, craftEngine.getClass().getClassLoader());
        Class<? extends Event> eventType = raw.asSubclass(Event.class);
        EventExecutor executor = (listener, event) -> handleCraftEngineInteract(event);
        Bukkit.getPluginManager().registerEvent(
                eventType, this, EventPriority.HIGH, executor, this, false
        );
    }

    private void handleCraftEngineInteract(Event event) {
        try {
            if (event instanceof org.bukkit.event.Cancellable cancellable && cancellable.isCancelled()) {
                return;
            }

            String action = String.valueOf(invoke(event, "action")).toUpperCase(Locale.ROOT);
            if (!"RIGHT_CLICK".equals(action)) {
                return;
            }

            String hand = String.valueOf(invoke(event, "hand")).toUpperCase(Locale.ROOT);
            if (!"MAIN_HAND".equals(hand)) {
                return;
            }

            Object definition = invoke(event, "customBlock");
            Object key = invoke(definition, "id");
            String id = String.valueOf(invoke(key, "asString"));
            if (!COOKING_POT_ID.equalsIgnoreCase(id)) {
                return;
            }

            Player player = (Player) invoke(event, "player");
            Block block = (Block) invoke(event, "bukkitBlock");
            if (player == null || block == null) {
                return;
            }

            ((org.bukkit.event.Cancellable) event).setCancelled(true);
            openCookingMenu(player, block.getLocation());
        } catch (ReflectiveOperationException | ClassCastException | LinkageError exception) {
            getLogger().log(Level.WARNING, "Ошибка открытия кулинарного котла.", exception);
        }
    }

    private void sendCookingGuide(Player player) {
        player.sendMessage(ChatColor.GOLD + "✦ Рецепты кулинарного котла ✦");
        player.sendMessage(ChatColor.YELLOW + "Положи точный набор ингредиентов в свободные ячейки и нажми «Приготовить».");
        player.sendMessage(ChatColor.GRAY + "Суп из овощей: лист капусты + лук + морковь + миска.");
        player.sendMessage(ChatColor.GRAY + "Тушёная говядина: говядина + картофель + 2 моркови + миска.");
        player.sendMessage(ChatColor.GRAY + "Куриный суп: морковь + лук + капуста + курица + миска.");
        player.sendMessage(ChatColor.GRAY + "Рыбное рагу: треска или лосось + томатный соус + лук + миска.");
        player.sendMessage(ChatColor.GRAY + "Жареный рис: варёный рис + морковь + яйцо + лук.");
        player.sendMessage(ChatColor.GRAY + "Рис с грибами: варёный рис + коричневый + красный гриб.");
        player.sendMessage(ChatColor.GRAY + "Рататуй: помидор + лук + картофель + морковь + свёкла + миска.");
        player.sendMessage(ChatColor.GRAY + "Лапша: сырая паста + сушёная ламинария + свинина + гриб + яйцо + миска.");
        player.sendMessage(ChatColor.GRAY + "Овощная лапша: сырая паста + морковь + свёкла + лист капусты + гриб + миска.");
        player.sendMessage(ChatColor.GRAY + "Паста с фрикадельками: сырая паста + фарш + помидор + говядина + томатный соус + миска.");
        player.sendMessage(ChatColor.DARK_GRAY + "Приготовление занимает 4 секунды. Пустая миска возвращается.");
    }

    private void openCookingMenu(Player player, Location station) {
        PotHolder holder = new PotHolder(station.clone());
        Inventory inventory = Bukkit.createInventory(
                holder, GUI_SIZE, ChatColor.DARK_GREEN + "Кулинарный котёл"
        );
        holder.inventory = inventory;

        ItemStack filler = named(Material.GRAY_STAINED_GLASS_PANE, " ");
        for (int slot = 0; slot < GUI_SIZE; slot++) {
            if (!isInputSlot(slot)) {
                inventory.setItem(slot, filler);
            }
        }

        inventory.setItem(HELP_SLOT, named(
                Material.BOOK,
                ChatColor.GOLD + "Как готовить",
                ChatColor.GRAY + "Положи ингредиенты в пустые ячейки.",
                ChatColor.GRAY + "Нажми кнопку «Приготовить».",
                ChatColor.GRAY + "Рецепты перечислены в инструкции."
        ));
        inventory.setItem(COOK_SLOT, named(
                Material.CAULDRON,
                ChatColor.GREEN + "Приготовить",
                ChatColor.GRAY + "Проверить ингредиенты",
                ChatColor.GRAY + "и приготовить блюдо."
        ));

        player.openInventory(inventory);
        player.playSound(station, Sound.BLOCK_BARREL_OPEN, 0.7f, 1.1f);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof PotHolder holder)) {
            return;
        }

        Inventory top = event.getView().getTopInventory();
        int rawSlot = event.getRawSlot();

        if (rawSlot < 0) {
            event.setCancelled(true);
            return;
        }

        if (rawSlot < top.getSize()) {
            if (rawSlot == COOK_SLOT) {
                event.setCancelled(true);
                if (event.getWhoClicked() instanceof Player player) {
                    cook(player, holder, top);
                }
                return;
            }

            if (rawSlot == HELP_SLOT) {
                event.setCancelled(true);
                if (event.getWhoClicked() instanceof Player player) {
                    sendCookingGuide(player);
                }
                return;
            }

            if (!isInputSlot(rawSlot) || holder.cooking) {
                event.setCancelled(true);
            }
            return;
        }

        // Shift-click from the player's inventory is redirected into an ingredient slot.
        if (event.isShiftClick()) {
            event.setCancelled(true);
            if (holder.cooking) {
                return;
            }

            ItemStack current = event.getCurrentItem();
            if (current == null || current.getType().isAir()) {
                return;
            }

            ItemStack moving = current.clone();
            for (int slot : INPUT_SLOTS) {
                ItemStack existing = top.getItem(slot);
                if (existing == null || existing.getType().isAir()) {
                    int moved = Math.min(moving.getAmount(), moving.getMaxStackSize());
                    ItemStack portion = moving.clone();
                    portion.setAmount(moved);
                    top.setItem(slot, portion);
                    moving.setAmount(moving.getAmount() - moved);
                    if (moving.getAmount() <= 0) {
                        break;
                    }
                } else if (existing.isSimilar(moving) && existing.getAmount() < existing.getMaxStackSize()) {
                    int space = existing.getMaxStackSize() - existing.getAmount();
                    int moved = Math.min(space, moving.getAmount());
                    existing.setAmount(existing.getAmount() + moved);
                    moving.setAmount(moving.getAmount() - moved);
                    if (moving.getAmount() <= 0) {
                        break;
                    }
                }
            }

            if (moving.getAmount() <= 0) {
                event.setCurrentItem(null);
            } else {
                event.getCurrentItem().setAmount(moving.getAmount());
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof PotHolder holder)) {
            return;
        }

        if (holder.cooking) {
            event.setCancelled(true);
            return;
        }

        for (int rawSlot : event.getRawSlots()) {
            if (rawSlot < event.getView().getTopInventory().getSize() && !isInputSlot(rawSlot)) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof PotHolder holder)) {
            return;
        }

        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }

        returnIngredients(player, event.getInventory(), holder.station);
        player.playSound(holder.station, Sound.BLOCK_BARREL_CLOSE, 0.7f, 1.1f);
    }

    private void cook(Player player, PotHolder holder, Inventory inventory) {
        if (holder.cooking) {
            return;
        }

        CookingRecipe recipe = findMatchingRecipe(inventory);
        if (recipe == null) {
            player.sendMessage(ChatColor.RED + "Рецепт не найден. Нажми на книгу для списка блюд.");
            player.playSound(holder.station, Sound.BLOCK_NOTE_BLOCK_BASS, 0.7f, 0.7f);
            return;
        }

        // Resolve the result before consuming anything. A missing CraftEngine item must
        // never destroy the player's ingredients.
        ItemStack preparedResult = createCraftEngineItem(recipe.result);
        if (preparedResult == null) {
            player.sendMessage(ChatColor.RED + "Не найден результат " + recipe.result
                    + ". Проверь загрузку Farmer's Delight в CraftEngine.");
            return;
        }

        int bowlRemainders = recipe.ingredients.stream()
                .filter(ingredient -> ingredient.type.equals("VANILLA")
                        && ingredient.id.equalsIgnoreCase("BOWL"))
                .mapToInt(ingredient -> ingredient.amount)
                .sum();

        consumeRecipeIngredients(inventory, recipe);
        holder.cooking = true;
        inventory.setItem(COOK_SLOT, named(
                Material.FURNACE,
                ChatColor.YELLOW + "Готовится...",
                ChatColor.GRAY + "Подожди несколько секунд."
        ));
        player.sendMessage(ChatColor.GREEN + "Готовим: " + recipe.result.replace("farmersdelight:", ""));
        player.playSound(holder.station, Sound.BLOCK_BREWING_STAND_BREW, 0.8f, 1.0f);

        Bukkit.getScheduler().runTaskLater(this, () -> {
            holder.cooking = false;
            deliver(player, holder.station, preparedResult);

            if (bowlRemainders > 0) {
                deliver(player, holder.station, new ItemStack(Material.BOWL, bowlRemainders));
            }
            if (player.isOnline()) {
                player.sendMessage(ChatColor.GOLD + "Готово! " + recipe.result);
                player.playSound(holder.station, Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 1.4f);
            }

            if (player.isOnline() && player.getOpenInventory().getTopInventory() == inventory) {
                inventory.setItem(COOK_SLOT, named(Material.CAULDRON, ChatColor.GREEN + "Приготовить"));
            }
        }, 80L);
    }

    private CookingRecipe findMatchingRecipe(Inventory inventory) {
        Map<String, Integer> actual = new HashMap<>();
        for (int slot : INPUT_SLOTS) {
            ItemStack stack = inventory.getItem(slot);
            if (stack == null || stack.getType().isAir()) {
                continue;
            }

            String key = itemKey(stack);
            if (key == null) {
                return null;
            }
            actual.merge(key, stack.getAmount(), Integer::sum);
        }

        for (CookingRecipe recipe : recipes) {
            Map<String, Integer> expected = new HashMap<>();
            for (Ingredient ingredient : recipe.ingredients) {
                expected.merge(ingredient.key(), ingredient.amount, Integer::sum);
            }
            if (actual.equals(expected)) {
                return recipe;
            }
        }
        return null;
    }

    private void consumeRecipeIngredients(Inventory inventory, CookingRecipe recipe) {
        Map<String, Integer> remaining = new HashMap<>();
        for (Ingredient ingredient : recipe.ingredients) {
            remaining.merge(ingredient.key(), ingredient.amount, Integer::sum);
        }

        for (int slot : INPUT_SLOTS) {
            ItemStack stack = inventory.getItem(slot);
            if (stack == null || stack.getType().isAir()) {
                continue;
            }

            String key = itemKey(stack);
            int needed = remaining.getOrDefault(key, 0);
            if (needed <= 0) {
                continue;
            }

            int take = Math.min(needed, stack.getAmount());
            stack.setAmount(stack.getAmount() - take);
            remaining.put(key, needed - take);
            if (stack.getAmount() <= 0) {
                inventory.setItem(slot, null);
            }
        }
    }

    private String itemKey(ItemStack stack) {
        String custom = getCustomItemId(stack);
        if (custom != null) {
            return "CUSTOM:" + custom.toLowerCase(Locale.ROOT);
        }
        return "VANILLA:" + stack.getType().name();
    }

    private String getCustomItemId(ItemStack stack) {
        try {
            Object key = craftEngineItemsApi.getMethod("getCustomItemId", ItemStack.class).invoke(null, stack);
            if (key == null) {
                return null;
            }
            return String.valueOf(key.getClass().getMethod("asString").invoke(key));
        } catch (ReflectiveOperationException | RuntimeException exception) {
            return null;
        }
    }

    private ItemStack createCraftEngineItem(String id) {
        try {
            Object definition = craftEngineItemsApi.getMethod("byId", String.class).invoke(null, id);
            if (definition == null) {
                return null;
            }
            Object item = definition.getClass().getMethod("buildBukkitItem").invoke(definition);
            if (item instanceof ItemStack stack && !stack.getType().isAir()) {
                return stack;
            }
        } catch (ReflectiveOperationException | RuntimeException exception) {
            getLogger().log(Level.WARNING, "Не удалось создать предмет " + id, exception);
        }
        return null;
    }

    private void loadRecipes() {
        File file = new File(getDataFolder(), "cooking.yml");
        if (!file.exists()) {
            saveResource("cooking.yml", false);
        }

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection section = yaml.getConfigurationSection("recipes");
        if (section == null) {
            throw new IllegalStateException("В cooking.yml отсутствует секция recipes.");
        }

        recipes.clear();
        for (String recipeId : section.getKeys(false)) {
            ConfigurationSection recipeSection = section.getConfigurationSection(recipeId);
            if (recipeSection == null) {
                continue;
            }

            String result = recipeSection.getString("result");
            List<Map<?, ?>> rawIngredients = recipeSection.getMapList("ingredients");
            if (result == null || rawIngredients.isEmpty()) {
                getLogger().warning("Пропускаю неполный рецепт " + recipeId);
                continue;
            }

            List<Ingredient> ingredients = new ArrayList<>();
            for (Map<?, ?> raw : rawIngredients) {
                Object typeValue = raw.containsKey("type") ? raw.get("type") : "VANILLA";
                String type = String.valueOf(typeValue).toUpperCase(Locale.ROOT);
                int amount = raw.get("amount") instanceof Number number ? number.intValue() : 1;

                if ("CUSTOM".equals(type)) {
                    String id = String.valueOf(raw.get("id"));
                    if (id.isBlank() || "null".equalsIgnoreCase(id) || amount <= 0) {
                        throw new IllegalArgumentException("Некорректный ингредиент в " + recipeId);
                    }
                    ingredients.add(new Ingredient("CUSTOM", id, amount));
                } else {
                    String material = String.valueOf(raw.get("material"));
                    Material parsed = Material.matchMaterial(material);
                    if (parsed == null || parsed.isAir() || amount <= 0) {
                        throw new IllegalArgumentException("Некорректный VANILLA-ингредиент в " + recipeId + ": " + material);
                    }
                    ingredients.add(new Ingredient("VANILLA", parsed.name(), amount));
                }
            }
            recipes.add(new CookingRecipe(recipeId, result, ingredients));
        }
    }

    private void deliver(Player player, Location location, ItemStack result) {
        if (player.isOnline()) {
            Map<Integer, ItemStack> leftovers = player.getInventory().addItem(result);
            if (!leftovers.isEmpty()) {
                World world = location.getWorld();
                if (world != null) {
                    leftovers.values().forEach(stack -> world.dropItemNaturally(location.clone().add(0.5, 0.5, 0.5), stack));
                }
            }
        } else {
            World world = location.getWorld();
            if (world != null) {
                world.dropItemNaturally(location.clone().add(0.5, 0.5, 0.5), result);
            }
        }
    }

    private void returnIngredients(Player player, Inventory inventory, Location location) {
        for (int slot : INPUT_SLOTS) {
            ItemStack stack = inventory.getItem(slot);
            if (stack == null || stack.getType().isAir()) {
                continue;
            }

            inventory.setItem(slot, null);
            Map<Integer, ItemStack> leftovers = player.getInventory().addItem(stack);
            if (!leftovers.isEmpty()) {
                World world = location.getWorld();
                if (world != null) {
                    leftovers.values().forEach(item -> world.dropItemNaturally(location.clone().add(0.5, 0.5, 0.5), item));
                }
            }
        }
    }

    private static boolean isInputSlot(int slot) {
        for (int input : INPUT_SLOTS) {
            if (input == slot) {
                return true;
            }
        }
        return false;
    }

    private static ItemStack named(Material material, String name, String... loreLines) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            if (loreLines.length > 0) {
                List<String> lore = new ArrayList<>();
                for (String line : loreLines) {
                    lore.add(line);
                }
                meta.setLore(lore);
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private static Object invoke(Object target, String methodName) throws ReflectiveOperationException {
        Method method = target.getClass().getMethod(methodName);
        return method.invoke(target);
    }

    @Override
    public void onDisable() {
        getLogger().info("HorizonDelight выключен.");
    }

    private static final class PotHolder implements InventoryHolder {
        private final Location station;
        private Inventory inventory;
        private boolean cooking;

        private PotHolder(Location station) {
            this.station = station;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private record Ingredient(String type, String id, int amount) {
        private String key() {
            return type + ":" + id.toLowerCase(Locale.ROOT);
        }
    }

    private record CookingRecipe(String id, String result, List<Ingredient> ingredients) {
    }
}
