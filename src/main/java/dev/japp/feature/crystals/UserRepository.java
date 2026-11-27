package dev.japp.feature.crystals;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class UserRepository {

    private final FastCrystalsFeature feature;
    private final Map<UUID, CUser> users = new ConcurrentHashMap<>();

    public UserRepository(FastCrystalsFeature feature) {
        this.feature = feature;
    }

    public void add(@NotNull Player player) {
        users.put(player.getUniqueId(), new CUser(feature, player));
    }

    public @Nullable CUser get(@NotNull Player player) {
        return users.get(player.getUniqueId());
    }

    public @Nullable CUser get(@NotNull UUID uuid) {
        return users.get(uuid);
    }

    public void remove(@NotNull UUID uuid) {
        users.remove(uuid);
    }

    public void clear() {
        users.clear();
    }
}
