package org.siddharth.ssmp.mechanics;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;
import org.siddharth.ssmp.SiddysSimplePlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

public class TPASystem implements CommandExecutor, TabCompleter, Listener {

    private final SiddysSimplePlugin plugin;
    private final NicknameSystem nicknames;
    private final File configFile;
    private YamlConfiguration config;

    private final Map<UUID, Request> incoming = new HashMap<>();
    private final Map<UUID, Request> outgoing = new HashMap<>();
    private final Map<UUID, Teleport> teleports = new HashMap<>();

    private static class Request {
        private final UUID requester;
        private final UUID target;
        private final boolean teleportHere;
        private BukkitTask expiryTask;

        private Request(UUID requester, UUID target, boolean teleportHere) {
            this.requester = requester;
            this.target = target;
            this.teleportHere = teleportHere;
        }
    }

    private static class Teleport {
        private final UUID player;
        private final Location destination;
        private BukkitTask task;
        private int seconds;

        private Teleport(Player player, Location destination, int seconds) {
            this.player = player.getUniqueId();
            this.destination = destination.clone();
            this.seconds = seconds;
        }
    }

    public TPASystem(SiddysSimplePlugin plugin, NicknameSystem nicknames) {
        this.plugin = plugin;
        this.nicknames = nicknames;

        File folder = new File(plugin.getDataFolder(), "tpa");
        if (!folder.exists() && !folder.mkdirs()) {
            throw new IllegalStateException("Could not create TPA configuration folder: " + folder);
        }
        if (!folder.isDirectory()) {
            throw new IllegalStateException("TPA configuration path is not a directory: " + folder);
        }

        configFile = new File(folder, "config.yml");
        loadConfig();
    }

    /**
     * Loads the TPA configuration, adds any missing defaults, and saves the
     * resulting configuration without replacing existing custom values.
     */
    private void loadConfig() {
        config = YamlConfiguration.loadConfiguration(configFile);
        addDefaults();
        saveConfig();
    }

    private void addDefaults() {
        setDefault("enabled", true);
        setDefault("request.expiry", 60);

        setDefault("teleport.delay", 3);
        setDefault("teleport.cancel-on-move", true);
        setDefault("teleport.cancel-on-damage", true);
        setDefault("teleport.cancel-on-disconnect", true);

        setDefault("settings.allow-tpa", true);
        setDefault("settings.allow-tpahere", true);
        setDefault("settings.allow-cross-world", true);

        setDefault("messages.prefix", "&6&lSSMP &8» ");
        setDefault("messages.player-only", "&cOnly players can use this command.");
        setDefault("messages.disabled", "&cThe TPA system is disabled.");
        setDefault("messages.no-permission", "&cYou don't have permission.");
        setDefault("messages.usage", "&cUsage: /%command% <player>");
        setDefault("messages.player-not-found", "&cNo online player found matching that name or nickname.");
        setDefault("messages.ambiguous-player", "&cThat nickname matches multiple online players.");
        setDefault("messages.self-request", "&cYou cannot send a request to yourself.");
        setDefault("messages.request-sent", "&aTeleport request sent to &e%player%&a.");
        setDefault("messages.request-received", "&e%player% &ahas requested to teleport to you. Use &e/tpaccept %player% &aor &e/tpdeny %player%&a.");
        setDefault("messages.here-request-sent", "&aTeleport-here request sent to &e%player%&a.");
        setDefault("messages.here-request-received", "&e%player% &awants you to teleport to them. Use &e/tpaccept %player% &aor &e/tpdeny %player%&a.");
        setDefault("messages.request-expired", "&cYour teleport request has expired.");
        setDefault("messages.request-denied", "&cYour teleport request was denied.");
        setDefault("messages.request-cancelled", "&cYour outgoing teleport request was cancelled.");
        setDefault("messages.no-request", "&cYou don't have a matching pending request.");
        setDefault("messages.request-accepted", "&aRequest accepted. Teleporting in &e%seconds% seconds&a.");
        setDefault("messages.teleport-countdown", "&aTeleporting in &e%seconds%&a...");
        setDefault("messages.teleport-success", "&aTeleport successful!");
        setDefault("messages.teleport-cancelled", "&cTeleportation cancelled.");
        setDefault("messages.target-busy", "&cThat player already has a pending teleport request.");
        setDefault("messages.cross-world-disabled", "&cCross-world teleport requests are disabled.");
        setDefault("messages.target-disconnected", "&cThe other player disconnected.");

        config.options().copyDefaults(true);
    }

