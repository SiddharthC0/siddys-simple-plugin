
package org.siddharth.ssmp.commands;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.siddharth.ssmp.gui.BountyGUI;
import org.siddharth.ssmp.mechanics.BountySystem;

public class BountyCommands implements CommandExecutor {

    private final BountyGUI gui;
    private final BountySystem bounties;

    public BountyCommands(BountyGUI gui, BountySystem bounties) {
        this.gui = gui;
        this.bounties = bounties;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {

        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatColor.RED + "This command can only be used by players.");
            return true;
        }

        if (!player.hasPermission("ssmp.bounties.use")) {
            player.sendMessage(ChatColor.RED + "You don't have permission to use this command.");
            return true;
        }

        if (args.length == 0) {
            gui.open(player);
            return true;
        }

        if (args[0].equalsIgnoreCase("create")) {

            if (args.length != 3) {
                player.sendMessage(ChatColor.RED + "Usage: /bounty create <player> <amount>");
                return true;
            }

            Player target = Bukkit.getPlayerExact(args[1]);

            if (target == null) {
                player.sendMessage(ChatColor.RED + "That player is not online.");
                return true;
            }

            double amount;

            try {
                amount = Double.parseDouble(args[2]);
            } catch (NumberFormatException e) {
                player.sendMessage(ChatColor.RED + "Please enter a valid amount.");
                return true;
            }

            if (!Double.isFinite(amount) || amount <= 0) {
                player.sendMessage(ChatColor.RED + "The bounty amount must be greater than zero.");
                return true;
            }

            if (bounties.createBounty(player, target, amount)) {
                player.sendMessage(ChatColor.GREEN + "Successfully placed the bounty!");
            } else {
                player.sendMessage(ChatColor.RED
                        + "Could not place the bounty. Check your balance and bounty limits.");
            }

            return true;
        }

        player.sendMessage(ChatColor.RED + "Unknown bounty subcommand.");
        player.sendMessage(ChatColor.GRAY + "Usage: /bounty [create <player> <amount>]");
        return true;
    }
}
