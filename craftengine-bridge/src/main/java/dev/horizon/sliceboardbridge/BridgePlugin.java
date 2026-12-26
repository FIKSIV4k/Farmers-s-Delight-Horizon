package dev.horizon.sliceboardbridge;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.EventExecutor;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Locale;
import java.util.logging.Level;

/**
 * Adapter for CraftEngine 26.12.x custom blocks and legacy SliceBoard 2.0.x.
 * Farmer's Delight's cutting_board is a custom block, not furniture.
 */
public final class BridgePlugin extends JavaPlugin implements Listener {
    private static final String CRAFT_ENGINE = "CraftEngine";
    private static final String SLICE_BOARD = "SliceBoard";
    private static final String BOARD_ID = "farmersdelight:cutting_board";

    private static final String CUSTOM_BLOCK_INTERACT =
            "net.momirealms.craftengine.bukkit.api.event.CustomBlockInteractEvent";
    private static final String CUSTOM_BLOCK_BREAK =
            "net.momirealms.craftengine.bukkit.api.event.CustomBlockBreakEvent";

    private static final String IA_INTERACT_EVENT =
            "dev.lone.itemsadder.api.Events.FurnitureInteractEvent";
    private static final String IA_BREAK_EVENT =
            "dev.lone.itemsadder.api.Events.FurnitureBreakEvent";

    private Plugin craftEngine;
    private NamespacedKey anchorKey;
    private boolean warnedSliceBoardMissing;

    @Override
    public void onEnable() {
        this.anchorKey = new NamespacedKey(this, "sliceboard_anchor");

        PluginManager manager = Bukkit.getPluginManager();
        this.craftEngine = manager.getPlugin(CRAFT_ENGINE);
        if (craftEngine == null || !craftEngine.isEnabled()) {
            getLogger().severe("CraftEngine не загружен. SliceBoardBridge отключён.");
            manager.disablePlugin(this);
            return;
        }

        ClassLoader craftEngineLoader = craftEngine.getClass().getClassLoader();
        boolean interactRegistered = registerCraftEngineEvent(
                craftEngineLoader, CUSTOM_BLOCK_INTERACT, this::onCustomBlockInteract
        );
        boolean breakRegistered = registerCraftEngineEvent(
                craftEngineLoader, CUSTOM_BLOCK_BREAK, this::onCustomBlockBreak
        );

        if (!interactRegistered || !breakRegistered) {
            getLogger().severe("Не удалось зарегистрировать события CustomBlock CraftEngine 26.12.x.");
            manager.disablePlugin(this);
            return;
        }

        getLogger().info("Адаптер включён: " + BOARD_ID + " → SliceBoard.");
    }

    private boolean registerCraftEngineEvent(
            ClassLoader loader,
            String className,
            EventHandler handler
    ) {
        try {
            Class<?> rawEvent = Class.forName(className, true, loader);
            Class<? extends Event> eventType = rawEvent.asSubclass(Event.class);
            EventExecutor executor = (listener, event) -> handler.handle(event);
            Bukkit.getPluginManager().registerEvent(
                    eventType, this, EventPriority.NORMAL, executor, this, false
            );
            return true;
        } catch (ReflectiveOperationException | LinkageError exception) {
            getLogger().log(Level.SEVERE, "Не найдено событие CraftEngine: " + className, exception);
            return false;
        }
    }

    private void onCustomBlockInteract(Event event) {
        try {
            if (isCancelled(event)) {
                return;
            }

            String action = String.valueOf(invoke(event, "action")).toUpperCase(Locale.ROOT);
            // SliceBoard must be invoked once per action. Mining/left-click is not a slice action.
            if (!"RIGHT_CLICK".equals(action)) {
                return;
            }

            String hand = String.valueOf(invoke(event, "hand")).toUpperCase(Locale.ROOT);
            if (hand.contains("OFF")) {
                return;
            }

            if (!isTargetBoard(event)) {
                return;
            }

            Player player = (Player) invoke(event, "player");
            Block block = (Block) invoke(event, "bukkitBlock");
            if (player == null || block == null) {
                return;
            }

            Entity anchor = findOrCreateAnchor(block);
            Event compatibilityEvent = createSliceBoardEvent(IA_INTERACT_EVENT, player, anchor);
            if (compatibilityEvent == null) {
                return;
            }

            Bukkit.getPluginManager().callEvent(compatibilityEvent);
            if (compatibilityEvent instanceof Cancellable cancellable && cancellable.isCancelled()) {
                setCancelled(event, true);
            }
        } catch (ReflectiveOperationException | ClassCastException | LinkageError exception) {
            getLogger().log(Level.WARNING, "Ошибка обработки разделочной доски CraftEngine.", exception);
        }
    }

