package dev.japp;

import dev.japp.command.JappCommand;
import dev.japp.config.Messages;
import dev.japp.feature.FeatureManager;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.logging.Level;

public final class JAPP extends JavaPlugin {

    private static JAPP instance;

    private Messages messages;
    private FeatureManager featureManager;

    public static JAPP getInstance() {
        return instance;
    }

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        loadConfigComments();
        migratePaperFeatures();
        removeObsoleteFeatures();
        getConfig().options().copyDefaults(true);
        applySpearComments();
        applyPearlCatchComments();
        applyProjectileComments();
        saveConfig();

        this.messages = new Messages(this);
        this.featureManager = new FeatureManager(this);
        this.featureManager.setup();

        JappCommand command = new JappCommand(this);
        PluginCommand pluginCommand = getCommand("japp");
        if (pluginCommand != null) {
            pluginCommand.setExecutor(command);
            pluginCommand.setTabCompleter(command);
        }
    }

    @Override
    public void onDisable() {
        if (this.featureManager != null) {
            this.featureManager.disableAll();
        }
        instance = null;
    }

    private void migratePaperFeatures() {
        migratePaperFeature("shield-stunning");
        migratePaperFeature("attribute-swapping");
        if (getConfig().isSet("features.paper")) {
            getConfig().set("features.paper", null);
            getLogger().info("Migrated features.paper to separate features.");
        }
    }

    private void migratePaperFeature(String id) {
        String oldPath = "features.paper." + id;
        String newPath = "features." + id + ".enabled";
        if (getConfig().isSet(oldPath) && !getConfig().isSet(newPath)) {
            getConfig().set(newPath, getConfig().getBoolean(oldPath));
            String comment = id.equals("shield-stunning")
                    ? "Enable shield stunning. (default: true)"
                    : "Allow attribute swapping. (default: true)";
            getConfig().setComments(newPath, java.util.List.of(comment));
        }
    }

    private void applySpearComments() {
        String base = "features.spear";
        getConfig().setComments(base + ".enabled", java.util.List.of("Spear lunge tweaks. (default: true)"));
        getConfig().setComments(base + ".momentum-override", java.util.List.of("How much the lunge ignores horizontal momentum (0-1). (default: 0.0)"));
        getConfig().setComments(base + ".damage-multiplier", java.util.List.of("Spear damage multiplier. (default: 1.0)"));
        getConfig().setComments(base + ".reach-multiplier", java.util.List.of("Spear reach multiplier. (default: 1.0)"));
        getConfig().setComments(base + ".lunge-distance-multiplier", java.util.List.of("Spear lunge distance multiplier. (default: 1.0)"));
        String delay = base + ".charge-delay-ticks";
        getConfig().setComments(delay, java.util.List.of("Right-click activation delay in ticks, per spear tier."));
        getConfig().setComments(delay + ".netherite", java.util.List.of("Netherite spear activation delay. (default: 8)"));
        getConfig().setComments(delay + ".diamond", java.util.List.of("Diamond spear activation delay. (default: 10)"));
        getConfig().setComments(delay + ".iron", java.util.List.of("Iron spear activation delay. (default: 12)"));
        getConfig().setComments(delay + ".copper", java.util.List.of("Copper spear activation delay. (default: 13)"));
        getConfig().setComments(delay + ".stone", java.util.List.of("Stone spear activation delay. (default: 14)"));
        getConfig().setComments(delay + ".golden", java.util.List.of("Golden spear activation delay. (default: 14)"));
        getConfig().setComments(delay + ".wooden", java.util.List.of("Wooden spear activation delay. (default: 15)"));
    }

    private void applyPearlCatchComments() {
        String base = "features.pearl-catch";
        getConfig().setComments(base + ".enabled", java.util.List.of("REST-style ender pearl + wind charge catch. (default: true)"));
        getConfig().setComments(base + ".hitbox", java.util.List.of("Catch hitbox padding. (default: 0.80)"));
        getConfig().setComments(base + ".min-ticks", java.util.List.of("Minimum projectile age before catching. (default: 5)"));
        getConfig().setComments(base + ".count-overlap", java.util.List.of("Count overlaps at the minimum age. (default: false)"));
        getConfig().setComments(base + ".max-ticks", java.util.List.of("Stop tracking after this many ticks. (default: 60)"));
    }

    private void applyProjectileComments() {
        String bow = "features.bow-boost";
        getConfig().setComments(bow + ".enabled", java.util.List.of("Bow self-hit boosting. (default: true)"));
        getConfig().setComments(bow + ".horizontal-velocity", java.util.List.of("Horizontal boost velocity. (default: 0.5)"));
        getConfig().setComments(bow + ".vertical-velocity", java.util.List.of("Vertical boost velocity. (default: 0.5)"));
        getConfig().setComments(bow + ".hitbox-expansion", java.util.List.of("Extra self-hit detection padding in blocks. (default: 0.0)"));
    }

    private void removeObsoleteFeatures() {
        removeObsoleteFeature("features.fast-crystals");
        removeObsoleteFeature("features.crystals");
        migrateConfigValue("features.pearl-catch.min-age-ticks", "features.pearl-catch.min-ticks");
        migrateConfigValue("features.pearl-catch.max-track-ticks", "features.pearl-catch.max-ticks");
        removeConfigKeys("features.pearl-catch", "min-age-ticks", "max-track-ticks", "debug", "disabled-worlds");
        removeObsoleteFeature("features.pearl-catching");
        removeObsoleteFeature("features.wind-charge-pearl");
        removeObsoleteFeature("features.projectile-tuning");
        removeObsoleteFeature("features.ender-pearl");
        removeObsoleteFeature("features.wind-charge");
        removeConfigKeys("features.bow-boost", "hitbox-threshold");
        if (getConfig().isSet("features.shield")) {
            getConfig().set("features.shield", null);
            getLogger().info("Removed obsolete feature config: features.shield");
        }
    }

    private void removeObsoleteFeature(String path) {
        if (getConfig().isSet(path)) {
            getConfig().set(path, null);
            getLogger().info("Removed obsolete feature config: " + path);
        }
    }

    private void migrateConfigValue(String oldPath, String newPath) {
        if (getConfig().isSet(oldPath) && !getConfig().isSet(newPath)) {
            getConfig().set(newPath, getConfig().get(oldPath));
        }
    }

    private void removeConfigKeys(String base, String... keys) {
        boolean changed = false;
        for (String key : keys) {
            String path = base + "." + key;
            if (getConfig().isSet(path)) {
                getConfig().set(path, null);
                changed = true;
            }
        }
        if (changed) {
            getLogger().info("Removed obsolete settings from " + base + ".");
        }
    }

    private void migrateFeature(String oldPath, String newPath) {
        ConfigurationSection old = getConfig().getConfigurationSection(oldPath);
        if (old == null || getConfig().isSet(newPath)) {
            return;
        }

        ConfigurationSection target = getConfig().createSection(newPath);
        for (String key : old.getKeys(false)) {
            target.set(key, old.get(key));
        }
        getConfig().set(oldPath, null);
        getLogger().info("Migrated " + oldPath + " to " + newPath + ".");
    }

    public void reloadEverything() {
        reloadConfig();
        loadConfigComments();
        getConfig().options().copyDefaults(true);
        applySpearComments();
        applyPearlCatchComments();
        applyProjectileComments();
        saveConfig();
        this.messages.reload();
        this.featureManager.reload();
    }

    private void loadConfigComments() {
        File file = new File(getDataFolder(), "config.yml");
        if (!file.isFile()) {
            return;
        }
        try {
            YamlConfiguration configuration = (YamlConfiguration) getConfig();
            configuration.options().parseComments(true);
            configuration.loadFromString(Files.readString(file.toPath(), StandardCharsets.UTF_8));
        } catch (IOException | InvalidConfigurationException exception) {
            getLogger().log(Level.WARNING, "Could not load config comments.", exception);
        }
    }

    public Messages messages() {
        return messages;
    }

    public FeatureManager features() {
        return featureManager;
    }
}
