package dev.japp.feature.offhand;

import dev.japp.JAPP;
import dev.japp.feature.Feature;
import io.papermc.paper.event.player.PlayerArmSwingEvent;
import org.bukkit.GameMode;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class OffhandSwingFeature extends Feature implements Listener {

    private static final double INSTANT_ATTACK_SPEED = 1000.0D;
    private static final long MAX_PATCH_TICKS = 100L;

    private final Map<UUID, Float> attackCooldowns = new HashMap<>();
    private final Map<UUID, ItemStack> patchedItems = new HashMap<>();

    private BukkitTask cooldownTask;

    public OffhandSwingFeature(JAPP plugin) {
        super(plugin, "offhand-swing");
    }

    @Override
    protected boolean onEnable() {
        plugin.getServer().getPluginManager().registerEvents(this, plugin);

        this.cooldownTask = new BukkitRunnable() {
            @Override
            public void run() {
                for (Player player : plugin.getServer().getOnlinePlayers()) {
                    attackCooldowns.put(player.getUniqueId(), player.getAttackCooldown());
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);

        return true;
    }

    @Override
    protected void onDisable() {
        HandlerList.unregisterAll(this);

        if (this.cooldownTask != null) {
            this.cooldownTask.cancel();
            this.cooldownTask = null;
        }

        for (UUID id : patchedItems.keySet()) {
            Player player = plugin.getServer().getPlayer(id);
            if (player != null) {
                restoreAttackSpeed(player);
            }
        }

        patchedItems.clear();
        attackCooldowns.clear();
    }

    @EventHandler(ignoreCancelled = true)
    public void onArmSwing(PlayerArmSwingEvent event) {
        Player player = event.getPlayer();
        if (player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }

        if (event.getHand() == EquipmentSlot.OFF_HAND) {
            float storedCooldown = attackCooldowns.getOrDefault(player.getUniqueId(), 1.0F);
            if (storedCooldown < 0.5F) {
                return;
            }

            AttributeInstance attackSpeed = player.getAttribute(Attribute.ATTACK_SPEED);
            if (attackSpeed == null) {
                return;
            }

            attackSpeed.setBaseValue(INSTANT_ATTACK_SPEED);
            patchedItems.put(player.getUniqueId(), player.getInventory().getItemInMainHand().clone());

            new BukkitRunnable() {
                private long ticks;

                @Override
                public void run() {
                    if (!active() || ticks++ > MAX_PATCH_TICKS) {
                        patchedItems.remove(player.getUniqueId());
                        if (player.isOnline()) {
                            restoreAttackSpeed(player);
                        }
                        cancel();
                        return;
                    }

                    ItemStack previous = patchedItems.get(player.getUniqueId());
                    if (previous == null) {
                        cancel();
                        return;
                    }

                    ItemStack current = player.getInventory().getItemInMainHand();
                    if (current.isSimilar(previous)) {
                        return;
                    }

                    patchedItems.remove(player.getUniqueId());
                    restoreAttackSpeed(player);
                    cancel();
                }
            }.runTaskTimer(plugin, 0L, 1L);

            return;
        }

        if (patchedItems.remove(player.getUniqueId()) != null) {
            restoreAttackSpeed(player);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onItemHeld(PlayerItemHeldEvent event) {
        Player player = event.getPlayer();
        patchedItems.remove(player.getUniqueId());
        restoreAttackSpeed(player);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        patchedItems.remove(event.getPlayer().getUniqueId());
        restoreAttackSpeed(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        patchedItems.remove(event.getPlayer().getUniqueId());
        restoreAttackSpeed(event.getPlayer());
    }

    private void restoreAttackSpeed(Player player) {
        AttributeInstance attackSpeed = player.getAttribute(Attribute.ATTACK_SPEED);
        if (attackSpeed != null) {
            attackSpeed.setBaseValue(attackSpeed.getDefaultValue());
        }
    }
}
