package dev.japp.feature.crystals;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

public final class FastCrystalPlaceEvent extends PlayerEvent implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Location placementLocation;
    private final ItemStack crystalItem;
    private boolean cancelled;

    public FastCrystalPlaceEvent(@NotNull Player player, @NotNull Location placementLocation, @NotNull ItemStack crystalItem) {
        super(player);
        this.placementLocation = placementLocation;
        this.crystalItem = crystalItem;
    }

    public @NotNull Location placementLocation() {
        return placementLocation;
    }

    public @NotNull ItemStack crystalItem() {
        return crystalItem;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancelled) {
        this.cancelled = cancelled;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLERS;
    }
}
