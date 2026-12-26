package dev.lone.itemsadder.api;

import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;

/** Minimal ItemsAdder API facade backed by CraftEngine items for SliceBoard only. */
public final class CustomStack {
    private final String namespacedId;
    private final ItemStack itemStack;

    private CustomStack(String namespacedId, ItemStack itemStack) {
        this.namespacedId = namespacedId;
        this.itemStack = itemStack;
    }

    public static CustomStack byItemStack(ItemStack stack) {
        if (stack == null) return null;
        try {
            Class<?> api = craftEngineApi();
            Object key = api.getMethod("getCustomItemId", ItemStack.class).invoke(null, stack);
            if (key == null) return null;
            String id = String.valueOf(key.getClass().getMethod("asString").invoke(key));
            return id.isBlank() ? null : new CustomStack(id, stack.clone());
        } catch (ReflectiveOperationException | LinkageError ex) {
            return null;
        }
    }

    public static CustomStack getInstance(String id) {
        if (id == null || id.isBlank()) return null;
        try {
            Class<?> api = craftEngineApi();
            Object definition = api.getMethod("byId", String.class).invoke(null, id);
            if (definition == null) return null;
            Object built = definition.getClass().getMethod("buildBukkitItem").invoke(definition);
            if (!(built instanceof ItemStack item) || item.getType().isAir()) return null;
            return new CustomStack(id, item);
        } catch (ReflectiveOperationException | LinkageError ex) {
            return null;
        }
    }

    public String getNamespacedID() {
        return namespacedId;
    }

    public ItemStack getItemStack() {
        return itemStack == null ? null : itemStack.clone();
    }

    private static Class<?> craftEngineApi() throws ClassNotFoundException {
        Plugin engine = Bukkit.getPluginManager().getPlugin("CraftEngine");
        if (engine == null) throw new ClassNotFoundException("CraftEngine не загружен");
        return Class.forName(
            "net.momirealms.craftengine.bukkit.api.CraftEngineItems",
            true,
            engine.getClass().getClassLoader()
        );
    }
}
