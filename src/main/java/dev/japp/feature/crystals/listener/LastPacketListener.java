package dev.japp.feature.crystals.listener;

import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.SimplePacketListenerAbstract;
import com.github.retrooper.packetevents.event.simple.PacketPlayReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.DiggingAction;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientClickWindow;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerDigging;
import dev.japp.feature.crystals.AnimPackets;
import dev.japp.feature.crystals.CUser;
import dev.japp.feature.crystals.FastCrystalsFeature;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class LastPacketListener extends SimplePacketListenerAbstract {

    private final FastCrystalsFeature feature;

    public LastPacketListener(FastCrystalsFeature feature) {
        super(PacketListenerPriority.MONITOR);
        this.feature = feature;
    }

    @Override
    public void onPacketPlayReceive(@NotNull PacketPlayReceiveEvent event) {
        if (!feature.active()) {
            return;
        }

        Player player = event.getPlayer();
        if (player == null) {
            return;
        }

        CUser user = feature.users().get(player);
        if (user == null) {
            return;
        }

        AnimPackets animPacket = resolvePacket(event);

        if (user.lastPacket() == AnimPackets.ANIMATION) {
            user.ignoreAnim(animPacket == AnimPackets.INV_DROP || animPacket == AnimPackets.CREATIVE_INV_ACTION);
        }

        user.lastPacket(animPacket);
    }

    private AnimPackets resolvePacket(PacketPlayReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.ANIMATION) {
            return AnimPackets.ANIMATION;
        }
        if (event.getPacketType() == PacketType.Play.Client.PLAYER_DIGGING) {
            WrapperPlayClientPlayerDigging wrapper = new WrapperPlayClientPlayerDigging(event);
            if (wrapper.getAction() == DiggingAction.DROP_ITEM || wrapper.getAction() == DiggingAction.DROP_ITEM_STACK) {
                return AnimPackets.IGNORE;
            }
            if (wrapper.getAction() == DiggingAction.START_DIGGING) {
                return AnimPackets.START_DIGGING;
            }
        } else if (event.getPacketType() == PacketType.Play.Client.CLICK_WINDOW) {
            WrapperPlayClientClickWindow wrapper = new WrapperPlayClientClickWindow(event);
            if (wrapper.getWindowClickType() == WrapperPlayClientClickWindow.WindowClickType.THROW
                    || (wrapper.getWindowClickType() == WrapperPlayClientClickWindow.WindowClickType.PICKUP
                    && wrapper.getSlot() == -999)) {
                return AnimPackets.INV_DROP;
            }
        } else if (event.getPacketType() == PacketType.Play.Client.CREATIVE_INVENTORY_ACTION) {
            return AnimPackets.CREATIVE_INV_ACTION;
        } else if (event.getPacketType() == PacketType.Play.Client.PLAYER_BLOCK_PLACEMENT
                || event.getPacketType() == PacketType.Play.Client.USE_ITEM) {
            return AnimPackets.IGNORE;
        } else if (event.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY) {
            WrapperPlayClientInteractEntity wrapper = new WrapperPlayClientInteractEntity(event);
            if (wrapper.getAction() == WrapperPlayClientInteractEntity.InteractAction.ATTACK) {
                return AnimPackets.ATTACK;
            }
        } else if (event.getPacketType() == PacketType.Play.Client.ATTACK) {
            return AnimPackets.ATTACK;
        }

        return AnimPackets.MISC;
    }
}