    private void onCustomBlockBreak(Event event) {
        Entity anchor = null;
        try {
            if (isCancelled(event) || !isTargetBoard(event)) {
                return;
            }

            Object craftEnginePlayer = invoke(event, "player");
            Player player = (Player) invoke(craftEnginePlayer, "platformPlayer");
            Block block = (Block) invoke(event, "bukkitBlock");
            if (player == null || block == null) {
                return;
            }

            anchor = findAnchor(block);
            if (anchor == null) {
                return;
            }

            Event compatibilityEvent = createSliceBoardEvent(IA_BREAK_EVENT, player, anchor);
            if (compatibilityEvent != null) {
                Bukkit.getPluginManager().callEvent(compatibilityEvent);
                if (compatibilityEvent instanceof Cancellable cancellable && cancellable.isCancelled()) {
                    setCancelled(event, true);
                }
            }
        } catch (ReflectiveOperationException | ClassCastException | LinkageError exception) {
            getLogger().log(Level.WARNING, "Ошибка очистки разделочной доски CraftEngine.", exception);
        } finally {
            if (anchor != null && !isCancelledQuietly(event)) {
                anchor.remove();
            }
        }
    }

    private boolean isTargetBoard(Event event) throws ReflectiveOperationException {
        Object definition = invoke(event, "customBlock");
        if (definition == null) {
            return false;
        }
        Object key = invoke(definition, "id");
        String id = String.valueOf(invoke(key, "asString"));
        return BOARD_ID.equalsIgnoreCase(id);
    }

    private Event createSliceBoardEvent(String eventClassName, Player player, Entity anchor) {
        Plugin sliceBoard = Bukkit.getPluginManager().getPlugin(SLICE_BOARD);
        if (sliceBoard == null || !sliceBoard.isEnabled()) {
            if (!warnedSliceBoardMissing) {
                warnedSliceBoardMissing = true;
                getLogger().warning("SliceBoard ещё не загружен; взаимодействие с доской пропущено.");
            }
            return null;
        }

        try {
            ClassLoader sliceLoader = sliceBoard.getClass().getClassLoader();
            Class<?> eventClass = Class.forName(eventClassName, true, sliceLoader);
            Constructor<?> constructor = eventClass.getConstructor(
                    String.class, Player.class, Entity.class
            );
            return (Event) constructor.newInstance(BOARD_ID, player, anchor);
        } catch (ReflectiveOperationException | ClassCastException | LinkageError exception) {
            getLogger().log(Level.SEVERE,
                    "SliceBoard не содержит совместимый event API: " + eventClassName, exception);
            return null;
        }
    }

    private Entity findOrCreateAnchor(Block block) {
        Entity existing = findAnchor(block);
        if (existing != null) {
            return existing;
        }

        World world = block.getWorld();
        int x = block.getX();
        int y = block.getY();
        int z = block.getZ();
        String markerId = world.getUID() + ":" + x + ":" + y + ":" + z;

        // SliceBoard applies y_offset=-0.425. The anchor at blockY+0.5 places
        // the food display at blockY+0.075, just above the 1-pixel board model.
        org.bukkit.Location location = block.getLocation().add(0.5D, 0.5D, 0.5D);
        ItemDisplay anchor = world.spawn(location, ItemDisplay.class);
        anchor.setPersistent(true);
        anchor.setGravity(false);
        anchor.setSilent(true);
        anchor.setItemStack(new ItemStack(Material.AIR));
        anchor.getPersistentDataContainer().set(anchorKey, PersistentDataType.STRING, markerId);
        return anchor;
    }

    private Entity findAnchor(Block block) {
        World world = block.getWorld();
        String markerId = world.getUID() + ":" + block.getX() + ":" + block.getY() + ":" + block.getZ();
        org.bukkit.Location center = block.getLocation().add(0.5D, 0.5D, 0.5D);
        Collection<Entity> nearby = world.getNearbyEntities(center, 0.35D, 0.85D, 0.35D);

        for (Entity entity : nearby) {
            if (!(entity instanceof ItemDisplay)) {
                continue;
            }
            String stored = entity.getPersistentDataContainer().get(anchorKey, PersistentDataType.STRING);
            if (markerId.equals(stored)) {
                return entity;
            }
        }
        return null;
    }

    private static boolean isCancelled(Event event) {
        return event instanceof Cancellable cancellable && cancellable.isCancelled();
    }

    private static boolean isCancelledQuietly(Event event) {
        try {
            return isCancelled(event);
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private static void setCancelled(Event event, boolean value) throws ReflectiveOperationException {
        Method method = event.getClass().getMethod("setCancelled", boolean.class);
        method.invoke(event, value);
    }

    private static Object invoke(Object target, String methodName) throws ReflectiveOperationException {
        Method method = target.getClass().getMethod(methodName);
        return method.invoke(target);
    }

    @FunctionalInterface
    private interface EventHandler {
        void handle(Event event);
    }
}
