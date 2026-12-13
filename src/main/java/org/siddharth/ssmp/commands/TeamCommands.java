
package org.siddharth.ssmp.commands;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;

public final class TeamCommands implements CommandExecutor, TabCompleter, Listener {

    private static final long INVITE_DURATION = 5 * 60 * 1000L;

    private final JavaPlugin plugin;
    private final File file;
    private final YamlConfiguration data;
    private final Set<UUID> teamChat = new HashSet<>();

    public TeamCommands(JavaPlugin plugin) {
        this.plugin = plugin;

        if (!plugin.getDataFolder().exists()) {
            plugin.getDataFolder().mkdirs();
        }

        this.file = new File(plugin.getDataFolder(), "teams.yml");
        this.data = YamlConfiguration.loadConfiguration(file);

        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    private void save() {
        try {
            data.save(file);
        } catch (IOException exception) {
            plugin.getLogger().severe("Could not save teams.yml: " + exception.getMessage());
        }
    }

    private String path(String team) {
        return "teams." + team.toLowerCase(Locale.ROOT);
    }

    private String getTeam(UUID player) {
        for (String team : data.getConfigurationSection("teams") == null
                ? Collections.<String>emptySet()
                : data.getConfigurationSection("teams").getKeys(false)) {

            if (data.getStringList(path(team) + ".members").contains(player.toString())) {
                return team;
            }
        }

        return null;
    }

    private boolean isMember(String team, UUID player) {
        return data.getStringList(path(team) + ".members")
                .contains(player.toString());
    }

    private boolean isOwner(String team, UUID player) {
        return player.toString().equals(
                data.getString(path(team) + ".owner"));
    }

    private boolean isModerator(String team, UUID player) {
        return isOwner(team, player)
                || data.getStringList(path(team) + ".moderators")
                .contains(player.toString());
    }

    private boolean hasTeam(Player player) {
        return getTeam(player.getUniqueId()) != null;
    }

    private void message(CommandSender sender, String message) {
        sender.sendMessage("§8[§bSSMP Teams§8] §7" + message);
    }

    private void usage(Player player, String usage) {
        message(player, "Usage: /team " + usage);
    }

    private boolean permission(Player player, String permission) {
        if (player.hasPermission("ssmp.team." + permission)) {
            return true;
        }

        message(player, "You don't have permission to do that.");
        return false;
    }

    private boolean requireTeam(Player player) {
        if (hasTeam(player)) return true;

        message(player, "You are not in a team.");
        return false;
    }

    private boolean requireModerator(Player player, String team) {
        if (isModerator(team, player.getUniqueId())) return true;

        message(player, "Only the team owner or a moderator can do that.");
        return false;
    }

    private boolean requireOwner(Player player, String team) {
        if (isOwner(team, player.getUniqueId())) return true;

        message(player, "Only the team owner can do that.");
        return false;
    }

    private boolean validName(String name) {
        return name.matches("[a-zA-Z0-9_]{3,16}");
    }

    private boolean validTeam(String team) {
        return data.contains(path(team));
    }

    private void create(Player player, String[] args) {
        if (!permission(player, "create")) return;

        if (args.length != 2) {
            usage(player, "create <name>");
            return;
        }

        String name = args[1];
        String key = name.toLowerCase(Locale.ROOT);

        if (!validName(name)) {
            message(player, "Team names must be 3-16 characters and contain only letters, numbers or underscores.");
            return;
        }

        if (hasTeam(player)) {
            message(player, "You already belong to a team.");
            return;
        }

        if (validTeam(key)) {
            message(player, "That team already exists.");
            return;
        }

        String base = path(key);

        data.set(base + ".name", name);
        data.set(base + ".owner", player.getUniqueId().toString());
        data.set(base + ".members", List.of(player.getUniqueId().toString()));
        data.set(base + ".moderators", new ArrayList<String>());
        data.set(base + ".allies", new ArrayList<String>());

        save();
        message(player, "Created team §b" + name + "§7.");
    }

    private void disband(Player player, String[] args) {
        if (!permission(player, "disband")) return;

        if (args.length != 1) {
            usage(player, "disband");
            return;
        }

        if (!requireTeam(player)) return;

        String team = getTeam(player.getUniqueId());

        if (!requireOwner(player, team)) return;

        data.set(path(team), null);
        save();
        teamChat.remove(player.getUniqueId());

        message(player, "Your team has been disbanded.");
    }

    private void list(Player player, String[] args) {
        if (!permission(player, "list")) return;

        if (args.length != 1) {
            usage(player, "list");
            return;
        }

        if (data.getConfigurationSection("teams") == null
                || data.getConfigurationSection("teams").getKeys(false).isEmpty()) {
            message(player, "There are no teams.");
            return;
        }

        message(player, "Teams:");

        for (String team : data.getConfigurationSection("teams").getKeys(false)) {
            String name = data.getString(path(team) + ".name", team);
            int members = data.getStringList(path(team) + ".members").size();

            message(player, "§b" + name + " §8- §7" + members + " members");
        }
    }

    private void info(Player player, String[] args) {
        if (!permission(player, "info")) return;

        if (args.length > 2) {
            usage(player, "info [team]");
            return;
        }

        String team = args.length == 2
                ? args[1].toLowerCase(Locale.ROOT)
                : getTeam(player.getUniqueId());

        if (team == null || !validTeam(team)) {
            message(player, "Team not found.");
            return;
        }

        String base = path(team);
        String owner = data.getString(base + ".owner");
        int members = data.getStringList(base + ".members").size();
        int allies = data.getStringList(base + ".allies").size();

        OfflinePlayer ownerPlayer = Bukkit.getOfflinePlayer(UUID.fromString(owner));

        message(player, "§bTeam: §f" + data.getString(base + ".name"));
        message(player, "§bOwner: §f" + ownerPlayer.getName());
        message(player, "§bMembers: §f" + members);
        message(player, "§bAllies: §f" + allies);

        for (String member : data.getStringList(base + ".members")) {
            UUID uuid = UUID.fromString(member);
            OfflinePlayer offline = Bukkit.getOfflinePlayer(uuid);

            String role = member.equals(owner)
                    ? "Owner"
                    : data.getStringList(base + ".moderators").contains(member)
                    ? "Moderator"
                    : "Member";

            message(player, "§7- " + offline.getName() + " §8(" + role + "§8)");
        }
    }

    private void invite(Player player, String[] args) {
        if (!permission(player, "invite")) return;

        if (args.length != 2) {
            usage(player, "invite <player>");
            return;
        }

        if (!requireTeam(player)) return;

        String team = getTeam(player.getUniqueId());

        if (!requireModerator(player, team)) return;

        Player target = Bukkit.getPlayerExact(args[1]);

        if (target == null) {
            message(player, "That player is not online.");
            return;
        }

        if (hasTeam(target)) {
            message(player, "That player already belongs to a team.");
            return;
        }

        String invitePath = "invitations." + target.getUniqueId() + "." + team;

        data.set(invitePath, System.currentTimeMillis() + INVITE_DURATION);
        save();

        message(player, "Invited §b" + target.getName() + "§7.");
        message(target, "You have been invited to §b"
                + data.getString(path(team) + ".name") + "§7. Use §f/team accept§7.");
    }

    private void accept(Player player, String[] args) {
        if (!permission(player, "accept")) return;

        if (args.length != 1) {
            usage(player, "accept");
            return;
        }

        if (hasTeam(player)) {
            message(player, "You already belong to a team.");
            return;
        }

        String invitePath = "invitations." + player.getUniqueId();

        if (!data.contains(invitePath)) {
            message(player, "You have no pending invitations.");
            return;
        }

        List<String> invitations = new ArrayList<>(
                Objects.requireNonNull(data.getConfigurationSection(invitePath))
                        .getKeys(false));

        invitations.removeIf(team ->
                !validTeam(team)
                        || data.getLong(invitePath + "." + team) < System.currentTimeMillis());

        if (invitations.isEmpty()) {
            data.set(invitePath, null);
            save();
            message(player, "Your invitations have expired.");
            return;
        }

        if (invitations.size() > 1) {
            message(player, "You have multiple invitations. Ask for a new invitation after declining the others.");
            return;
        }

        String team = invitations.getFirst();

        List<String> members = new ArrayList<>(
                data.getStringList(path(team) + ".members"));

        members.add(player.getUniqueId().toString());

        data.set(path(team) + ".members", members);
        data.set(invitePath, null);
        save();

        message(player, "You joined §b" + data.getString(path(team) + ".name") + "§7.");
    }

    private void deny(Player player, String[] args) {
        if (!permission(player, "deny")) return;

        if (args.length != 1) {
            usage(player, "deny");
            return;
        }

        String invitePath = "invitations." + player.getUniqueId();

        if (!data.contains(invitePath)) {
            message(player, "You have no pending invitations.");
            return;
        }

        data.set(invitePath, null);
        save();

        message(player, "All pending team invitations declined.");
    }

    private void leave(Player player, String[] args) {
        if (!permission(player, "leave")) return;

        if (args.length != 1) {
            usage(player, "leave");
            return;
        }

        if (!requireTeam(player)) return;

        String team = getTeam(player.getUniqueId());

        if (isOwner(team, player.getUniqueId())) {
            message(player, "Transfer ownership or disband your team before leaving.");
            return;
        }

        removeMember(team, player.getUniqueId());
        teamChat.remove(player.getUniqueId());

        message(player, "You left your team.");
    }

    private void kick(Player player, String[] args) {
        if (!permission(player, "kick")) return;

        if (args.length != 2) {
            usage(player, "kick <player>");
            return;
        }

        if (!requireTeam(player)) return;

        String team = getTeam(player.getUniqueId());

        if (!requireModerator(player, team)) return;

        OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
        UUID uuid = target.getUniqueId();

        if (!isMember(team, uuid)) {
            message(player, "That player is not in your team.");
            return;
        }

        if (isOwner(team, uuid)) {
            message(player, "You cannot kick the team owner.");
            return;
        }

        if (!isOwner(team, player.getUniqueId())
                && data.getStringList(path(team) + ".moderators").contains(uuid.toString())) {
            message(player, "Moderators cannot kick other moderators.");
            return;
        }

        removeMember(team, uuid);
        teamChat.remove(uuid);

        message(player, "Removed " + target.getName() + " from your team.");

        if (target.isOnline()) {
            target.getPlayer().sendMessage("§cYou were removed from your team.");
        }
    }

    private void promote(Player player, String[] args) {
        if (!permission(player, "promote")) return;

        if (args.length != 2) {
            usage(player, "promote <player>");
            return;
        }

        if (!requireTeam(player)) return;

        String team = getTeam(player.getUniqueId());

        if (!requireOwner(player, team)) return;

        OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
        UUID uuid = target.getUniqueId();

        if (!isMember(team, uuid) || isOwner(team, uuid)) {
            message(player, "That player cannot be promoted.");
            return;
        }

        List<String> moderators = new ArrayList<>(
                data.getStringList(path(team) + ".moderators"));

        if (moderators.contains(uuid.toString())) {
            message(player, "That player is already a moderator.");
            return;
        }

        moderators.add(uuid.toString());
        data.set(path(team) + ".moderators", moderators);
        save();

        message(player, "Promoted " + target.getName() + " to moderator.");
    }

    private void demote(Player player, String[] args) {
        if (!permission(player, "demote")) return;

        if (args.length != 2) {
            usage(player, "demote <player>");
            return;
        }

        if (!requireTeam(player)) return;

        String team = getTeam(player.getUniqueId());

        if (!requireOwner(player, team)) return;

        OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
        List<String> moderators = new ArrayList<>(
                data.getStringList(path(team) + ".moderators"));

        if (!moderators.remove(target.getUniqueId().toString())) {
            message(player, "That player is not a moderator.");
            return;
        }

        data.set(path(team) + ".moderators", moderators);
        save();

        message(player, "Demoted " + target.getName() + " to member.");
    }

    private void transfer(Player player, String[] args) {
        if (!permission(player, "transfer")) return;

        if (args.length != 2) {
            usage(player, "transfer <player>");
            return;
        }

        if (!requireTeam(player)) return;

        String team = getTeam(player.getUniqueId());

        if (!requireOwner(player, team)) return;

        OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);

        if (!isMember(team, target.getUniqueId())) {
            message(player, "That player is not in your team.");
            return;
        }

        String oldOwner = player.getUniqueId().toString();
        String newOwner = target.getUniqueId().toString();

        data.set(path(team) + ".owner", newOwner);

        List<String> moderators = new ArrayList<>(
                data.getStringList(path(team) + ".moderators"));

        moderators.remove(newOwner);
        moderators.add(oldOwner);

        data.set(path(team) + ".moderators", moderators);
        save();

        message(player, "Team ownership transferred to " + target.getName() + ".");
    }

