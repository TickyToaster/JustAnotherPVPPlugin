package dev.japp.feature.crystals.listener;

import dev.japp.feature.crystals.FastCrystalsFeature;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class PlayerStateListener implements Listener {

    private final FastCrystalsFeature feature;

    public PlayerStateListener(FastCrystalsFeature feature) {
        this.feature = feature;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onJoin(PlayerJoinEvent event) {
        feature.users().add(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onQuit(PlayerQuitEvent event) {
        feature.users().remove(event.getPlayer().getUniqueId());
    }
}
