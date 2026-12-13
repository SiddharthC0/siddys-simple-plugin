
package org.siddharth.ssmp.chat;

import net.md_5.bungee.api.chat.BaseComponent;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.siddharth.ssmp.SiddysSimplePlugin;
import org.siddharth.ssmp.mechanics.PlayerConfigurationSystem;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
public class ChatDelivery {

    private final SiddysSimplePlugin plugin;
    private final ChatConfig config;

    private PlayerConfigurationSystem playerInfo;

    public ChatDelivery(SiddysSimplePlugin plugin, ChatConfig config) {
        this.plugin = plugin;
        this.config = config;
    }

    public void setPlayerInformationSystem(PlayerConfigurationSystem playerInfo) {
        this.playerInfo = playerInfo;
    }

    public void deliver(
            Player sender,
            Collection<Player> recipients,
            BaseComponent[] message,
            Collection<Player> mentionedPlayers
    ) {
        deliver(sender, recipients, recipient -> message, mentionedPlayers);
    }

    public void deliver(
            Player sender,
            Collection<Player> recipients,
            Function<Player, BaseComponent[]> messageProvider,
            Collection<Player> mentionedPlayers
    ) {
        if (messageProvider == null || recipients == null) {
            return;
        }

        BaseComponent[] logMessage = messageProvider.apply(sender);

        if (logMessage != null) {
            plugin.getLogger().info(BaseComponent.toLegacyText(logMessage));
        }

        boolean skipDisconnected = config.getDelivery()
                .getBoolean("skip-disconnected", true);

        boolean pingsEnabled = config.getDelivery()
                .getBoolean("pings.enabled", true);

        boolean senderCanPing = playerInfo == null
                || playerInfo.isEnabled(sender, "chat.pings");

        boolean soundsEnabled = config.getDelivery()
                .getBoolean("sounds.enabled", true);

        boolean pingsAllowed = pingsEnabled && senderCanPing;

        for (Player recipient : recipients) {
            if (recipient == null) {
                continue;
            }

            if (skipDisconnected && !recipient.isOnline()) {
                continue;
            }

            try {
                BaseComponent[] message = messageProvider.apply(recipient);

                if (message == null) {
                    continue;
                }

                recipient.spigot().sendMessage(message);

                boolean isMentioned = pingsAllowed
                        && mentionedPlayers != null
                        && mentionedPlayers.stream().anyMatch(
                        mentioned -> mentioned != null
                                && mentioned.getUniqueId().equals(recipient.getUniqueId())
                );

                boolean receivesPing = isMentioned
                        && (playerInfo == null
                        || playerInfo.isEnabled(recipient, "notifications.chat-pings"));

                if (receivesPing) {
                    playSound(
                            recipient,
                            config.getDelivery().getString(
                                    "pings.sound",
                                    "ENTITY_EXPERIENCE_ORB_PICKUP"
                            )
                    );
                    continue;
                }

                boolean excludeSender = config.getDelivery()
                        .getBoolean("sounds.exclude-sender", false);

                if (soundsEnabled
                        && (playerInfo == null
                        || playerInfo.isEnabled(recipient, "chat.sounds"))
                        && (!excludeSender
                        || !recipient.getUniqueId().equals(sender.getUniqueId()))) {

                    playSound(
                            recipient,
                            config.getDelivery().getString(
                                    "sounds.sound",
                                    "BLOCK_NOTE_BLOCK_PLING"
                            )
                    );
                }

            } catch (Exception e) {
                plugin.reportException(e);
                plugin.getLogger().warning(
                        "Could not deliver chat to "
                                + recipient.getName() + ": " + e.getMessage()
                );
            }
        }
    }


    private void playSound(Player player, String soundName) {
        if (soundName == null || soundName.isBlank()) {
            return;
        }

        try {
            Sound sound = Sound.valueOf(soundName.trim().toUpperCase(Locale.ROOT));
            player.playSound(player.getLocation(), sound, 1.0f, 1.0f);
        } catch (IllegalArgumentException e) {
            plugin.getLogger().warning("Invalid chat sound: " + soundName);
        }
    }


    public void deliverFallback(
            Player sender,
            Collection<Player> recipients,
            String message
    ) {
        if (recipients == null) {
            return;
        }

        String fallback = "<" + sender.getName() + "> " + message;

        for (Player recipient : recipients) {
            if (recipient == null || !recipient.isOnline()) {
                continue;
            }

            try {
                recipient.sendMessage(fallback);
            } catch (Exception e) {
                plugin.getLogger().warning(
                        "Could not deliver fallback chat: " + e.getMessage()
                );
            }
        }
    }
}
