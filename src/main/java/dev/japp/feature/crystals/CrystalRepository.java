package dev.japp.feature.crystals;

import org.bukkit.World;
import org.bukkit.entity.EnderCrystal;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class CrystalRepository {

    private final Map<Integer, EnderCrystal> crystals = new ConcurrentHashMap<>();

    public void add(@NotNull EnderCrystal crystal) {
        crystals.put(crystal.getEntityId(), crystal);
    }

    public @Nullable EnderCrystal get(int id) {
        return crystals.get(id);
    }

    public void remove(int id) {
        crystals.remove(id);
    }

    public void unloadWorldCrystals(@NotNull World world) {
        UUID worldId = world.getUID();
        crystals.entrySet().removeIf(entry -> {
            try {
                return entry.getValue().getWorld().getUID().equals(worldId);
            } catch (Exception exception) {
                return true;
            }
        });
    }

    public void clear() {
        crystals.clear();
    }
}
