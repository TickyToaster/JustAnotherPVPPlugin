package dev.japp.config;

import dev.japp.JAPP;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;

public final class Messages {

    private final JAPP plugin;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();

    private Component prefix;

    public Messages(JAPP plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        this.prefix = miniMessage.deserialize(plugin.getConfig().getString("messages.prefix", ""));
    }

    public Component get(String key, TagResolver... resolvers) {
        String raw = plugin.getConfig().getString("messages." + key, "");
        return miniMessage.deserialize(raw, resolvers);
    }

    public void send(CommandSender sender, String key, TagResolver... resolvers) {
        sender.sendMessage(prefix.append(get(key, resolvers)));
    }
}
