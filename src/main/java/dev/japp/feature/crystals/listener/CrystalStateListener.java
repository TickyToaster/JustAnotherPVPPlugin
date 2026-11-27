package dev.japp.feature.crystals.listener;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import dev.japp.feature.crystals.FastCrystalsFeature;
import org.bukkit.Bukkit;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.EntityType;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.WorldUnloadEvent;

public final class CrystalStateListener implements Listener {

    private static final long UNTRACK_DELAY_TICKS = 40L;

    private final FastCrystalsFeature feature;

    public CrystalStateListener(FastCrystalsFeature feature) {
        this.feature = feature;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntityAdd(EntityAddToWorldEvent event) {
        if (event.getEntityType() != EntityType.END_CRYSTAL) {
            return;
        }
        feature.crystals().add((EnderCrystal) event.getEntity());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityRemove(EntityRemoveFromWorldEvent event) {
        if (event.getEntityType() != EntityType.END_CRYSTAL) {
            return;
        }

        int entityId = event.getEntity().getEntityId();
        Bukkit.getGlobalRegionScheduler().runDelayed(feature.plugin(), task -> feature.crystals().remove(entityId), UNTRACK_DELAY_TICKS);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onWorldUnload(WorldUnloadEvent event) {
        feature.crystals().unloadWorldCrystals(event.getWorld());
    }
}
