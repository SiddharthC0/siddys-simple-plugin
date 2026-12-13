
package org.siddharth.ssmp.chat;

import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.siddharth.ssmp.SiddysSimplePlugin;
import org.siddharth.ssmp.mechanics.PlaceholderSystem;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.siddharth.ssmp.mechanics.PlayerConfigurationSystem;

public class ChatMessageBuilder {

    private static final String NAME_TOKEN = "\u0001SSMP_NAME\u0002";
    private static final String MESSAGE_TOKEN = "\u0001SSMP_MESSAGE\u0002";

    private final SiddysSimplePlugin plugin;
    private final ChatConfig config;
    private final ChatProviderManager providers;
    private final PlaceholderSystem placeholders;
    private PlayerConfigurationSystem playerInfo;


    public void setPlayerInformationSystem(PlayerConfigurationSystem playerInfo) {this.playerInfo = playerInfo;}
    public ChatMessageBuilder(
            SiddysSimplePlugin plugin,
            ChatConfig config,
            ChatProviderManager providers,
            PlaceholderSystem placeholders
    ) {
        this.plugin = plugin;
        this.config = config;
        this.providers = providers;
        this.placeholders = placeholders;
    }


    public BaseComponent[] build(Player player, String message) {
        return build(player, message, null);
    }

    public BaseComponent[] build(Player player, String message, Player viewer) {
        String prefix = providers.getPrefix(player);
        String suffix = providers.getSuffix(player);
        String name = providers.getName(player);

        if (viewer != null
                && playerInfo != null
                && !playerInfo.isEnabled(viewer, "chat.show-nicknames")) {
            name = player.getName();
        }

        String template = config.getFormatting().getString(
                "format",
                "%ssmp_player_prefix%%player%%ssmp_player_suffix% &8» &f%message%"
        );

        template = template
                .replace("%ssmp_player_prefix%", prefix)
                .replace("%ssmp_player_suffix%", suffix)
                .replace("%player%", NAME_TOKEN)
                .replace("%message%", MESSAGE_TOKEN);

        if (config.getConfig().getBoolean("placeholders.internal", true)
                && placeholders != null) {
            template = placeholders.replace(player, template);
        } else if (config.getConfig().getBoolean("placeholders.placeholderapi", true)) {
            template = expandPapi(player, template);
        }

        TextComponent root = new TextComponent();
        int cursor = 0;

        while (cursor < template.length()) {
            int nameIndex = template.indexOf(NAME_TOKEN, cursor);
            int messageIndex = template.indexOf(MESSAGE_TOKEN, cursor);

            int next;

            if (nameIndex == -1) {
                next = messageIndex;
            } else if (messageIndex == -1) {
                next = nameIndex;
            } else {
                next = Math.min(nameIndex, messageIndex);
            }

            if (next == -1) {
                addLegacy(root, template.substring(cursor));
                break;
            }

            addLegacy(root, template.substring(cursor, next));

            if (next == nameIndex) {
                root.addExtra(createPlayerName(player, name));
                cursor = nameIndex + NAME_TOKEN.length();
            } else {
                addMessage(root, message);
                cursor = messageIndex + MESSAGE_TOKEN.length();
            }
        }

        return root.getExtra() == null
                ? new BaseComponent[]{root}
                : root.getExtra().toArray(new BaseComponent[0]);
    }

    /**
     * Returns online players whose real usernames occur in the message.
     * Matching is case-insensitive and respects username boundaries.
     */
    public List<Player> getMentionedPlayers(String message) {
        Map<String, Player> matches = findNameMatches(message);
        return new ArrayList<>(matches.values());
    }

    private Map<String, Player> findNameMatches(String message) {
        Map<String, Player> result = new LinkedHashMap<>();

        if (message == null || message.isEmpty()) {
            return result;
        }

        List<Player> online = new ArrayList<>(Bukkit.getOnlinePlayers());

        online.sort(Comparator.comparingInt(
                (Player player) -> player.getName().length()
        ).reversed());

        StringBuilder alternatives = new StringBuilder();

        for (Player player : online) {
            if (alternatives.length() > 0) {
                alternatives.append("|");
            }

            alternatives.append(Pattern.quote(player.getName()));
        }

        if (alternatives.length() == 0) {
            return result;
        }

        Pattern pattern = Pattern.compile(
                "(?i)(?<![A-Za-z0-9_])(" + alternatives + ")(?![A-Za-z0-9_])"
        );

        Matcher matcher = pattern.matcher(message);

        while (matcher.find()) {
            String matchedName = matcher.group(1);

            for (Player player : online) {
                if (player.getName().equalsIgnoreCase(matchedName)) {
                    result.putIfAbsent(
                            player.getUniqueId().toString(),
                            player
                    );
                    break;
                }
            }
        }

        return result;
    }

