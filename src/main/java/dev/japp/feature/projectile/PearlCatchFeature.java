package dev.japp.feature.projectile;

import dev.japp.JAPP;
import dev.japp.feature.Feature;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.EnderPearl;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.WindCharge;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PearlCatchFeature extends Feature implements Listener {

    private final Map<UUID, TrackedProjectile> pearls = new ConcurrentHashMap<>();
    private final Map<UUID, TrackedProjectile> charges = new ConcurrentHashMap<>();
    private double hitbox;
    private int minTicks;
    private int maxTicks;
    private boolean countOverlap;
    private BukkitTask task;

    public PearlCatchFeature(JAPP plugin) {
        super(plugin, "pearl-catch");
    }

    @Override
    protected boolean onEnable() {
        loadSettings();
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
        return true;
    }

    @Override
    protected void onDisable() {
        HandlerList.unregisterAll(this);
        if (task != null) {
            task.cancel();
            task = null;
        }
        pearls.clear();
        charges.clear();
    }

    private void loadSettings() {
        hitbox = clamp(plugin.getConfig().getDouble("features.pearl-catch.hitbox", 0.80), 0.0, 2.0);
        minTicks = clamp(plugin.getConfig().getInt("features.pearl-catch.min-ticks", 5), 0, 40);
        maxTicks = clamp(plugin.getConfig().getInt("features.pearl-catch.max-ticks", 60), 10, 200);
        countOverlap = plugin.getConfig().getBoolean("features.pearl-catch.count-overlap", false);
    }

    @EventHandler(ignoreCancelled = true)
    public void onLaunch(ProjectileLaunchEvent event) {
        Projectile projectile = event.getEntity();
        if (!(projectile.getShooter() instanceof Player player)) {
            return;
        }

        TrackedProjectile tracked = new TrackedProjectile(projectile, player.getUniqueId(), projectile.getLocation());
        if (projectile instanceof EnderPearl) {
            pearls.put(projectile.getUniqueId(), tracked);
        } else if (projectile instanceof WindCharge) {
            charges.put(projectile.getUniqueId(), tracked);
        }
    }

    private void tick() {
        cleanup(pearls);
        cleanup(charges);
        if (pearls.isEmpty() || charges.isEmpty()) {
            updatePrevious(pearls);
            updatePrevious(charges);
            return;
        }

        Set<UUID> removePearls = new HashSet<>();
        for (TrackedProjectile pearlState : pearls.values()) {
            Projectile pearl = pearlState.projectile;
            if (!pearl.isValid() || pearl.isDead() || pearl.getTicksLived() < minTicks) {
                continue;
            }

            Vector pearlPrevious = pearlState.previous;
            Vector pearlCurrent = Vec3.of(pearl.getLocation());

            for (TrackedProjectile chargeState : charges.values()) {
                Projectile charge = chargeState.projectile;
                if (!chargeState.owner.equals(pearlState.owner)) {
                    continue;
                }
                if (!charge.isValid() || charge.isDead()) {
                    continue;
                }
                if (!charge.getWorld().equals(pearl.getWorld())) {
                    continue;
                }

                double halfX = Math.max(0.01, charge.getWidth() * 0.5) + hitbox;
                double halfY = Math.max(0.01, charge.getHeight() * 0.5) + hitbox;
                BoundingBox box = box(chargeState.previous, halfX, halfY, halfX);

                boolean overlap = box.contains(pearlPrevious);
                boolean atMinAge = pearl.getTicksLived() == minTicks;
                if (overlap && !countOverlap && atMinAge) {
                    continue;
                }

                if (!intersectsSegment(box, pearlPrevious, pearlCurrent)) {
                    continue;
                }

                try {
                    pearl.hitEntity(charge);
                    removePearls.add(pearl.getUniqueId());
                } catch (Throwable throwable) {
                    plugin.getLogger().warning("Pearl catch failed: " + throwable.getMessage());
                }
                break;
            }
        }

        for (UUID id : removePearls) {
            pearls.remove(id);
        }
        updatePrevious(pearls);
        updatePrevious(charges);
    }

    private void cleanup(Map<UUID, TrackedProjectile> map) {
        map.entrySet().removeIf(entry -> {
            Projectile projectile = entry.getValue().projectile;
            return !projectile.isValid()
                    || projectile.isDead()
                    || projectile.getTicksLived() > maxTicks;
        });
    }

    private void updatePrevious(Map<UUID, TrackedProjectile> map) {
        for (TrackedProjectile tracked : map.values()) {
            tracked.previous = Vec3.of(tracked.projectile.getLocation());
        }
    }

    private BoundingBox box(Vector center, double halfX, double halfY, double halfZ) {
        return new BoundingBox(
                center.getX() - halfX,
                center.getY() - halfY,
                center.getZ() - halfZ,
                center.getX() + halfX,
                center.getY() + halfY,
                center.getZ() + halfZ
        );
    }

    private boolean intersectsSegment(BoundingBox box, Vector from, Vector to) {
        Vector delta = to.clone().subtract(from);
        double length = delta.length();
        if (length <= 1.0E-6) {
            return box.contains(from);
        }
        return box.rayTrace(from, delta.normalize(), length) != null;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private static final class TrackedProjectile {
        private final Projectile projectile;
        private final UUID owner;
        private Vector previous;

        private TrackedProjectile(Projectile projectile, UUID owner, Location previous) {
            this.projectile = projectile;
            this.owner = owner;
            this.previous = Vec3.of(previous);
        }
    }

    private static final class Vec3 {
        private static Vector of(Location location) {
            return new Vector(location.getX(), location.getY(), location.getZ());
        }
    }
}
