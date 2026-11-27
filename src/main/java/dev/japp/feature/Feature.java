package dev.japp.feature;

import dev.japp.JAPP;

import java.util.logging.Level;

public abstract class Feature {

    protected final JAPP plugin;
    private final String id;
    private boolean active;

    protected Feature(JAPP plugin, String id) {
        this.plugin = plugin;
        this.id = id;
    }

    public final String id() {
        return id;
    }

    public final JAPP plugin() {
        return plugin;
    }

    public final boolean active() {
        return active;
    }

    public final boolean configuredEnabled() {
        return alwaysActive() || plugin.getConfig().getBoolean("features." + id + ".enabled", true);
    }

    public boolean alwaysActive() {
        return false;
    }

    public final void enable() {
        if (active) {
            return;
        }
        if (!configuredEnabled()) {
            return;
        }
        try {
            if (onEnable()) {
                active = true;
                plugin.getLogger().info("Enabled feature: " + id);
            }
        } catch (Throwable throwable) {
            plugin.getLogger().log(Level.SEVERE, "Failed to enable feature: " + id, throwable);
            safeDisable();
        }
    }

    public final void disable() {
        if (!active) {
            return;
        }
        safeDisable();
        active = false;
        plugin.getLogger().info("Disabled feature: " + id);
    }

    private void safeDisable() {
        try {
            onDisable();
        } catch (Throwable throwable) {
            plugin.getLogger().log(Level.SEVERE, "Failed to disable feature: " + id, throwable);
        }
    }

    protected abstract boolean onEnable();

    protected abstract void onDisable();

    public void onConfigChanged() {
    }
}
