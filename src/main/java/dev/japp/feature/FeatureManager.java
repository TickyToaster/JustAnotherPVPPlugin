package dev.japp.feature;

import dev.japp.JAPP;
import dev.japp.feature.bow.BowBoostFeature;
import dev.japp.feature.bucket.BucketDrainFeature;
import dev.japp.feature.offhand.OffhandSwingFeature;
import dev.japp.feature.paper.PaperBooleanFeature;
import dev.japp.feature.projectile.PearlCatchFeature;
import dev.japp.feature.spear.SpearFeature;
import dev.japp.feature.windcharge.WindChargeResetFeature;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class FeatureManager {

    private final JAPP plugin;
    private final Map<String, Feature> features = new LinkedHashMap<>();

    public FeatureManager(JAPP plugin) {
        this.plugin = plugin;
    }

    public void setup() {
        register(new OffhandSwingFeature(plugin));
        register(new BucketDrainFeature(plugin));
        register(new SpearFeature(plugin));
        register(new BowBoostFeature(plugin));
        register(new PaperBooleanFeature(plugin, "shield-stunning",
                "skip-vanilla-damage-tick-when-shield-blocked",
                "skipVanillaDamageTickWhenShieldBlocked", false));
        register(new PaperBooleanFeature(plugin, "attribute-swapping",
                "update-equipment-on-player-actions",
                "updateEquipmentOnPlayerActions", false));
        register(new PearlCatchFeature(plugin));
        register(new WindChargeResetFeature(plugin));
        enableConfigured();
    }

    public void reload() {
        disableAll();
        enableConfigured();
    }

    public void enableConfigured() {
        for (Feature feature : features.values()) {
            if (feature.configuredEnabled()) {
                feature.enable();
            } else if (feature instanceof PaperBooleanFeature paper) {
                paper.applyDisabledState();
            }
        }
    }

    public void disableAll() {
        for (Feature feature : features.values()) {
            feature.disable();
        }
    }

    public Feature get(String id) {
        return features.get(id);
    }

    public List<Feature> toggleable() {
        return features.values().stream().filter(feature -> !feature.alwaysActive()).toList();
    }

    public void setAllEnabled(boolean enabled) {
        List<Feature> toggleable = toggleable();
        for (Feature feature : toggleable) {
            plugin.getConfig().set("features." + feature.id() + ".enabled", enabled);
        }
        plugin.saveConfig();
        for (Feature feature : toggleable) {
            if (feature instanceof PaperBooleanFeature paper) {
                paper.setFeatureState(enabled);
            }
            if (enabled) {
                feature.enable();
            } else {
                feature.disable();
            }
        }
    }

    public boolean allEnabled() {
        return toggleable().stream().allMatch(Feature::configuredEnabled);
    }

    public boolean setEnabled(String id, boolean enabled) {
        Feature feature = features.get(id);
        if (feature == null) {
            return false;
        }
        plugin.getConfig().set("features." + id + ".enabled", enabled);
        plugin.saveConfig();
        if (feature instanceof PaperBooleanFeature paper) {
            paper.setFeatureState(enabled);
        }
        if (enabled) {
            feature.enable();
        } else {
            feature.disable();
        }
        return true;
    }

    public List<Feature> all() {
        return new ArrayList<>(features.values());
    }

    private void register(Feature feature) {
        features.put(feature.id(), feature);
    }
}