    private void rename(Player player, String[] args) {
        if (!permission(player, "rename")) return;

        if (args.length != 2) {
            usage(player, "rename <name>");
            return;
        }

        if (!requireTeam(player)) return;

        String team = getTeam(player.getUniqueId());

        if (!requireOwner(player, team)) return;

        String name = args[1];

        if (!validName(name)) {
            message(player, "Team names must be 3-16 characters and contain only letters, numbers or underscores.");
            return;
        }

        String newKey = name.toLowerCase(Locale.ROOT);

        if (!newKey.equals(team) && validTeam(newKey)) {
            message(player, "That team name is already taken.");
            return;
        }

        if (!newKey.equals(team)) {
            data.set(path(newKey), data.getConfigurationSection(path(team)).getValues(true));
            data.set(path(team), null);

            String oldKey = team;

            for (String other : data.getConfigurationSection("teams").getKeys(false)) {
                List<String> allies = new ArrayList<>(data.getStringList(path(other) + ".allies"));

                if (allies.remove(oldKey)) {
                    allies.add(newKey);
                    data.set(path(other) + ".allies", allies);
                }
            }

            for (String invitee : data.getConfigurationSection("invitations") == null
                    ? Collections.<String>emptySet()
                    : data.getConfigurationSection("invitations").getKeys(false)) {
                String oldInvite = "invitations." + invitee + "." + oldKey;

                if (data.contains(oldInvite)) {
                    data.set("invitations." + invitee + "." + newKey,
                            data.getLong(oldInvite));
                    data.set(oldInvite, null);
                }
            }

            team = newKey;
        }

        data.set(path(team) + ".name", name);
        save();

        message(player, "Team renamed to §b" + name + "§7.");
    }

