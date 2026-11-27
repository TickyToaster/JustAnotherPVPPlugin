package dev.japp.feature.bucket;

import dev.japp.JAPP;
import dev.japp.feature.Feature;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerBucketFillEvent;

public final class BucketDrainFeature extends Feature implements Listener {

    public BucketDrainFeature(JAPP plugin) {
        super(plugin, "bucket-drain");
    }

    @Override
    protected boolean onEnable() {
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        return true;
    }

    @Override
    protected void onDisable() {
        HandlerList.unregisterAll(this);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, player::updateInventory, 3L);
    }
}
