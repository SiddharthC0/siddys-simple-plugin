
package org.siddharth.ssmp.commands;

import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.siddharth.ssmp.mechanics.HomeSystem;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class HomeCommands implements CommandExecutor, TabCompleter {

    private final HomeSystem homes;

    public HomeCommands(HomeSystem homes) {
        this.homes = homes;
    }

    @Override
    public boolean onCommand(
            CommandSender sender,
            Command command,
            String label,
            String[] args
    ) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatColor.RED + "This command can only be used by players.");
            return true;
        }

        if (!homes.isEnabled()) {
            player.sendMessage(ChatColor.RED + "Homes are currently disabled.");
            return true;
        }

        String lCommand = command.getName().toLowerCase(Locale.ROOT);

        if (lCommand.equals("sethome")) {

            if (!player.hasPermission("ssmp.homes.sethome")) {
                player.sendMessage(ChatColor.RED + "You don't have permission to set homes.");
                return true;
            }

            if (args.length != 1) {
                player.sendMessage(ChatColor.RED + "Usage: /sethome <name>");
                return true;
            }

            String name = args[0].toLowerCase(Locale.ROOT);

            if (!name.matches("[a-z0-9_-]{1,32}")) {
                player.sendMessage(ChatColor.RED + "Invalid home name.");
                return true;
            }

            if (!homes.setHome(player, name)) {
                player.sendMessage(ChatColor.RED + "You have reached your maximum number of homes.");
                return true;
            }

            player.sendMessage(ChatColor.GREEN + "Home '" + name + "' has been set!");
            return true;

        } else if (lCommand.equals("home")) {

            if (!player.hasPermission("ssmp.homes.use")) {
                player.sendMessage(ChatColor.RED + "You don't have permission to use homes.");
                return true;
            }

            if (args.length == 0) {
                homes.openGUI(player);
                return true;
            }

            if (args.length != 1) {
                player.sendMessage(ChatColor.RED + "Usage: /home <name>");
                return true;
            }

            String name = args[0].toLowerCase(Locale.ROOT);

            if (!homes.teleportHome(player, name)) {
                player.sendMessage(ChatColor.RED + "Home not found or teleport failed.");
                return true;
            }

            player.sendMessage(ChatColor.GREEN + "Teleported to home '" + name + "'.");
            return true;

        } else if (lCommand.equals("homes")) {

            if (!player.hasPermission("ssmp.homes.use")) {
                player.sendMessage(ChatColor.RED + "You don't have permission to use homes.");
                return true;
            }

            homes.openGUI(player);
            return true;

        } else if (lCommand.equals("delhome")) {

            if (!player.hasPermission("ssmp.homes.delete")) {
                player.sendMessage(ChatColor.RED + "You don't have permission to delete homes.");
                return true;
            }

            if (args.length != 1) {
                player.sendMessage(ChatColor.RED + "Usage: /delhome <name>");
                return true;
            }

            String name = args[0].toLowerCase(Locale.ROOT);

            if (!homes.deleteHome(player, name)) {
                player.sendMessage(ChatColor.RED + "Home not found.");
                return true;
            }

            player.sendMessage(ChatColor.GREEN + "Home '" + name + "' has been deleted!");
            return true;

        } else if (lCommand.equals("sethomeicon")) {

            if (!player.hasPermission("ssmp.homes.icon")) {
                player.sendMessage(ChatColor.RED + "You don't have permission to change home icons.");
                return true;
            }

            if (args.length != 2) {
                player.sendMessage(ChatColor.RED + "Usage: /sethomeicon <home> <material>");
                return true;
            }

            String home = args[0].toLowerCase(Locale.ROOT);

            Material material = Material.matchMaterial(args[1]);

            if (material == null || !material.isItem() || material.isAir()) {
                player.sendMessage(ChatColor.RED + "Invalid item material.");
                return true;
            }

            if (!homes.setHomeIcon(player, home, material)) {
                player.sendMessage(ChatColor.RED + "Home not found.");
                return true;
            }

            player.sendMessage(
                    ChatColor.GREEN + "Changed the icon of '" + home
                            + "' to " + material.name() + "!"
            );
            return true;
        }

        return false;
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender,
            Command command,
            String alias,
            String[] args
    ) {
        if (!(sender instanceof Player player) || !homes.isEnabled()) {
            return List.of();
        }

        String commandName = command.getName().toLowerCase(Locale.ROOT);
        List<String> suggestions = new ArrayList<>();

        if (args.length == 1) {

            boolean allowed = switch (commandName) {
                case "home" -> player.hasPermission("ssmp.homes.use");
                case "delhome" -> player.hasPermission("ssmp.homes.delete");
                case "sethomeicon" -> player.hasPermission("ssmp.homes.icon");
                default -> false;
            };

            if (!allowed) return List.of();

            String input = args[0].toLowerCase(Locale.ROOT);

            for (String home : homes.getHomes(player)) {
                if (home.toLowerCase(Locale.ROOT).startsWith(input)) {
                    suggestions.add(home);
                }
            }

        } else if (args.length == 2 && commandName.equals("sethomeicon")) {

            if (!player.hasPermission("ssmp.homes.icon")) {
                return List.of();
            }

            String input = args[1].toUpperCase(Locale.ROOT);

            for (Material material : Material.values()) {
                if (material.isItem()
                        && !material.isAir()
                        && material.name().startsWith(input)) {
                    suggestions.add(material.name());
                }
            }
        }

        return suggestions;
    }
}
