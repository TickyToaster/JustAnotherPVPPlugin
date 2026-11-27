package dev.japp.feature.crystals;

import org.bukkit.entity.Player;

public final class CUser {

    private final Player player;
    private final FastCrystalsFeature feature;

    private AnimPackets lastPacket = AnimPackets.MISC;
    private boolean ignoreAnim;

    public CUser(FastCrystalsFeature feature, Player player) {
        this.feature = feature;
        this.player = player;
    }

    public Player player() {
        return player;
    }

    public AnimPackets lastPacket() {
        return lastPacket;
    }

    public void lastPacket(AnimPackets lastPacket) {
        this.lastPacket = lastPacket;
    }

    public boolean ignoreAnim() {
        return ignoreAnim;
    }

    public void ignoreAnim(boolean ignoreAnim) {
        this.ignoreAnim = ignoreAnim;
    }

    public boolean fastCrystalsEnabled() {
        return feature.isToggled(player);
    }
}
