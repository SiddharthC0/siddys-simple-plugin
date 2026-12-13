
package org.siddharth.ssmp.commands;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.Statistic;
import org.bukkit.WeatherType;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.text.SimpleDateFormat;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.HashSet;
import java.util.stream.Collectors;

public final class PlayerUtilitiesCommands implements CommandExecutor, TabCompleter {

    private final Set<String> afkPlayers = new HashSet<>();
    private final long startTime = System.currentTimeMillis();

    private static final List<String> COMMANDS = List.of(
            "ping", "pingall", "playtime", "playtimetop",
            "seen", "firstjoin", "lastonline", "online",
            "onlinecount", "playerlist", "whois", "getuuid",
            "coords", "location", "biome", "worldinfo",
            "worldlist", "height", "depth", "direction",
            "compass", "distance", "healthinfo", "foodinfo",
            "saturation", "exhaustion", "airinfo", "expinfo",
            "levelinfo", "walkspeed", "flyspeed", "speedreset",
            "ptime", "pweather", "resetptime", "resetpweather",
            "hat", "afk", "serveruptime", "tps",
            "memory", "entitycount", "chunkinfo", "blockinfo",
            "targetblock", "lightlevel", "worldtime", "worldweather",
            "gamemodeinfo", "helditem", "armorinfo", "maxhealthinfo",
            "highestblock", "spawninfo", "pingtop"
    );

