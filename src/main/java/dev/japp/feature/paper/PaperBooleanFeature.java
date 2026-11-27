package dev.japp.feature.paper;

import dev.japp.JAPP;
import dev.japp.feature.Feature;
import org.bukkit.Bukkit;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PaperBooleanFeature extends Feature {

    private static final String GLOBAL_CONFIG_CLASS = "io.papermc.paper.configuration.GlobalConfiguration";
    private static final String UNSAFE_SETTINGS_FIELD = "unsupportedSettings";

    private final String paperKey;
    private final String paperField;
    private final boolean enabledValue;

    public PaperBooleanFeature(JAPP plugin, String id, String paperKey, String paperField, boolean enabledValue) {
        super(plugin, id);
        this.paperKey = paperKey;
        this.paperField = paperField;
        this.enabledValue = enabledValue;
    }

    @Override
    protected boolean onEnable() {
        return applyState(enabledValue);
    }

    @Override
    protected void onDisable() {
    }

    public void setFeatureState(boolean enabled) {
        applyState(enabled ? enabledValue : !enabledValue);
    }

    public void applyDisabledState() {
        setFeatureState(false);
    }

    private boolean applyState(boolean value) {
        boolean synced = updatePaperFile(paperConfigPath(), value);
        boolean applied = applyToRuntime(value);
        if (applied && !synced) {
            plugin.getLogger().warning("Applied " + paperKey + " at runtime but could not persist it to config/paper-global.yml.");
        }
        return applied || synced;
    }

    private boolean updatePaperFile(Path paperConfig, boolean value) {
        if (!Files.exists(paperConfig)) {
            plugin.getLogger().warning("Could not find " + paperConfig + "; Paper setting will only be applied at runtime.");
            return false;
        }

        try {
            List<String> lines = new ArrayList<>(Files.readAllLines(paperConfig, StandardCharsets.UTF_8));
            int section = findSection(lines, "unsupported-settings");
            if (section < 0) {
                plugin.getLogger().warning("Could not find unsupported-settings in " + paperConfig + ".");
                return false;
            }

            int end = findBlockEnd(lines, section);
            String indent = findIndent(lines, section, end);
            if (!setValue(lines, section, end, indent, paperKey, Boolean.toString(value))) {
                return true;
            }

            Path backup = paperConfig.resolveSibling(paperConfig.getFileName() + ".japp.bak");
            if (!Files.exists(backup)) {
                Files.copy(paperConfig, backup);
            }

            Path temporary = paperConfig.resolveSibling(paperConfig.getFileName() + ".japp.tmp");
            Files.write(temporary, lines, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
            try {
                Files.move(temporary, paperConfig, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, paperConfig, StandardCopyOption.REPLACE_EXISTING);
            }

            plugin.getLogger().info("Updated config/paper-global.yml: " + paperKey + "=" + value);
            return true;
        } catch (IOException exception) {
            plugin.getLogger().log(Level.WARNING, "Could not update " + paperConfig + ".", exception);
            return false;
        }
    }

    private boolean setValue(List<String> lines, int section, int end, String indent, String key, String value) {
        Pattern pattern = Pattern.compile("^(\\s*" + Pattern.quote(key) + "\\s*:\\s*)([^\\s#]*)(.*)$");
        for (int index = section + 1; index < end; index++) {
            Matcher matcher = pattern.matcher(lines.get(index));
            if (matcher.matches()) {
                String updated = matcher.group(1) + value + matcher.group(3);
                if (updated.equals(lines.get(index))) {
                    return false;
                }
                lines.set(index, updated);
                return true;
            }
        }

        lines.add(end, indent + key + ": " + value);
        return true;
    }

    private int findSection(List<String> lines, String name) {
        for (int index = 0; index < lines.size(); index++) {
            String line = lines.get(index);
            if (!line.isEmpty() && !Character.isWhitespace(line.charAt(0)) && line.trim().equals(name + ":")) {
                return index;
            }
        }
        return -1;
    }

    private int findBlockEnd(List<String> lines, int section) {
        for (int index = section + 1; index < lines.size(); index++) {
            String line = lines.get(index);
            if (!line.isEmpty() && !Character.isWhitespace(line.charAt(0))) {
                return index;
            }
        }
        return lines.size();
    }

    private String findIndent(List<String> lines, int section, int end) {
        for (int index = section + 1; index < end; index++) {
            String line = lines.get(index);
            if (line.isBlank() || line.trim().startsWith("#")) {
                continue;
            }
            int length = 0;
            while (length < line.length() && Character.isWhitespace(line.charAt(length))) {
                length++;
            }
            if (length > 0) {
                return line.substring(0, length);
            }
        }
        return "  ";
    }

    private boolean applyToRuntime(boolean value) {
        try {
            Object settings = resolveUnsafeSettings();
            Field field = settings.getClass().getField(paperField);
            field.setBoolean(settings, value);
            plugin.getLogger().info("Paper setting " + paperKey + "=" + field.getBoolean(settings) + " applied for " + id() + ".");
            return true;
        } catch (ReflectiveOperationException exception) {
            plugin.getLogger().log(Level.WARNING, "Could not apply " + paperKey + " at runtime; a restart or /paper reload may be required.", exception);
            return false;
        }
    }

    private Object resolveUnsafeSettings() throws ReflectiveOperationException {
        ClassLoader loader = Bukkit.getServer().getClass().getClassLoader();
        Class<?> globalConfiguration;
        try {
            globalConfiguration = Class.forName(GLOBAL_CONFIG_CLASS, true, loader);
        } catch (ClassNotFoundException exception) {
            globalConfiguration = Class.forName(GLOBAL_CONFIG_CLASS);
        }

        Object configuration = globalConfiguration.getMethod("get").invoke(null);
        return globalConfiguration.getField(UNSAFE_SETTINGS_FIELD).get(configuration);
    }

    private Path paperConfigPath() {
        Path worldContainer = Bukkit.getWorldContainer().toPath().resolve("config").resolve("paper-global.yml");
        if (Files.exists(worldContainer)) {
            return worldContainer;
        }

        Path pluginRoot = plugin.getDataFolder().getParentFile().getParentFile().toPath()
                .resolve("config").resolve("paper-global.yml");
        return Files.exists(pluginRoot) ? pluginRoot : worldContainer;
    }
}