    private void chat(Player player, String[] args) {
        if (!permission(player, "chat")) return;

        if (args.length != 1) {
            usage(player, "chat");
            return;
        }

        if (!requireTeam(player)) return;

        if (teamChat.remove(player.getUniqueId())) {
            message(player, "Team chat disabled.");
        } else {
            teamChat.add(player.getUniqueId());
            message(player, "Team chat enabled. Your messages will only be visible to your team.");
        }
    }

    private void ally(Player player, String[] args, boolean remove) {
        if (!permission(player, remove ? "unally" : "ally")) return;

        if (args.length != 2) {
            usage(player, (remove ? "unally" : "ally") + " <team>");
            return;
        }

        if (!requireTeam(player)) return;

        String team = getTeam(player.getUniqueId());
        String target = args[1].toLowerCase(Locale.ROOT);

        if (!requireModerator(player, team)) return;

        if (!validTeam(target) || team.equals(target)) {
            message(player, "Invalid target team.");
            return;
        }

        List<String> allies = new ArrayList<>(
                data.getStringList(path(team) + ".allies"));

        List<String> targetAllies = new ArrayList<>(
                data.getStringList(path(target) + ".allies"));

        if (remove) {
            if (!allies.remove(target) || !targetAllies.remove(team)) {
                message(player, "These teams are not allied.");
                return;
            }

            message(player, "Alliance removed.");
        } else {
            if (allies.contains(target)) {
                message(player, "These teams are already allied.");
                return;
            }

            allies.add(target);
            targetAllies.add(team);

            message(player, "Alliance established with §b"
                    + data.getString(path(target) + ".name") + "§7.");
        }

        data.set(path(team) + ".allies", allies);
        data.set(path(target) + ".allies", targetAllies);
        save();
    }

