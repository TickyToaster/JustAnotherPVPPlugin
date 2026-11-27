package dev.japp.feature.crystals.listener;

import com.github.retrooper.packetevents.event.SimplePacketListenerAbstract;
import com.github.retrooper.packetevents.event.simple.PacketPlayReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.InteractionHand;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import dev.japp.feature.crystals.CUser;
import dev.japp.feature.crystals.FastCrystalsFeature;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.EnumSet;
import java.util.Set;

public final class InteractEntityListener extends SimplePacketListenerAbstract {

    private final FastCrystalsFeature feature;
    private final Set<Material> allowedBlocks = EnumSet.of(Material.OBSIDIAN, Material.BEDROCK);

    public InteractEntityListener(FastCrystalsFeature feature) {
        this.feature = feature;
    }

    @Override
    public void onPacketPlayReceive(@NotNull PacketPlayReceiveEvent event) {
        if (!feature.active()) {
            return;
        }
        if (event.getPacketType() != PacketType.Play.Client.INTERACT_ENTITY) {
            return;
        }
        if (event.isCancelled()) {
            return;
        }

        WrapperPlayClientInteractEntity packet = new WrapperPlayClientInteractEntity(event);
        if (packet.getAction() != WrapperPlayClientInteractEntity.InteractAction.INTERACT_AT) {
            return;
        }

        Player player = event.getPlayer();
        if (player == null || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }

        CUser user = feature.users().get(player);
        if (user == null || !user.fastCrystalsEnabled()) {
            return;
        }

        EnderCrystal crystal = feature.crystals().get(packet.getEntityId());
        if (crystal == null) {
            return;
        }

        Location eyeLocation = player.getEyeLocation();
        Vector direction = eyeLocation.getDirection();
        InteractionHand hand = packet.getHand();

        Bukkit.getRegionScheduler().run(feature.plugin(), eyeLocation, task -> {
            ItemStack currentItem = hand == InteractionHand.MAIN_HAND
                    ? player.getInventory().getItemInMainHand()
                    : player.getInventory().getItemInOffHand();
            if (currentItem.getType() != Material.END_CRYSTAL) {
                return;
            }

            AttributeInstance blockRange = player.getAttribute(Attribute.BLOCK_INTERACTION_RANGE);
            if (blockRange == null) {
                return;
            }

            RayTraceResult result = eyeLocation.getWorld().rayTraceBlocks(eyeLocation, direction, blockRange.getValue());
            if (result == null) {
                return;
            }

            Block block = result.getHitBlock();
            if (block == null || !allowedBlocks.contains(block.getType())) {
                return;
            }

            Location blockLocation = crystal.getLocation().subtract(0.5, 1.0, 0.5);
            if (!block.getLocation().equals(blockLocation)) {
                return;
            }

            feature.spawnCrystal(crystal.getLocation(), player, currentItem);
        });
    }
}
