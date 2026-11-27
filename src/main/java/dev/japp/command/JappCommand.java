package dev.japp.command;

import dev.japp.JAPP;
import dev.japp.feature.Feature;
import dev.japp.feature.crystals.FastCrystalsFeature;
import dev.japp.feature.paper.PaperBooleanFeature;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class JappCommand implements CommandExecutor, TabCompleter {

    private static final String ADMIN_PERMISSION = "japp.admin";
    private static final Set<String> TRUE_VALUES = Set.of("true", "yes", "on", "enable", "enabled");
    private static final Set<String> FALSE_VALUES = Set.of("false", "no", "off", "disable", "disabled");

    private final JAPP plugin;

    public JappCommand(JAPP plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            plugin.messages().send(sender, "usage");
            return true;
        }

        String action = normalize(args[0]);
        if (action.equals("reload")) {
            reload(sender);
            return true;
        }
        if (action.equals("status")) {
            status(sender);
            return true;
        }
        if (action.equals("setvalue")) {
            setValue(sender, args);
            return true;
        }
        if (action.equals("all")) {
            all(sender, args);
            return true;
        }

        Feature feature = findFeature(args[0]);
        if (feature == null) {
            plugin.messages().send(sender, "unknown-feature", Placeholder.unparsed("input", args[0]));
            return true;
        }
        feature(sender, feature, args);
        return true;
    }

    private void reload(CommandSender sender) {
        if (!hasAdmin(sender)) {
            plugin.messages().send(sender, "no-permission");
            return;
        }
        plugin.reloadEverything();
        plugin.messages().send(sender, "reloaded");
    }

    private void status(CommandSender sender) {
        if (!hasAdmin(sender)) {
            plugin.messages().send(sender, "no-permission");
            return;
        }

        plugin.messages().send(sender, "status-header");
        for (Feature feature : plugin.features().all()) {
            sendState(sender, feature);
        }
    }

    private void feature(CommandSender sender, Feature feature, String[] args) {
        if (args.length == 1) {
            if (feature.id().equals("fast-crystals") && sender instanceof Player player && !hasAdmin(sender)) {
                fastCrystalsToggle(player);
                return;
            }
            if (!hasAdmin(sender)) {
                plugin.messages().send(sender, "no-permission");
                return;
            }
            sendState(sender, feature);
            return;
        }

        String mode = normalize(args[1]);
        if (feature.id().equals("fast-crystals") && mode.equals("toggle")) {
            fastCrystalsToggle(sender);
            return;
        }
        if (!hasAdmin(sender)) {
            plugin.messages().send(sender, "no-permission");
            return;
        }
        if (feature.alwaysActive()) {
            plugin.messages().send(sender, "feature-always-active",
                    Placeholder.unparsed("feature", display(feature.id())));
            return;
        }

        if (TRUE_VALUES.contains(mode)) {
            setFeatureEnabled(sender, feature, true);
            return;
        }
        if (FALSE_VALUES.contains(mode)) {
            setFeatureEnabled(sender, feature, false);
            return;
        }
        plugin.messages().send(sender, "usage");
    }

    private void all(CommandSender sender, String[] args) {
        if (!hasAdmin(sender)) {
            plugin.messages().send(sender, "no-permission");
            return;
        }
        if (args.length == 1) {
            status(sender);
            return;
        }

        String mode = normalize(args[1]);
        if (mode.equals("toggle")) {
            boolean enabled = !plugin.features().allEnabled();
            plugin.features().setAllEnabled(enabled);
            plugin.messages().send(sender, enabled ? "all-enabled" : "all-disabled");
            return;
        }
        if (TRUE_VALUES.contains(mode)) {
            plugin.features().setAllEnabled(true);
            plugin.messages().send(sender, "all-enabled");
            return;
        }
        if (FALSE_VALUES.contains(mode)) {
            plugin.features().setAllEnabled(false);
            plugin.messages().send(sender, "all-disabled");
            return;
        }
        plugin.messages().send(sender, "usage");
    }

    private void setValue(CommandSender sender, String[] args) {
        if (!hasAdmin(sender)) {
            plugin.messages().send(sender, "no-permission");
            return;
        }
        if (args.length < 3) {
            plugin.messages().send(sender, "usage");
            return;
        }

        Feature feature = findFeature(args[1]);
        if (feature == null) {
            plugin.messages().send(sender, "unknown-feature", Placeholder.unparsed("input", args[1]));
            return;
        }

        String key = findKey(feature, args[2]);
        if (key == null) {
            plugin.messages().send(sender, "unknown-key",
                    Placeholder.unparsed("feature", display(feature.id())),
                    Placeholder.unparsed("input", args[2]));
            return;
        }

        String path = "features." + feature.id() + "." + key;
        String displayKey = display(key);
        int valueIndex = 3;
        ConfigurationSection section = plugin.getConfig().getConfigurationSection(path);
        if (section != null) {
            if (args.length < 4) {
                plugin.messages().send(sender, "usage");
                return;
            }
            String child = findChildKey(section, args[3]);
            if (child == null) {
                plugin.messages().send(sender, "unknown-key",
                        Placeholder.unparsed("feature", display(feature.id())),
                        Placeholder.unparsed("input", args[3]));
                return;
            }
            path = path + "." + child;
            displayKey = displayKey + "." + display(child);
            valueIndex = 4;
        }

        if (args.length == valueIndex) {
            Object value = plugin.getConfig().get(path);
            plugin.messages().send(sender, "value-get",
                    Placeholder.unparsed("feature", display(feature.id())),
                    Placeholder.unparsed("key", displayKey),
                    Placeholder.unparsed("value", formatValue(value)));
            return;
        }

        String raw = String.join(" ", Arrays.copyOfRange(args, valueIndex, args.length));
        Object current = plugin.getConfig().get(path);
        Object parsed;
        try {
            parsed = parseValue(current, raw);
        } catch (IllegalArgumentException exception) {
            plugin.messages().send(sender, "invalid-value",
                    Placeholder.unparsed("feature", display(feature.id())),
                    Placeholder.unparsed("key", displayKey),
                    Placeholder.unparsed("input", raw));
            return;
        }

        if ("enabled".equals(key) && parsed instanceof Boolean enabled) {
            setFeatureEnabled(sender, feature, enabled);
            return;
        }

        plugin.getConfig().set(path, parsed);
        plugin.saveConfig();
        feature.onConfigChanged();

        if (feature.active()) {
            feature.disable();
            feature.enable();
        }

        plugin.messages().send(sender, "value-set",
                Placeholder.unparsed("feature", display(feature.id())),
                Placeholder.unparsed("key", displayKey),
                Placeholder.unparsed("value", formatValue(parsed)));
    }

    private void setFeatureEnabled(CommandSender sender, Feature feature, boolean enabled) {
        plugin.features().setEnabled(feature.id(), enabled);
        if (enabled && !feature.active()) {
            plugin.messages().send(sender, "feature-unavailable",
                    Placeholder.unparsed("feature", display(feature.id())));
            return;
        }
        plugin.messages().send(sender, enabled ? "feature-enabled" : "feature-disabled",
                Placeholder.unparsed("feature", display(feature.id())));
    }

    private void fastCrystalsToggle(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "players-only");
            return;
        }
        Feature feature = plugin.features().get("fast-crystals");
        if (!(feature instanceof FastCrystalsFeature crystals) || !crystals.active()) {
            plugin.messages().send(player, "crystals-unavailable");
            return;
        }
        boolean enabled = crystals.toggle(player);
        plugin.messages().send(player, enabled ? "crystals-on" : "crystals-off");
    }

    private void sendState(CommandSender sender, Feature feature) {
        String stateKey = stateKey(feature);
        String state = plugin.getConfig().getString("messages." + stateKey, stateKey);
        plugin.messages().send(sender, "status-line",
                Placeholder.unparsed("feature", display(feature.id())),
                Placeholder.parsed("state", state));
    }

    private String stateKey(Feature feature) {
        if (!feature.configuredEnabled()) {
            return "status-off";
        }
        if (feature.active()) {
            return "status-enabled";
        }
        if (feature instanceof FastCrystalsFeature || feature instanceof PaperBooleanFeature) {
            return "status-unavailable";
        }
        return "status-disabled";
    }

    private Feature findFeature(String input) {
        String normalized = normalize(input);
        for (Feature feature : plugin.features().all()) {
            if (normalize(feature.id()).equals(normalized)) {
                return feature;
            }
        }
        return null;
    }

    private String findKey(Feature feature, String input) {
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("features." + feature.id());
        if (section == null) {
            return null;
        }
        String normalized = normalize(input);
        for (String key : section.getKeys(false)) {
            if (normalize(key).equals(normalized)) {
                return key;
            }
        }
        return null;
    }

    private String findChildKey(ConfigurationSection section, String input) {
        String normalized = normalize(input);
        for (String key : section.getKeys(false)) {
            if (normalize(key).equals(normalized)) {
                return key;
            }
        }
        return null;
    }

    private Object parseValue(Object current, String raw) {
        if (current instanceof Boolean) {
            String value = raw.trim().toLowerCase(Locale.ROOT);
            if (TRUE_VALUES.contains(value)) {
                return Boolean.TRUE;
            }
            if (FALSE_VALUES.contains(value)) {
                return Boolean.FALSE;
            }
            throw new IllegalArgumentException();
        }
        if (current instanceof Integer) {
            return Integer.parseInt(raw.trim());
        }
        if (current instanceof Long) {
            return Long.parseLong(raw.trim());
        }
        if (current instanceof Double || current instanceof Float) {
            return Double.parseDouble(raw.trim());
        }
        if (current instanceof List<?> list) {
            List<String> values = Arrays.stream(raw.split(","))
                    .map(String::trim)
                    .filter(value -> !value.isEmpty())
                    .toList();
            if (uppercaseList(list)) {
                values = values.stream().map(value -> value.toUpperCase(Locale.ROOT)).toList();
            }
            return values;
        }
        return raw;
    }

    private boolean uppercaseList(List<?> list) {
        boolean sawValue = false;
        for (Object element : list) {
            if (!(element instanceof String value) || value.isEmpty()) {
                continue;
            }
            sawValue = true;
            if (!value.equals(value.toUpperCase(Locale.ROOT))) {
                return false;
            }
        }
        return sawValue;
    }

    private String formatValue(Object value) {
        if (value instanceof List<?> list) {
            return String.join(", ", list.stream().map(String::valueOf).toList());
        }
        return String.valueOf(value);
    }

    private boolean hasAdmin(CommandSender sender) {
        return sender.hasPermission(ADMIN_PERMISSION);
    }

    private List<String> featureNames() {
        return plugin.features().all().stream().map(feature -> display(feature.id())).toList();
    }

    private List<String> configKeys(Feature feature) {
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("features." + feature.id());
        if (section == null) {
            return List.of();
        }
        return section.getKeys(false).stream().map(JappCommand::display).sorted().toList();
    }

    private static String normalize(String input) {
        return input.toLowerCase(Locale.ROOT)
                .replace("_", "")
                .replace("-", "")
                .replace(" ", "");
    }

    private static String display(String value) {
        return value.replace('-', '_');
    }

    private List<String> filter(List<String> options, String input) {
        String normalized = normalize(input);
        return options.stream().filter(option -> normalize(option).startsWith(normalized)).toList();
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length == 1) {
            List<String> options = new ArrayList<>();
            if (hasAdmin(sender)) {
                options.add("reload");
                options.add("status");
                options.add("setvalue");
                options.add("all");
                options.addAll(featureNames());
            } else {
                options.add("fast-crystals");
            }
            return filter(options, args[0]);
        }

        String action = normalize(args[0]);
        if (action.equals("all")) {
            if (!hasAdmin(sender)) {
                return List.of();
            }
            if (args.length == 2) {
                return filter(List.of("enable", "disable", "toggle"), args[1]);
            }
            return List.of();
        }
        if (action.equals("setvalue")) {
            if (!hasAdmin(sender)) {
                return List.of();
            }
            if (args.length == 2) {
                return filter(featureNames(), args[1]);
            }
            if (args.length == 3) {
                Feature feature = findFeature(args[1]);
                if (feature == null) {
                    return List.of();
                }
                return filter(configKeys(feature), args[2]);
            }
            if (args.length == 4) {
                Feature feature = findFeature(args[1]);
                if (feature == null) {
                    return List.of();
                }
                String key = findKey(feature, args[2]);
                if (key == null) {
                    return List.of();
                }
                ConfigurationSection section = plugin.getConfig().getConfigurationSection("features." + feature.id() + "." + key);
                if (section == null) {
                    return List.of();
                }
                return filter(section.getKeys(false).stream().map(JappCommand::display).sorted().toList(), args[3]);
            }
            return List.of();
        }

        Feature feature = findFeature(args[0]);
        if (feature == null) {
            return List.of();
        }
        if (args.length == 2) {
            List<String> options = new ArrayList<>();
            if (feature.id().equals("fast-crystals")) {
                if (hasAdmin(sender)) {
                    options.add("enable");
                    options.add("disable");
                }
                if (sender instanceof Player) {
                    options.add("toggle");
                }
            } else if (hasAdmin(sender) && !feature.alwaysActive()) {
                options.add("enable");
                options.add("disable");
            }
            return filter(options, args[1]);
        }
        return List.of();
    }
}
