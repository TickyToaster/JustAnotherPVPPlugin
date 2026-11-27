package dev.japp.feature.crystals;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.SimplePacketListenerAbstract;
import dev.japp.feature.crystals.listener.AnimationListener;
import dev.japp.feature.crystals.listener.InteractEntityListener;
import dev.japp.feature.crystals.listener.LastPacketListener;

import java.util.List;

public final class CrystalPacketHook {

    private final List<SimplePacketListenerAbstract> listeners;

    public CrystalPacketHook(FastCrystalsFeature feature) {
        this.listeners = List.of(
                new AnimationListener(feature),
                new InteractEntityListener(feature),
                new LastPacketListener(feature)
        );
    }

    public void install() {
        for (SimplePacketListenerAbstract listener : listeners) {
            PacketEvents.getAPI().getEventManager().registerListener(listener);
        }
    }

    public void uninstall() {
        for (SimplePacketListenerAbstract listener : listeners) {
            try {
                PacketEvents.getAPI().getEventManager().unregisterListener(listener);
            } catch (Throwable ignored) {
            }
        }
    }
}
