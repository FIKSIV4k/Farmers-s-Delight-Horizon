package dev.lone.itemsadder.api.Events;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;

/** Minimal event API shim required by SliceBoard; class is packaged inside SliceBoard JAR. */
public final class FurnitureInteractEvent extends PlayerEvent implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();
    private final String namespacedID;
    private final Entity bukkitEntity;
    private boolean cancelled;

    public FurnitureInteractEvent(String namespacedID, Player player, Entity bukkitEntity) {
        super(player);
        this.namespacedID = namespacedID;
        this.bukkitEntity = bukkitEntity;
    }

    public String getNamespacedID() { return namespacedID; }
    public Entity getBukkitEntity() { return bukkitEntity; }
    @Override public boolean isCancelled() { return cancelled; }
    @Override public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
    @Override public HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}