    @Override
    public boolean onCommand(
            CommandSender sender,
            Command command,
            String label,
            String[] args
    ) {
        String name = command.getName().toLowerCase(Locale.ROOT);

        if (!COMMANDS.contains(name)) {
            return false;
        }

        if (!sender.hasPermission("ssmp.player." + name)) {
            sender.sendMessage(ChatColor.RED + "You don't have permission to use this command.");
            return true;
        }

        Player player = sender instanceof Player p ? p : null;

        switch (name) {
            case "ping" -> {
                Player target = getTarget(sender, args);
                if (target == null) return true;
                sender.sendMessage(ChatColor.GREEN + target.getName()
                        + "'s ping: " + ChatColor.YELLOW + target.getPing() + "ms");
            }

            case "pingall" -> {
                for (Player online : Bukkit.getOnlinePlayers()) {
                    sender.sendMessage(ChatColor.YELLOW + online.getName()
                            + ": " + online.getPing() + "ms");
                }
            }

            case "playtime" -> {
                OfflinePlayer target = getOfflineTarget(sender, args);
                if (target == null) return true;
                sender.sendMessage(ChatColor.GREEN + target.getName()
                        + "'s playtime: " + ChatColor.YELLOW
                        + formatTicks(target.getStatistic(Statistic.PLAY_ONE_MINUTE)));
            }

            case "playtimetop" -> Bukkit.getOnlinePlayers().stream()
                    .sorted(Comparator.comparingInt(
                            (Player p) -> p.getStatistic(Statistic.PLAY_ONE_MINUTE)
                    ).reversed())
                    .limit(10)
                    .forEach(p -> sender.sendMessage(
                            ChatColor.YELLOW + p.getName() + ": "
                                    + formatTicks(p.getStatistic(Statistic.PLAY_ONE_MINUTE))
                    ));

            case "seen", "lastonline", "firstjoin" -> {
                if (args.length < 1) {
                    sender.sendMessage(ChatColor.RED + "Usage: /" + name + " <player>");
                    return true;
                }

                OfflinePlayer target = Bukkit.getOfflinePlayer(args[0]);

                if (!target.hasPlayedBefore() && !target.isOnline()) {
                    sender.sendMessage(ChatColor.RED + "That player has never joined this server.");
                    return true;
                }

                long timestamp = name.equals("firstjoin")
                        ? target.getFirstPlayed()
                        : target.getLastPlayed();

                sender.sendMessage(ChatColor.GREEN + target.getName()
                        + (name.equals("firstjoin") ? " first joined: " : " was last seen: ")
                        + ChatColor.YELLOW + formatDate(timestamp));
            }

            case "online" -> {
                sender.sendMessage(ChatColor.GREEN + "Online players: "
                        + ChatColor.YELLOW + Bukkit.getOnlinePlayers().size());
            }

            case "onlinecount" -> sender.sendMessage(
                    ChatColor.GREEN + "There are "
                            + ChatColor.YELLOW + Bukkit.getOnlinePlayers().size()
                            + ChatColor.GREEN + " players online."
            );

            case "playerlist" -> {
                String players = Bukkit.getOnlinePlayers().stream()
                        .map(Player::getName)
                        .collect(Collectors.joining(", "));

                sender.sendMessage(ChatColor.GREEN + "Online players: "
                        + ChatColor.YELLOW + (players.isEmpty() ? "None" : players));
            }

            case "whois" -> {
                Player target = getTarget(sender, args);
                if (target == null) return true;

                sender.sendMessage(ChatColor.GOLD + "Player information: " + target.getName());
                sender.sendMessage(ChatColor.GRAY + "UUID: " + target.getUniqueId());
                sender.sendMessage(ChatColor.GRAY + "World: " + target.getWorld().getName());
                sender.sendMessage(ChatColor.GRAY + "Gamemode: " + target.getGameMode());
                sender.sendMessage(ChatColor.GRAY + "Health: " + target.getHealth());
                sender.sendMessage(ChatColor.GRAY + "Ping: " + target.getPing() + "ms");
            }

            case "getuuid" -> {
                OfflinePlayer target = getOfflineTarget(sender, args);
                if (target == null) return true;
                sender.sendMessage(ChatColor.GREEN + target.getName()
                        + "'s UUID: " + ChatColor.YELLOW + target.getUniqueId());
            }

            case "coords", "location" -> {
                Player target = getTarget(sender, args);
                if (target == null) return true;

                Location loc = target.getLocation();

                sender.sendMessage(ChatColor.GOLD + target.getName() + "'s location:");
                sender.sendMessage(ChatColor.YELLOW
                        + "X: " + loc.getBlockX()
                        + " Y: " + loc.getBlockY()
                        + " Z: " + loc.getBlockZ());
                sender.sendMessage(ChatColor.GRAY + "World: " + loc.getWorld().getName());
            }

            case "biome" -> {
                if (!requirePlayer(sender)) return true;
                sender.sendMessage(ChatColor.GREEN + "Biome: "
                        + ChatColor.YELLOW + player.getLocation().getBlock().getBiome().getKey().getKey());
            }

            case "worldinfo" -> {
                if (!requirePlayer(sender)) return true;
                World world = player.getWorld();

                sender.sendMessage(ChatColor.GOLD + "World: " + world.getName());
                sender.sendMessage(ChatColor.GRAY + "Environment: " + world.getEnvironment());
                sender.sendMessage(ChatColor.GRAY + "Time: " + world.getTime());
                sender.sendMessage(ChatColor.GRAY + "Storm: " + world.hasStorm());
                sender.sendMessage(ChatColor.GRAY + "Thundering: " + world.isThundering());
                sender.sendMessage(ChatColor.GRAY + "Loaded chunks: "
                        + world.getLoadedChunks().length);
                sender.sendMessage(ChatColor.GRAY + "Entities: " + world.getEntities().size());
            }

            case "worldlist" -> Bukkit.getWorlds().forEach(world ->
                    sender.sendMessage(ChatColor.YELLOW + world.getName()
                            + ChatColor.GRAY + " (" + world.getEnvironment() + ")")
            );

            case "height" -> {
                if (!requirePlayer(sender)) return true;
                sender.sendMessage(ChatColor.GREEN + "Your height: "
                        + ChatColor.YELLOW + player.getLocation().getBlockY());
            }

            case "depth" -> {
                if (!requirePlayer(sender)) return true;
                sender.sendMessage(ChatColor.GREEN + "Your depth: "
                        + ChatColor.YELLOW + player.getLocation().getBlockY());
            }

            case "direction" -> {
                if (!requirePlayer(sender)) return true;
                sender.sendMessage(ChatColor.GREEN + "You are facing: "
                        + ChatColor.YELLOW + player.getFacing().name());
            }

            case "compass" -> {
                if (!requirePlayer(sender)) return true;
                Location target = player.getCompassTarget();

                sender.sendMessage(ChatColor.GREEN + "Facing: "
                        + ChatColor.YELLOW + player.getFacing().name());

                sender.sendMessage(ChatColor.GRAY + "Compass target: "
                        + target.getBlockX() + ", "
                        + target.getBlockY() + ", "
                        + target.getBlockZ());
            }

            case "distance" -> {
                if (!requirePlayer(sender)) return true;

                Player target = getTarget(sender, args);
                if (target == null) return true;

                if (!player.getWorld().equals(target.getWorld())) {
                    sender.sendMessage(ChatColor.RED + "Both players must be in the same world.");
                    return true;
                }

                sender.sendMessage(ChatColor.GREEN + "Distance to "
                        + target.getName() + ": " + ChatColor.YELLOW
                        + String.format("%.2f", player.getLocation().distance(target.getLocation()))
                        + " blocks");
            }

            case "healthinfo" -> {
                Player target = getTarget(sender, args);
                if (target == null) return true;

                sender.sendMessage(ChatColor.GREEN + target.getName()
                        + "'s health: " + ChatColor.YELLOW
                        + target.getHealth() + " / "
                        + target.getAttribute(Attribute.MAX_HEALTH).getValue());
            }

            case "foodinfo" -> {
                if (!requirePlayer(sender)) return true;
                sender.sendMessage(ChatColor.GREEN + "Food level: "
                        + ChatColor.YELLOW + player.getFoodLevel() + "/20");
            }

            case "saturation" -> {
                if (!requirePlayer(sender)) return true;
                sender.sendMessage(ChatColor.GREEN + "Saturation: "
                        + ChatColor.YELLOW + player.getSaturation());
            }

            case "exhaustion" -> {
                if (!requirePlayer(sender)) return true;
                sender.sendMessage(ChatColor.GREEN + "Exhaustion: "
                        + ChatColor.YELLOW + player.getExhaustion());
            }

            case "airinfo" -> {
                if (!requirePlayer(sender)) return true;
                sender.sendMessage(ChatColor.GREEN + "Remaining air: "
                        + ChatColor.YELLOW + player.getRemainingAir()
                        + "/" + player.getMaximumAir());
            }

            case "expinfo" -> {
                if (!requirePlayer(sender)) return true;
                sender.sendMessage(ChatColor.GREEN + "Experience: "
                        + ChatColor.YELLOW + player.getTotalExperience()
                        + ChatColor.GRAY + " | Progress: " + player.getExp());
            }

            case "levelinfo" -> {
                if (!requirePlayer(sender)) return true;
                sender.sendMessage(ChatColor.GREEN + "Level: "
                        + ChatColor.YELLOW + player.getLevel()
                        + ChatColor.GRAY + " | XP to next level: "
                        + player.getExpToLevel());
            }

            case "walkspeed", "flyspeed" -> {
                if (!requirePlayer(sender)) return true;

                if (args.length < 1) {
                    sender.sendMessage(ChatColor.RED + "Usage: /" + name + " <0.0-1.0>");
                    return true;
                }

                try {
                    float speed = Float.parseFloat(args[0]);

                    if (speed < 0 || speed > 1) {
                        sender.sendMessage(ChatColor.RED + "Speed must be between 0 and 1.");
                        return true;
                    }

                    if (name.equals("walkspeed")) {
                        player.setWalkSpeed(speed);
                    } else {
                        player.setFlySpeed(speed);
                    }

                    sender.sendMessage(ChatColor.GREEN + "Your "
                            + (name.equals("walkspeed") ? "walk" : "fly")
                            + " speed is now " + speed + ".");
                } catch (NumberFormatException exception) {
                    sender.sendMessage(ChatColor.RED + "Enter a valid number.");
                }
            }

            case "speedreset" -> {
                if (!requirePlayer(sender)) return true;
                player.setWalkSpeed(0.2F);
                player.setFlySpeed(0.1F);
                sender.sendMessage(ChatColor.GREEN + "Your movement speeds have been reset.");
            }

            case "ptime" -> {
                if (!requirePlayer(sender)) return true;

                if (args.length < 1) {
                    sender.sendMessage(ChatColor.RED + "Usage: /ptime <ticks>");
                    return true;
                }

                try {
                    long time = Long.parseLong(args[0]);
                    player.setPlayerTime(time, false);
                    sender.sendMessage(ChatColor.GREEN + "Your personal time has been changed.");
                } catch (NumberFormatException exception) {
                    sender.sendMessage(ChatColor.RED + "Enter a valid tick value.");
                }
            }

            case "pweather" -> {
                if (!requirePlayer(sender)) return true;

                if (args.length < 1) {
                    sender.sendMessage(ChatColor.RED + "Usage: /pweather <clear|downfall>");
                    return true;
                }

                switch (args[0].toLowerCase(Locale.ROOT)) {
                    case "clear" -> player.setPlayerWeather(WeatherType.CLEAR);
                    case "downfall" -> player.setPlayerWeather(WeatherType.DOWNFALL);
                    default -> {
                        sender.sendMessage(ChatColor.RED + "Use clear or downfall.");
                        return true;
                    }
                }

                sender.sendMessage(ChatColor.GREEN + "Your personal weather has been changed.");
            }

            case "resetptime" -> {
                if (!requirePlayer(sender)) return true;
                player.resetPlayerTime();
                sender.sendMessage(ChatColor.GREEN + "Your personal time has been reset.");
            }

            case "resetpweather" -> {
                if (!requirePlayer(sender)) return true;
                player.resetPlayerWeather();
                sender.sendMessage(ChatColor.GREEN + "Your personal weather has been reset.");
            }

            case "hat" -> {
                if (!requirePlayer(sender)) return true;

                ItemStack held = player.getInventory().getItemInMainHand();

                if (held.getType().isAir()) {
                    sender.sendMessage(ChatColor.RED + "You must hold an item.");
                    return true;
                }

                ItemStack oldHelmet = player.getInventory().getHelmet();
                player.getInventory().setHelmet(held.clone());
                player.getInventory().setItemInMainHand(
                        oldHelmet == null ? new ItemStack(org.bukkit.Material.AIR) : oldHelmet
                );

                sender.sendMessage(ChatColor.GREEN + "Your hat has been changed.");
            }

            case "afk" -> {
                if (!requirePlayer(sender)) return true;

                if (afkPlayers.remove(player.getUniqueId().toString())) {
                    sender.sendMessage(ChatColor.GREEN + "You are no longer marked as AFK.");
                } else {
                    afkPlayers.add(player.getUniqueId().toString());
                    sender.sendMessage(ChatColor.YELLOW + "You are now marked as AFK.");
                }
            }

            case "serveruptime" -> sender.sendMessage(
                    ChatColor.GREEN + "Server uptime: "
                            + ChatColor.YELLOW
                            + formatDuration(System.currentTimeMillis() - startTime)
            );

            case "tps" -> {
                double[] tps = Bukkit.getTPS();
                sender.sendMessage(ChatColor.GREEN + "Server TPS: "
                        + ChatColor.YELLOW
                        + String.format("%.2f / %.2f / %.2f", tps[0], tps[1], tps[2]));
            }

            case "memory" -> {
                Runtime runtime = Runtime.getRuntime();
                long used = (runtime.totalMemory() - runtime.freeMemory()) / 1024 / 1024;
                long allocated = runtime.totalMemory() / 1024 / 1024;
                long maximum = runtime.maxMemory() / 1024 / 1024;

                sender.sendMessage(ChatColor.GOLD + "Server memory:");
                sender.sendMessage(ChatColor.GRAY + "Used: " + used + " MB");
                sender.sendMessage(ChatColor.GRAY + "Allocated: " + allocated + " MB");
                sender.sendMessage(ChatColor.GRAY + "Maximum: " + maximum + " MB");
            }

            case "entitycount" -> {
                if (!requirePlayer(sender)) return true;
                sender.sendMessage(ChatColor.GREEN + "Entities in this world: "
                        + ChatColor.YELLOW + player.getWorld().getEntities().size());
            }

            case "chunkinfo" -> {
                if (!requirePlayer(sender)) return true;

                Chunk chunk = player.getLocation().getChunk();

                sender.sendMessage(ChatColor.GOLD + "Chunk information:");
                sender.sendMessage(ChatColor.GRAY + "X: " + chunk.getX()
                        + " | Z: " + chunk.getZ());
                sender.sendMessage(ChatColor.GRAY + "Loaded: " + chunk.isLoaded());
                sender.sendMessage(ChatColor.GRAY + "Entities: " + chunk.getEntities().length);
                sender.sendMessage(ChatColor.GRAY + "World: " + chunk.getWorld().getName());
            }

            case "blockinfo" -> {
                if (!requirePlayer(sender)) return true;

                Block block = player.getLocation().getBlock();

                sender.sendMessage(ChatColor.GOLD + "Block information:");
                sender.sendMessage(ChatColor.GRAY + "Type: " + block.getType());
                sender.sendMessage(ChatColor.GRAY + "Coordinates: "
                        + block.getX() + ", " + block.getY() + ", " + block.getZ());
                sender.sendMessage(ChatColor.GRAY + "Biome: " + block.getBiome());
                sender.sendMessage(ChatColor.GRAY + "Light: " + block.getLightLevel());
            }

            case "targetblock" -> {
                if (!requirePlayer(sender)) return true;

                Block block = player.getTargetBlockExact(100);

                if (block == null) {
                    sender.sendMessage(ChatColor.RED + "You aren't looking at a block.");
                    return true;
                }

                sender.sendMessage(ChatColor.GREEN + "Target block: "
                        + ChatColor.YELLOW + block.getType());
                sender.sendMessage(ChatColor.GRAY + "Location: "
                        + block.getX() + ", " + block.getY() + ", " + block.getZ());
            }

            case "lightlevel" -> {
                if (!requirePlayer(sender)) return true;
                sender.sendMessage(ChatColor.GREEN + "Light level: "
                        + ChatColor.YELLOW + player.getLocation().getBlock().getLightLevel());
            }

            case "worldtime" -> {
                if (!requirePlayer(sender)) return true;
                long time = player.getWorld().getTime();

                sender.sendMessage(ChatColor.GREEN + "World time: "
                        + ChatColor.YELLOW + time);
            }

            case "worldweather" -> {
                if (!requirePlayer(sender)) return true;
                World world = player.getWorld();

                sender.sendMessage(ChatColor.GREEN + "Weather in "
                        + world.getName() + ": " + ChatColor.YELLOW
                        + (world.isThundering() ? "Thunderstorm"
                        : world.hasStorm() ? "Rain" : "Clear"));
            }

            case "gamemodeinfo" -> {
                Player target = getTarget(sender, args);
                if (target == null) return true;
                sender.sendMessage(ChatColor.GREEN + target.getName()
                        + "'s gamemode: " + ChatColor.YELLOW + target.getGameMode());
            }

            case "helditem" -> {
                Player target = getTarget(sender, args);
                if (target == null) return true;

                ItemStack item = target.getInventory().getItemInMainHand();

                sender.sendMessage(ChatColor.GREEN + target.getName()
                        + " is holding: " + ChatColor.YELLOW + item.getType()
                        + ChatColor.GRAY + " x" + item.getAmount());
            }

            case "armorinfo" -> {
                Player target = getTarget(sender, args);
                if (target == null) return true;

                sender.sendMessage(ChatColor.GOLD + target.getName() + "'s armor:");

                String[] slots = {"Boots", "Leggings", "Chestplate", "Helmet"};
                ItemStack[] armor = target.getInventory().getArmorContents();

                for (int i = 0; i < armor.length; i++) {
                    ItemStack item = armor[i];
                    sender.sendMessage(ChatColor.GRAY + slots[i] + ": "
                            + (item == null || item.getType().isAir()
                            ? "Empty" : item.getType().name()));
                }
            }

            case "maxhealthinfo" -> {
                Player target = getTarget(sender, args);
                if (target == null) return true;

                sender.sendMessage(ChatColor.GREEN + target.getName()
                        + "'s maximum health: " + ChatColor.YELLOW
                        + target.getAttribute(Attribute.MAX_HEALTH).getValue());
            }

            case "highestblock" -> {
                if (!requirePlayer(sender)) return true;

                Location loc = player.getLocation();
                int y = player.getWorld().getHighestBlockYAt(loc);

                sender.sendMessage(ChatColor.GREEN + "Highest block at your X/Z: "
                        + ChatColor.YELLOW + y);
            }

            case "spawninfo" -> {
                if (!requirePlayer(sender)) return true;

                Location spawn = player.getWorld().getSpawnLocation();

                sender.sendMessage(ChatColor.GREEN + "World spawn:");
                sender.sendMessage(ChatColor.YELLOW.toString()
                        + spawn.getBlockX() + ", "
                        + spawn.getBlockY() + ", "
                        + spawn.getBlockZ());
            }

            case "pingtop" -> Bukkit.getOnlinePlayers().stream()
                    .sorted(Comparator.comparingInt(Player::getPing).reversed())
                    .limit(10)
                    .forEach(p -> sender.sendMessage(
                            ChatColor.YELLOW + p.getName()
                                    + ": " + p.getPing() + "ms"
                    ));
        }

        return true;
    }