    /**
     * Unlike addDefault(), this also repairs explicitly blank values in an
     * existing configuration while preserving every non-blank custom value.
     */
    private void setDefault(String path, Object value) {
        if (!config.contains(path) || config.get(path) == null) {
            config.set(path, value);
            return;
        }

        Object current = config.get(path);
        if (current instanceof String string && string.isBlank()) {
            config.set(path, value);
        }
    }

    private void saveConfig() {
        try {
            config.save(configFile);
        } catch (IOException exception) {
            plugin.getLogger().log(Level.SEVERE,
                    "Could not save TPA configuration to " + configFile.getPath(), exception);
        }
    }

    private String message(String path) {
        String prefix = config.getString("messages.prefix", "&6&lSSMP &8» ");
        String value = config.getString("messages." + path);

        if (value == null || value.isBlank()) {
            value = "&cMissing message: " + path;
        }
        if (prefix == null) {
            prefix = "";
        }

        return ChatColor.translateAlternateColorCodes('&', prefix + value);
    }

    private void send(Player player, String path) {
        if (player != null) {
            player.sendMessage(message(path));
        }
    }

    private void send(Player player, String path, String placeholder, String replacement) {
        if (player == null) {
            return;
        }

        String safeReplacement = replacement == null ? "" : replacement;
        player.sendMessage(message(path).replace(placeholder, safeReplacement));
    }

    private Player resolvePlayer(String input, Player sender) {
        if (input == null || input.isBlank()) {
            return null;
        }

        String search = input.trim();

        Player exactName = Bukkit.getPlayerExact(search);
        if (exactName != null) {
            return exactName;
        }

        List<Player> exactNicknameMatches = new ArrayList<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            String nickname = nicknames == null ? null : nicknames.getNickname(player);
            if (nickname != null && nickname.equalsIgnoreCase(search)) {
                exactNicknameMatches.add(player);
            }
        }

        if (exactNicknameMatches.size() == 1) {
            return exactNicknameMatches.get(0);
        }
        if (exactNicknameMatches.size() > 1) {
            return null;
        }

        List<Player> partialMatches = new ArrayList<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            String playerName = player.getName();
            String nickname = nicknames == null ? null : nicknames.getNickname(player);

            boolean nameMatches = playerName.regionMatches(true, 0, search, 0, search.length());
            boolean nicknameMatches = nickname != null
                    && nickname.regionMatches(true, 0, search, 0, search.length());

