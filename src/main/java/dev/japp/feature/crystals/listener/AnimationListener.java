package dev.japp.feature.crystals.listener;

import com.github.retrooper.packetevents.event.SimplePacketListenerAbstract;
import com.github.retrooper.packetevents.event.simple.PacketPlayReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import dev.japp.feature.crystals.AnimPackets;
import dev.japp.feature.crystals.CUser;
import dev.japp.feature.crystals.FastCrystalsFeature;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

public final class AnimationListener extends SimplePacketListenerAbstract {

    private final FastCrystalsFeature feature;

    public AnimationListener(FastCrystalsFeature feature) {
        this.feature = feature;
    }

    @Override
    public void onPacketPlayReceive(@NotNull PacketPlayReceiveEvent event) {
        if (!feature.active()) {
            return;
        }
        if (event.getPacketType() != PacketType.Play.Client.ANIMATION) {
            return;
        }
        if (event.isCancelled()) {
            return;
        }

        Player player = event.getPlayer();
        if (player == null) {
            return;
        }

        CUser user = feature.users().get(player);
        if (user == null || !user.fastCrystalsEnabled()) {
            return;
        }

        if (player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        if (isAttackDamageReduced(player)) {
            return;
        }

        AnimPackets lastPacket = user.lastPacket();
        Location eyeLocation = player.getEyeLocation();
        Vector direction = eyeLocation.getDirection();

        Bukkit.getRegionScheduler().run(feature.plugin(), eyeLocation, task -> {
            if (lastPacket == AnimPackets.IGNORE || user.ignoreAnim()) {
                return;
            }

            Location currentEyeLocation = player.getEyeLocation();
            if (eyeLocation.getWorld() != currentEyeLocation.getWorld()
                    || currentEyeLocation.distanceSquared(eyeLocation) > 100) {
                return;
            }

            AttributeInstance entityRange = player.getAttribute(Attribute.ENTITY_INTERACTION_RANGE);
            if (entityRange == null) {
                return;
            }

            RayTraceResult result = eyeLocation.getWorld().rayTraceEntities(
                    eyeLocation,
                    direction,
                    entityRange.getValue(),
                    0.0,
                    entity -> {
                        if (entity.getType() == EntityType.PLAYER) {
                            Player other = (Player) entity;
                            if (other.getGameMode() == GameMode.SPECTATOR) {
                                return false;
                            }
                            return !player.getUniqueId().equals(other.getUniqueId()) && player.canSee(other);
                        }
                        return entity.getType() == EntityType.END_CRYSTAL;
                    }
            );
            if (result == null) {
                return;
            }

            Entity entity = result.getHitEntity();
            if (entity == null || entity.getType() != EntityType.END_CRYSTAL) {
                return;
            }

            if (entity.getTicksLived() == 0) {
                return;
            }

            if (!entity.getBoundingBox().contains(eyeLocation.toVector())) {
                AttributeInstance blockRange = player.getAttribute(Attribute.BLOCK_INTERACTION_RANGE);
                if (blockRange == null) {
                    return;
                }
                RayTraceResult blockResult = eyeLocation.getWorld().rayTraceBlocks(eyeLocation, direction, blockRange.getValue());
                if (blockResult != null) {
                    Block block = blockResult.getHitBlock();
                    Vector eye = eyeLocation.toVector();
                    if (block != null) {
                        if (eye.distanceSquared(blockResult.getHitPosition()) <= eye.distanceSquared(result.getHitPosition())) {
                            return;
                        }
                        if (lastPacket != AnimPackets.START_DIGGING && lastPacket != AnimPackets.ATTACK) {
                            return;
                        }
                    }
                }
            }

            player.attack(entity);
        });
    }

    private boolean isAttackDamageReduced(Player player) {
        PotionEffect weakness = player.getPotionEffect(PotionEffectType.WEAKNESS);
        int weaknessLevel = weakness != null ? weakness.getAmplifier() + 1 : 0;

        PotionEffect strength = player.getPotionEffect(PotionEffectType.STRENGTH);
        int strengthLevel = strength != null ? strength.getAmplifier() + 1 : 0;

        return strengthLevel * 3 - weaknessLevel * 4 < 0;
    }
}