    private boolean requirePlayer(CommandSender sender) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "This command can only be used by a player.");
            return false;
        }
        return true;
    }

    private Player getTarget(CommandSender sender, String[] args) {
        if (args.length == 0) {
            if (sender instanceof Player player) {
                return player;
            }

            sender.sendMessage(ChatColor.RED + "Specify a player.");
            return null;
        }

        Player target = Bukkit.getPlayerExact(args[0]);

        if (target == null) {
            sender.sendMessage(ChatColor.RED + "That player is not online.");
        }

        return target;
    }

    private OfflinePlayer getOfflineTarget(CommandSender sender, String[] args) {
        if (args.length == 0) {
            if (sender instanceof Player player) {
                return player;
            }

            sender.sendMessage(ChatColor.RED + "Specify a player.");
            return null;
        }

        OfflinePlayer target = Bukkit.getOfflinePlayer(args[0]);

        if (!target.hasPlayedBefore() && !target.isOnline()) {
            sender.sendMessage(ChatColor.RED + "That player has never joined this server.");
            return null;
        }

        return target;
    }

    private String formatTicks(long ticks) {
        return formatDuration(ticks * 50L);
    }

    private String formatDuration(long milliseconds) {
        Duration duration = Duration.ofMillis(milliseconds);

        long days = duration.toDays();
        long hours = duration.toHoursPart();
        long minutes = duration.toMinutesPart();

        return days + "d " + hours + "h " + minutes + "m";
    }

    private String formatDate(long timestamp) {
        if (timestamp <= 0) {
            return "Unknown";
        }

        return new SimpleDateFormat("dd/MM/yyyy HH:mm").format(new Date(timestamp));
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender,
            Command command,
            String alias,
            String[] args
    ) {
        String name = command.getName().toLowerCase(Locale.ROOT);

        if (!sender.hasPermission("ssmp.player." + name)) {
            return List.of();
        }

        if (args.length == 1) {
            if (name.equals("ptime")) {
                return List.of("0", "6000", "12000", "18000");
            }

            if (name.equals("pweather")) {
                return List.of("clear", "downfall");
            }

            if (name.equals("walkspeed") || name.equals("flyspeed")) {
                return List.of("0.1", "0.2", "0.5", "1.0");
            }

            if (List.of(
                    "ping", "playtime", "seen", "firstjoin", "lastonline",
                    "whois", "getuuid", "coords", "location", "distance",
                    "healthinfo", "gamemodeinfo", "helditem", "armorinfo",
                    "maxhealthinfo"
            ).contains(name)) {
                return Bukkit.getOnlinePlayers().stream()
                        .map(Player::getName)
                        .filter(playerName -> playerName.toLowerCase(Locale.ROOT)
                                .startsWith(args[0].toLowerCase(Locale.ROOT)))
                        .collect(Collectors.toList());
            }
        }

        return List.of();
    }
}
