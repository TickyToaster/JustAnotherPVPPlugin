package dev.japp.feature.windcharge;

import dev.japp.JAPP;
import dev.japp.feature.Feature;
import org.bukkit.Bukkit;
import org.bukkit.entity.AbstractWindCharge;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.util.Vector;

public final class WindChargeResetFeature extends Feature implements Listener {

    public WindChargeResetFeature(JAPP plugin) {
        super(plugin, "windcharge-reset");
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
    public void onLaunch(ProjectileLaunchEvent event) {
        if (!(event.getEntity() instanceof AbstractWindCharge windCharge)) {
            return;
        }
        if (!(windCharge.getShooter() instanceof Player player)) {
            return;
        }

        double threshold = plugin.getConfig().getDouble("features.windcharge-reset.min-fall-velocity", 0.3);
        threshold = Math.max(0.0, threshold);
        if (player.getVelocity().getY() > -threshold) {
            return;
        }
        float pitch = player.getLocation().getPitch();
        if (pitch < 75.0f || pitch > 90.0f) {
            return;
        }
        if (windCharge.getVelocity().getY() >= 0.0) {
            return;
        }

        double momentumKeep = plugin.getConfig().getDouble("features.windcharge-reset.momentum-keep", 0.0);
        if (!Double.isFinite(momentumKeep)) {
            momentumKeep = 0.0;
        }
        Vector momentum = player.getVelocity().clone().multiply(momentumKeep);

        windCharge.teleport(player.getLocation());
        windCharge.explode();
        player.setVelocity(momentum);
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (windCharge.isValid()) {
                windCharge.remove();
            }
        });
    }
}