            if (nameMatches || nicknameMatches) {
                partialMatches.add(player);
            }
        }

        return partialMatches.size() == 1 ? partialMatches.get(0) : null;
    }

    private boolean hasAmbiguousNickname(String input) {
        if (input == null || input.isBlank() || nicknames == null) {
            return false;
        }

        int matches = 0;
        for (Player player : Bukkit.getOnlinePlayers()) {
            String nickname = nicknames.getNickname(player);
            if (nickname != null && nickname.equalsIgnoreCase(input)) {
                matches++;
                if (matches > 1) {
                    return true;
                }
            }
        }
        return false;
    }

    private String displayName(Player player) {
        if (nicknames == null) {
            return player.getName();
        }

        String displayName = nicknames.getDisplayNickname(player);
        return displayName == null || displayName.isBlank() ? player.getName() : displayName;
    }

    private boolean enabled(Player player) {
        if (!config.getBoolean("enabled", true)) {
            send(player, "disabled");
            return false;
        }
        return true;
    }

    private void sendRequest(Player requester, Player target, boolean teleportHere) {
        if (!enabled(requester)) {
            return;
        }

        if (requester.equals(target)) {
            send(requester, "self-request");
            return;
        }

        if (!requester.hasPermission("ssmp.tpa.use")) {
            send(requester, "no-permission");
            return;
        }

        if (teleportHere && !config.getBoolean("settings.allow-tpahere", true)) {
            send(requester, "disabled");
            return;
        }

        if (!teleportHere && !config.getBoolean("settings.allow-tpa", true)) {
            send(requester, "disabled");
            return;
        }

        if (!config.getBoolean("settings.allow-cross-world", true)
                && !requester.getWorld().equals(target.getWorld())) {
            send(requester, "cross-world-disabled");
            return;
        }

        if (incoming.containsKey(target.getUniqueId())) {
            send(requester, "target-busy");
            return;
        }

        if (outgoing.containsKey(requester.getUniqueId())) {
            cancelRequest(requester.getUniqueId(), true);
        }

        Request request = new Request(
                requester.getUniqueId(),
                target.getUniqueId(),
                teleportHere
        );

        incoming.put(target.getUniqueId(), request);
        outgoing.put(requester.getUniqueId(), request);

        int expirySeconds = Math.max(1, config.getInt("request.expiry", 60));
        request.expiryTask = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            removeRequest(request);
            Player onlineRequester = Bukkit.getPlayer(request.requester);
            if (onlineRequester != null) {
                send(onlineRequester, "request-expired");
            }
        }, expirySeconds * 20L);

        if (teleportHere) {
            send(requester, "here-request-sent", "%player%", displayName(target));
            send(target, "here-request-received", "%player%", displayName(requester));
        } else {
            send(requester, "request-sent", "%player%", displayName(target));
            send(target, "request-received", "%player%", displayName(requester));
        }
    }

    private void removeRequest(Request request) {
        if (request == null) {
            return;
        }

        if (request.expiryTask != null) {
            request.expiryTask.cancel();
            request.expiryTask = null;
        }

        incoming.remove(request.target, request);
        outgoing.remove(request.requester, request);
    }

    private void cancelRequest(UUID requesterId, boolean notify) {
        Request request = outgoing.get(requesterId);
        if (request == null) {
            return;
        }

        removeRequest(request);

        Player requester = Bukkit.getPlayer(requesterId);
        if (notify && requester != null) {
            send(requester, "request-cancelled");
        }
    }

    private void acceptRequest(Player target, String requestedPlayer) {
        Request request = incoming.get(target.getUniqueId());
        if (request == null) {
            send(target, "no-request");
            return;
        }

        if (requestedPlayer != null) {
            Player requesterMatch = resolvePlayer(requestedPlayer, target);
            if (requesterMatch == null || !request.requester.equals(requesterMatch.getUniqueId())) {
                send(target, "no-request");
                return;
            }
        }

        Player requester = Bukkit.getPlayer(request.requester);
        if (requester == null || !requester.isOnline()) {
            removeRequest(request);
            send(target, "target-disconnected");
            return;
        }

        removeRequest(request);

        Player teleportingPlayer = request.teleportHere ? target : requester;
        Player destinationPlayer = request.teleportHere ? requester : target;

        if (!config.getBoolean("settings.allow-cross-world", true)
                && !teleportingPlayer.getWorld().equals(destinationPlayer.getWorld())) {
            send(target, "cross-world-disabled");
            return;
        }

        int delay = Math.max(0, config.getInt("teleport.delay", 3));
        startTeleport(teleportingPlayer, destinationPlayer.getLocation());

        send(requester, "request-accepted", "%seconds%", String.valueOf(delay));
        if (!request.teleportHere) {
            send(target, "request-accepted", "%seconds%", String.valueOf(delay));
        }
    }

    private void denyRequest(Player target, String requestedPlayer) {
        Request request = incoming.get(target.getUniqueId());
        if (request == null) {
            send(target, "no-request");
            return;
        }

        if (requestedPlayer != null) {
            Player requesterMatch = resolvePlayer(requestedPlayer, target);
            if (requesterMatch == null || !request.requester.equals(requesterMatch.getUniqueId())) {
                send(target, "no-request");
                return;
            }
        }

        removeRequest(request);

        Player requester = Bukkit.getPlayer(request.requester);
        if (requester != null) {
            send(requester, "request-denied");
        }
        send(target, "request-denied");
    }

    private void startTeleport(Player player, Location destination) {
        cancelTeleport(player.getUniqueId(), false);

        int delay = Math.max(0, config.getInt("teleport.delay", 3));
        Teleport teleport = new Teleport(player, destination, delay);
        teleports.put(player.getUniqueId(), teleport);

        if (delay == 0) {
            finishTeleport(teleport);
            return;
        }

        send(player, "teleport-countdown", "%seconds%", String.valueOf(delay));
        teleport.task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!player.isOnline()) {
                cancelTeleport(player.getUniqueId(), false);
                return;
            }

            teleport.seconds--;
            if (teleport.seconds <= 0) {
                finishTeleport(teleport);
            } else {
                send(player, "teleport-countdown", "%seconds%", String.valueOf(teleport.seconds));
            }
        }, 20L, 20L);
    }

    private void finishTeleport(Teleport teleport) {
        Player player = Bukkit.getPlayer(teleport.player);
        if (player == null || !player.isOnline()) {
            cancelTeleport(teleport.player, false);
            return;
        }

        if (teleport.task != null) {
            teleport.task.cancel();
            teleport.task = null;
        }

        teleports.remove(teleport.player, teleport);
        player.teleport(teleport.destination);
        send(player, "teleport-success");
    }

    private void cancelTeleport(UUID playerId, boolean notify) {
        Teleport teleport = teleports.remove(playerId);
        if (teleport == null) {
            return;
        }

        if (teleport.task != null) {
            teleport.task.cancel();
            teleport.task = null;
        }

        Player player = Bukkit.getPlayer(playerId);
        if (notify && player != null) {
            send(player, "teleport-cancelled");
        }
    }

    @EventHandler
    public void onMove(PlayerMoveEvent event) {
        if (!config.getBoolean("teleport.cancel-on-move", true)) {
            return;
        }

        Teleport teleport = teleports.get(event.getPlayer().getUniqueId());
        Location to = event.getTo();
        if (teleport == null || to == null) {
            return;
        }

        Location from = event.getFrom();
        if (from.getWorld() != to.getWorld()
                || from.getBlockX() != to.getBlockX()
                || from.getBlockY() != to.getBlockY()
                || from.getBlockZ() != to.getBlockZ()) {
            cancelTeleport(event.getPlayer().getUniqueId(), true);
        }
    }

    @EventHandler
    public void onDamage(EntityDamageEvent event) {
        if (!config.getBoolean("teleport.cancel-on-damage", true)) {
            return;
        }
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }

        cancelTeleport(player.getUniqueId(), true);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();

        // Always clear scheduled tasks and in-memory state when a player leaves.
        cancelTeleport(uuid, false);
        cancelRequest(uuid, false);

        Request request = incoming.get(uuid);
        if (request != null) {
            removeRequest(request);
            Player requester = Bukkit.getPlayer(request.requester);
            if (requester != null) {
                send(requester, "target-disconnected");
            }
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatColor.RED + "Only players can use this command.");
            return true;
        }

        if (!enabled(player)) {
            return true;
        }

        String name = command.getName().toLowerCase();
        switch (name) {
            case "tpa", "tpahere" -> {
                if (args.length == 0) {
                    send(player, "usage", "%command%", name);
                    return true;
                }

                String targetInput = String.join(" ", args).trim();
                Player target = resolvePlayer(targetInput, player);
                if (target == null) {
                    send(player, hasAmbiguousNickname(targetInput)
                            ? "ambiguous-player"
                            : "player-not-found");
                    return true;
                }

                sendRequest(player, target, name.equals("tpahere"));
            }
            case "tpaccept" -> acceptRequest(player, args.length == 0 ? null : String.join(" ", args));
            case "tpdeny" -> denyRequest(player, args.length == 0 ? null : String.join(" ", args));
            case "tpcancel" -> cancelRequest(player.getUniqueId(), true);
            default -> {
                // The adapter should only route the commands registered for this system.
                return false;
            }
        }

        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player player)) {
            return Collections.emptyList();
        }

        String name = command.getName().toLowerCase();
        if (name.equals("tpa") || name.equals("tpahere")) {
            if (args.length != 1) {
                return Collections.emptyList();
            }

            String input = args[0].toLowerCase();
            Set<String> suggestions = new LinkedHashSet<>();
            for (Player online : Bukkit.getOnlinePlayers()) {
                if (online.equals(player)) {
                    continue;
                }

                if (online.getName().toLowerCase().startsWith(input)) {
                    suggestions.add(online.getName());
                }

                String nickname = nicknames == null ? null : nicknames.getNickname(online);
                if (nickname != null && nickname.toLowerCase().startsWith(input)) {
                    suggestions.add(nickname);
                }
            }
            return new ArrayList<>(suggestions);
        }

        if (name.equals("tpaccept") || name.equals("tpdeny")) {
            Request request = incoming.get(player.getUniqueId());
            if (request == null) {
                return Collections.emptyList();
            }

            Player requester = Bukkit.getPlayer(request.requester);
            if (requester == null) {
                return Collections.emptyList();
            }

            List<String> suggestions = new ArrayList<>();
            suggestions.add(requester.getName());

            String nickname = nicknames == null ? null : nicknames.getNickname(requester);
            if (nickname != null && !nickname.isBlank()) {
                suggestions.add(nickname);
            }

            String input = args.length == 0 ? "" : args[args.length - 1].toLowerCase();
            return suggestions.stream()
                    .filter(value -> value.toLowerCase().startsWith(input))
                    .distinct()
                    .toList();
        }

        return Collections.emptyList();
    }

    public void shutdown() {
        for (Request request : new ArrayList<>(incoming.values())) {
            removeRequest(request);
        }

        for (UUID uuid : new ArrayList<>(teleports.keySet())) {
            cancelTeleport(uuid, false);
        }

        incoming.clear();
        outgoing.clear();
        teleports.clear();
    }

    public void reload() {
        loadConfig();
    }
}
