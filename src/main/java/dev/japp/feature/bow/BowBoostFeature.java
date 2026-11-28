package dev.japp.feature.bow;

import dev.japp.JAPP;
import dev.japp.feature.Feature;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Player;
import org.bukkit.entity.Trident;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityRemoveEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class BowBoostFeature extends Feature implements Listener {

    private static final int MIN_LIFE_TICKS = 3;
    private static final int MAX_LIFE_TICKS = 200;
    private static final double LEAVE_MARGIN = 0.1;
    private static final double ENTER_MARGIN = 0.1;
    private static final double BOOST_HORIZONTAL = 0.5;
    private static final double BOOST_VERTICAL = 0.5;

    private final Map<UUID, BoostState> states = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> lastSelfHitTicks = new ConcurrentHashMap<>();
    private final Map<UUID, Vector> preHitMomentum = new ConcurrentHashMap<>();
    private BukkitTask task;

    public BowBoostFeature(JAPP plugin) {
        super(plugin, "bow-boost");
    }

    @Override
    protected boolean onEnable() {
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
        states.clear();
        lastSelfHitTicks.clear();
        preHitMomentum.clear();
    }

    @EventHandler(ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (!(event.getProjectile() instanceof AbstractArrow arrow) || arrow instanceof Trident) {
            return;
        }

        Vector direction = player.getLocation().getDirection();
        double speed = arrow.getVelocity().length();
        if (direction.lengthSquared() > 1.0E-6 && speed > 1.0E-6) {
            arrow.setVelocity(direction.normalize().multiply(speed));
        }

        states.put(arrow.getUniqueId(), new BoostState(arrow, player));
    }

    @EventHandler
    public void onRemove(EntityRemoveEvent event) {
        if (event.getEntity() instanceof AbstractArrow arrow) {
            states.remove(arrow.getUniqueId());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSelfHit(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (!(event.getDamager() instanceof AbstractArrow arrow)) {
            return;
        }
        if (!(arrow.getShooter() instanceof Player shooter) || !shooter.equals(player)) {
            return;
        }
        lastSelfHitTicks.put(player.getUniqueId(), player.getTicksLived());
        preHitMomentum.put(player.getUniqueId(), player.getVelocity().clone());
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlayerVelocity(PlayerVelocityEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        Integer hitTick = lastSelfHitTicks.get(uuid);
        if (hitTick == null || player.getTicksLived() - hitTick > 1) {
            return;
        }
        lastSelfHitTicks.remove(uuid);
        Vector momentum = preHitMomentum.remove(uuid);

        EntityDamageEvent lastDamage = player.getLastDamageCause();
        if (!(lastDamage instanceof EntityDamageByEntityEvent byEntity)) {
            return;
        }
        if (!(byEntity.getDamager() instanceof AbstractArrow arrow)) {
            return;
        }
        if (!(arrow.getShooter() instanceof Player shooter) || !shooter.equals(player)) {
            return;
        }
        if (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }

        Vector direction = arrow.getVelocity().clone();
        if (direction.lengthSquared() < 1.0E-6) {
            direction = arrow.getLocation().getDirection().clone();
        }
        direction.normalize();

        double horizontal = BOOST_HORIZONTAL;
        double vertical = BOOST_VERTICAL;

        int punch = arrow.getWeapon() == null ? 0 : arrow.getWeapon().getEnchantmentLevel(Enchantment.PUNCH);
        double punchMultiplier = 1.0 + Math.max(0, punch);

        Vector boost = new Vector(
                direction.getX() * horizontal * punchMultiplier,
                vertical,
                direction.getZ() * horizontal * punchMultiplier
        );
        if (momentum != null) {
            boost.add(new Vector(momentum.getX(), 0.0, momentum.getZ()));
        }
        event.setVelocity(boost);
    }

    private void tick() {
        if (states.isEmpty()) {
            return;
        }

        double expansion = plugin.getConfig().getDouble("features.bow-boost.hitbox-expansion", 0.0);
        expansion = Math.max(0.0, expansion);

        Iterator<Map.Entry<UUID, BoostState>> iterator = states.entrySet().iterator();
        while (iterator.hasNext()) {
            BoostState state = iterator.next().getValue();
            AbstractArrow arrow = state.arrow;
            Player player = state.player;

            if (!arrow.isValid() || !player.isOnline() || player.isDead()
                    || player.getGameMode() == GameMode.CREATIVE
                    || player.getGameMode() == GameMode.SPECTATOR
                    || arrow.isOnGround()
                    || arrow.getTicksLived() > MAX_LIFE_TICKS) {
                iterator.remove();
                continue;
            }

            BoundingBox playerBox = player.getBoundingBox();
            if (!state.left) {
                if (!arrow.getBoundingBox().overlaps(playerBox.clone().expand(LEAVE_MARGIN - 0.1))) {
                    state.left = true;
                }
                continue;
            }

            if (arrow.getTicksLived() < MIN_LIFE_TICKS) {
                continue;
            }

            if (arrow.getBoundingBox().overlaps(playerBox.clone().expand(ENTER_MARGIN + expansion))) {
                iterator.remove();
                if (arrow.isValid()) {
                    arrow.hitEntity(player);
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        if (arrow.isValid()) {
                            arrow.remove();
                        }
                    });
                }
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        lastSelfHitTicks.remove(id);
        preHitMomentum.remove(id);
    }

    private static final class BoostState {
        private final AbstractArrow arrow;
        private final Player player;
        private boolean left;

        private BoostState(AbstractArrow arrow, Player player) {
            this.arrow = arrow;
            this.player = player;
        }
    }
}
