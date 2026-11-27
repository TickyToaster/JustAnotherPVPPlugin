package dev.japp.feature.crystals;

import dev.japp.JAPP;
import dev.japp.feature.Feature;
import dev.japp.feature.crystals.listener.CrystalStateListener;
import dev.japp.feature.crystals.listener.PlayerStateListener;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class FastCrystalsFeature extends Feature {

    private static final Set<Material> AIR_TYPES = Set.of(Material.AIR, Material.CAVE_AIR, Material.VOID_AIR);

    private NamespacedKey toggleKey;
    private UserRepository users;
    private CrystalRepository crystals;
    private CrystalPacketHook packetHook;
    private Listener crystalStateListener;
    private Listener playerStateListener;

    public FastCrystalsFeature(JAPP plugin) {
        super(plugin, "fast-crystals");
    }

    @Override
    protected boolean onEnable() {
        removeLegacyConfig();
        if (!Bukkit.getPluginManager().isPluginEnabled("packetevents")) {
            plugin.getLogger().warning("PacketEvents is not installed; fast crystals are unavailable.");
            return false;
        }

        this.toggleKey = new NamespacedKey(plugin, "fastcrystals");
        this.users = new UserRepository(this);
        this.crystals = new CrystalRepository();

        try {
            this.packetHook = new CrystalPacketHook(this);
            this.packetHook.install();
        } catch (Throwable throwable) {
            plugin.getLogger().severe("Could not hook into PacketEvents: " + throwable.getMessage());
            onDisable();
            return false;
        }

        this.crystalStateListener = new CrystalStateListener(this);
        this.playerStateListener = new PlayerStateListener(this);
        Bukkit.getPluginManager().registerEvents(crystalStateListener, plugin);
        Bukkit.getPluginManager().registerEvents(playerStateListener, plugin);

        for (Player player : Bukkit.getOnlinePlayers()) {
            users.add(player);
        }

        return true;
    }

    private void removeLegacyConfig() {
        boolean changed = false;
        if (plugin.getConfig().isSet("features.fast-crystals.default-state")) {
            plugin.getConfig().set("features.fast-crystals.default-state", null);
            changed = true;
        }
        if (plugin.getConfig().isSet("features.fast-crystals.allowed-base-blocks")) {
            plugin.getConfig().set("features.fast-crystals.allowed-base-blocks", null);
            changed = true;
        }
        if (changed) {
            plugin.saveConfig();
        }
    }

    @Override
    protected void onDisable() {
        if (packetHook != null) {
            packetHook.uninstall();
            packetHook = null;
        }

        if (crystalStateListener != null) {
            HandlerList.unregisterAll(crystalStateListener);
            crystalStateListener = null;
        }

        if (playerStateListener != null) {
            HandlerList.unregisterAll(playerStateListener);
            playerStateListener = null;
        }

        if (crystals != null) {
            crystals.clear();
        }

        if (users != null) {
            users.clear();
        }
    }

    public UserRepository users() {
        return users;
    }

    public CrystalRepository crystals() {
        return crystals;
    }

    public boolean isToggled(Player player) {
        PersistentDataContainer container = player.getPersistentDataContainer();
        return container.getOrDefault(toggleKey, PersistentDataType.BYTE, (byte) 1) == 1;
    }

    public void setToggled(Player player, boolean enabled) {
        player.getPersistentDataContainer().set(toggleKey, PersistentDataType.BYTE, (byte) (enabled ? 1 : 0));
    }

    public boolean toggle(Player player) {
        boolean newState = !isToggled(player);
        setToggled(player, newState);
        return newState;
    }

    public void spawnCrystal(Location location, Player player, ItemStack item) {
        Location spawnLocation = location.clone();
        if (!AIR_TYPES.contains(spawnLocation.getBlock().getType())) {
            return;
        }

        spawnLocation.add(0.0, 1.0, 0.0);
        List<Entity> nearby = new ArrayList<>(spawnLocation.getWorld().getNearbyEntities(
                spawnLocation,
                0.5,
                1.0,
                0.5,
                entity -> !(entity instanceof Player other)
                        || (other.getGameMode() != GameMode.SPECTATOR && player.canSee(other))
        ));

        if (!nearby.isEmpty()) {
            return;
        }

        spawnLocation.subtract(0.0, 1.0, 0.0);

        FastCrystalPlaceEvent event = new FastCrystalPlaceEvent(player, spawnLocation.clone(), item);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return;
        }

        location.getWorld().spawn(spawnLocation, EnderCrystal.class, crystal -> crystal.setShowingBottom(false));

        if (player.getGameMode() != GameMode.CREATIVE && player.getGameMode() != GameMode.SPECTATOR) {
            item.setAmount(item.getAmount() - 1);
        }
    }
}