    private void addMessage(TextComponent root, String message) {
        if (message == null) {
            return;
        }

        Matcher matcher = createNamePattern(message);

        if (matcher == null) {
            addPlainMessage(root, message);
            return;
        }

        int cursor = 0;

        while (matcher.find()) {
            addPlainMessage(root, message.substring(cursor, matcher.start()));

            String matchedName = matcher.group(1);
            String formatted = config.getFormatting()
                    .getBoolean("message.translate-colors", false)
                    ? translate(matchedName)
                    : matchedName;

            for (BaseComponent component : TextComponent.fromLegacyText(formatted)) {
                component.setBold(true);
                root.addExtra(component);
            }

            cursor = matcher.end();
        }

        addPlainMessage(root, message.substring(cursor));
    }

    private Matcher createNamePattern(String message) {
        if (message == null || message.isEmpty()) {
            return null;
        }

        List<Player> online = new ArrayList<>(Bukkit.getOnlinePlayers());

        online.sort(Comparator.comparingInt(
                (Player player) -> player.getName().length()
        ).reversed());

        StringBuilder alternatives = new StringBuilder();

        for (Player player : online) {
            if (alternatives.length() > 0) {
                alternatives.append("|");
            }

            alternatives.append(Pattern.quote(player.getName()));
        }

        if (alternatives.length() == 0) {
            return null;
        }

        Pattern pattern = Pattern.compile(
                "(?i)(?<![A-Za-z0-9_])(" + alternatives + ")(?![A-Za-z0-9_])"
        );

        return pattern.matcher(message);
    }

    private void addPlainMessage(TextComponent root, String message) {
        if (message.isEmpty()) {
            return;
        }

        if (config.getFormatting().getBoolean("message.translate-colors", false)) {
            addLegacy(root, message);
        } else {
            root.addExtra(new TextComponent(message));
        }
    }

    private TextComponent createPlayerName(Player player, String name) {
        String displayName = translate(name);
        TextComponent component = new TextComponent(
                TextComponent.fromLegacyText(displayName)
        );

        if (config.getHover().getBoolean("enabled", true)
                && config.getHover().getBoolean("player.enabled", true)) {

            List<String> lines = config.getHover().getStringList("player.lines");

            if (!lines.isEmpty()) {
                String hoverText = String.join("\n", lines);
                hoverText = resolve(player, hoverText);
                hoverText = translate(hoverText);

                component.setHoverEvent(new HoverEvent(
                        HoverEvent.Action.SHOW_TEXT,
                        TextComponent.fromLegacyText(hoverText)
                ));
            }
        }

        if (config.getHover().getBoolean("click.enabled", false)) {
            String actionName = config.getHover().getString(
                    "click.action",
                    "SUGGEST_COMMAND"
            );

            String value = config.getHover().getString(
                    "click.value",
                    "/msg %realname% "
            );

            value = resolve(player, value);

            try {
                ClickEvent.Action action = ClickEvent.Action.valueOf(
                        actionName.toUpperCase(Locale.ROOT)
                );

                component.setClickEvent(new ClickEvent(action, value));
            } catch (IllegalArgumentException e) {
                plugin.getLogger().warning(
                        "Invalid chat click action: " + actionName
                );
            }
        }

        return component;
    }

    private void addLegacy(TextComponent root, String text) {
        if (text.isEmpty()) {
            return;
        }

        for (BaseComponent component : TextComponent.fromLegacyText(translate(text))) {
            root.addExtra(component);
        }
    }

    private String resolve(Player player, String text) {
        if (text == null) {
            return "";
        }

        if (placeholders != null) {
            text = placeholders.replace(player, text);
        }

        return expandPapi(player, text);
    }

    private String expandPapi(Player player, String text) {
        if (!config.getConfig().getBoolean("placeholders.placeholderapi", true)) {
            return text;
        }

        if (plugin.getServer().getPluginManager().getPlugin("PlaceholderAPI") == null) {
            return text;
        }

        try {
            Class<?> papi = Class.forName(
                    "me.clip.placeholderapi.PlaceholderAPI"
            );

            return (String) papi.getMethod(
                    "setPlaceholders",
                    Player.class,
                    String.class
            ).invoke(null, player, text);

        } catch (Exception e) {
            plugin.reportException(e);
            plugin.getLogger().warning(
                    "PlaceholderAPI expansion failed: " + e.getMessage()
            );
            return text;
        }
    }

    private String translate(String text) {
        if (text == null) {
            return "";
        }

        if (!config.getConfig().getBoolean("colors.enabled", true)) {
            return text;
        }

        return ChatColor.translateAlternateColorCodes('&', text);
    }
}