    private void removeMember(String team, UUID uuid) {
        List<String> members = new ArrayList<>(
                data.getStringList(path(team) + ".members"));

        List<String> moderators = new ArrayList<>(
                data.getStringList(path(team) + ".moderators"));

        members.remove(uuid.toString());
        moderators.remove(uuid.toString());

        data.set(path(team) + ".members", members);
        data.set(path(team) + ".moderators", moderators);

        save();
    }

    @EventHandler
    public void onTeamChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();

        if (!teamChat.contains(player.getUniqueId())) return;

        String team = getTeam(player.getUniqueId());

        if (team == null) {
            teamChat.remove(player.getUniqueId());
            return;
        }

        event.setCancelled(true);

        String teamName = data.getString(path(team) + ".name", team);
        String message = event.getMessage();

        Bukkit.getScheduler().runTask(plugin, () -> {
            for (String member : data.getStringList(path(team) + ".members")) {
                Player target = Bukkit.getPlayer(UUID.fromString(member));

                if (target != null) {
                    target.sendMessage("§8[§bTeam: " + teamName
                            + "§8] §f" + player.getName() + "§7: " + message);
                }
            }
        });
    }

    @Override
    public boolean onCommand(
            CommandSender sender,
            Command command,
            String label,
            String[] args
    ) {
        if (!(sender instanceof Player player)) {
            message(sender, "This command can only be used by players.");
            return true;
        }

        if (!permission(player, "use")) return true;

        if (args.length == 0) {
            String team = getTeam(player.getUniqueId());

            if (team == null) {
                message(player, "You are not in a team. Use §f/team create <name>§7.");
            } else {
                info(player, new String[]{"info", team});
            }

            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "create" -> create(player, args);
            case "disband" -> disband(player, args);
            case "list" -> list(player, args);
            case "info" -> info(player, args);
            case "invite" -> invite(player, args);
            case "accept" -> accept(player, args);
            case "deny" -> deny(player, args);
            case "leave" -> leave(player, args);
            case "kick" -> kick(player, args);
            case "promote" -> promote(player, args);
            case "demote" -> demote(player, args);
            case "transfer" -> transfer(player, args);
            case "rename" -> rename(player, args);
            case "chat" -> chat(player, args);
            case "ally" -> ally(player, args, false);
            case "unally" -> ally(player, args, true);
            default -> message(player, "Unknown subcommand. Use §f/team§7 for information.");
        }

        return true;
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender,
            Command command,
            String alias,
            String[] args
    ) {
        if (!(sender instanceof Player player)
                || !player.hasPermission("ssmp.team.use")) {
            return List.of();
        }

        if (args.length == 1) {
            return Arrays.asList(
                            "create", "disband", "list", "info",
                            "invite", "accept", "deny", "leave",
                            "kick", "promote", "demote", "transfer",
                            "rename", "chat", "ally", "unally"
                    ).stream()
                    .filter(value -> value.startsWith(args[0].toLowerCase(Locale.ROOT)))
                    .toList();
        }

        if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);

            if (List.of("invite", "kick", "promote", "demote", "transfer")
                    .contains(sub)) {
                return Bukkit.getOnlinePlayers().stream()
                        .map(Player::getName)
                        .filter(name -> name.toLowerCase(Locale.ROOT)
                                .startsWith(args[1].toLowerCase(Locale.ROOT)))
                        .collect(Collectors.toList());
            }

            if (List.of("info", "ally", "unally").contains(sub)) {
                if (data.getConfigurationSection("teams") == null) {
                    return List.of();
                }

                return data.getConfigurationSection("teams").getKeys(false).stream()
                        .map(team -> data.getString(path(team) + ".name", team))
                        .filter(name -> name.toLowerCase(Locale.ROOT)
                                .startsWith(args[1].toLowerCase(Locale.ROOT)))
                        .toList();
            }
        }

        return List.of();
    }
}
