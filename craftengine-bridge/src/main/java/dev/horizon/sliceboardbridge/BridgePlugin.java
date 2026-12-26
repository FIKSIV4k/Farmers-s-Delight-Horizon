package dev.horizon.sliceboardbridge;

import dev.lone.itemsadder.api.Events.FurnitureBreakEvent;
import dev.lone.itemsadder.api.Events.FurnitureInteractEvent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.EventExecutor;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Method;
import java.util.logging.Level;

/** Maps CraftEngine furniture events to the small API surface SliceBoard 2.0.0 expects. */
public final class BridgePlugin extends JavaPlugin implements Listener {
    private static final String INTERACT_EVENT =
        "net.momirealms.craftengine.bukkit.api.event.FurnitureInteractEvent";
    private static final String BREAK_EVENT =
        "net.momirealms.craftengine.bukkit.api.event.FurnitureBreakEvent";

    @Override
    public void onEnable() {
        Plugin craftEngine = Bukkit.getPluginManager().getPlugin("CraftEngine");
        if (craftEngine == null || !craftEngine.isEnabled()) {
            getLogger().severe("CraftEngine не найден или не запущен. Мост SliceBoard отключён.");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }

        ClassLoader engineLoader = craftEngine.getClass().getClassLoader();
        if (!registerCraftEngineEvent(engineLoader, INTERACT_EVENT, this::forwardInteract)
            || !registerCraftEngineEvent(engineLoader, BREAK_EVENT, this::forwardBreak)) {
            getLogger().severe("Не удалось зарегистрировать события мебели CraftEngine.");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }
        getLogger().info("Мост SliceBoard ↔ CraftEngine включён.");
    }

    private boolean registerCraftEngineEvent(ClassLoader loader, String name, EventConsumer consumer) {
        try {
            Class<?> raw = Class.forName(name, true, loader);
            Class<? extends Event> eventType = raw.asSubclass(Event.class);
            EventExecutor executor = (listener, event) -> consumer.accept(event);
            Bukkit.getPluginManager().registerEvent(
                eventType, this, EventPriority.NORMAL, executor, this, false
            );
            return true;
        } catch (ReflectiveOperationException | LinkageError ex) {
            getLogger().log(Level.SEVERE, "Ошибка загрузки события CraftEngine: " + name, ex);
            return false;
        }
    }

    private void forwardInteract(Event event) {
        try {
            Object hand = invoke(event, "hand");
            if (hand != null && !"MAIN_HAND".equalsIgnoreCase(hand.toString())) return;

            Object furniture = invoke(event, "furniture");
            String id = furnitureId(furniture);
            Player player = (Player) invoke(event, "player");
            Entity entity = (Entity) invoke(furniture, "getBukkitEntity");

            FurnitureInteractEvent translated = new FurnitureInteractEvent(id, player, entity);
            Bukkit.getPluginManager().callEvent(translated);
            if (translated.isCancelled()) {
                invoke(event, "setCancelled", new Class<?>[]{boolean.class}, new Object[]{true});
            }
        } catch (ReflectiveOperationException | ClassCastException ex) {
            getLogger().log(Level.WARNING, "Ошибка обработки взаимодействия с мебелью CraftEngine.", ex);
        }
    }

    private void forwardBreak(Event event) {
        try {
            Object furniture = invoke(event, "furniture");
            String id = furnitureId(furniture);
            Player player = (Player) invoke(event, "player");
            Entity entity = (Entity) invoke(furniture, "getBukkitEntity");

            FurnitureBreakEvent translated = new FurnitureBreakEvent(id, player, entity);
            Bukkit.getPluginManager().callEvent(translated);
            if (translated.isCancelled()) {
                invoke(event, "setCancelled", new Class<?>[]{boolean.class}, new Object[]{true});
            }
        } catch (ReflectiveOperationException | ClassCastException ex) {
            getLogger().log(Level.WARNING, "Ошибка обработки разрушения мебели CraftEngine.", ex);
        }
    }

    private String furnitureId(Object furniture) throws ReflectiveOperationException {
        Object key = invoke(furniture, "id");
        return String.valueOf(invoke(key, "asString"));
    }

    private Object invoke(Object target, String name) throws ReflectiveOperationException {
        return target.getClass().getMethod(name).invoke(target);
    }

    private Object invoke(Object target, String name, Class<?>[] types, Object[] args)
        throws ReflectiveOperationException {
        Method method = target.getClass().getMethod(name, types);
        return method.invoke(target, args);
    }

    @FunctionalInterface
    private interface EventConsumer {
        void accept(Event event);
    }
}
