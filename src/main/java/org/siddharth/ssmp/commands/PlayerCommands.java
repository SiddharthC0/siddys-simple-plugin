
package org.siddharth.ssmp.commands;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

public class PlayerCommands implements CommandExecutor, TabCompleter, Listener {

    private final Set<UUID> godMode = new HashSet<>();

    @Override
    public boolean onCommand(
            CommandSender sender,
            Command command,
            String label,
            String[] args
    ) {
        String name = command.getName().toLowerCase(Locale.ROOT);

        String permission = switch (name) {
            case "feed" -> "ssmp.player.feed";
            case "heal" -> "ssmp.player.heal";
            case "fly" -> "ssmp.player.fly";
            case "god" -> "ssmp.player.god";
            case "near" -> "ssmp.player.near";
            case "repair" -> "ssmp.player.repair";
            case "trash" -> "ssmp.player.trash";
            default -> null;
        };

        if (permission == null) {
            return true;
        }

        if (!sender.hasPermission(permission)) {
            sender.sendMessage(ChatColor.RED + "You don't have permission to use this command.");
            return true;
        }

        Player player = requirePlayer(sender);
        if (player == null) {
            return true;
        }

        switch (name) {
            case "feed" -> feed(player, args);
            case "heal" -> heal(player, args);
            case "fly" -> fly(player, args);
            case "god" -> god(player, args);
            case "near" -> near(player, args);
            case "repair" -> repair(player, args);
            case "trash" -> trash(player, args);
        }

        return true;
    }

    private Player requirePlayer(CommandSender sender) {
        if (sender instanceof Player player) {
            return player;
        }

        sender.sendMessage(ChatColor.RED + "Only players can use this command.");
        return null;
    }

    private boolean noArguments(Player player, String[] args, String usage) {
        if (args.length == 0) {
            return true;
        }

        player.sendMessage(ChatColor.RED + "Usage: " + usage);
        return false;
    }

    // FEED

    private void feed(Player player, String[] args) {
        if (!noArguments(player, args, "/feed")) return;

        player.setFoodLevel(20);
        player.setSaturation(20f);

        player.sendMessage(ChatColor.GREEN + "Your hunger has been restored.");
    }

    // HEAL

    private void heal(Player player, String[] args) {
        if (!noArguments(player, args, "/heal")) return;

        AttributeInstance maxHealth = player.getAttribute(Attribute.MAX_HEALTH);

        if (maxHealth != null) {
            player.setHealth(maxHealth.getValue());
        }

        player.setFireTicks(0);

        player.sendMessage(ChatColor.GREEN + "Your health has been restored.");
    }

    // FLY

    private void fly(Player player, String[] args) {
        if (!noArguments(player, args, "/fly")) return;

        switch (player.getGameMode()) {
            case CREATIVE, SPECTATOR -> {
                player.sendMessage(ChatColor.YELLOW + "Your current game mode already supports flight.");
                return;
            }
            default -> {}
        }

        boolean enabled = !player.getAllowFlight();

        player.setAllowFlight(enabled);

        if (!enabled) {
            player.setFlying(false);
        }

        player.sendMessage(
                ChatColor.GREEN + "Flight " +
                        (enabled ? "enabled." : "disabled.")
        );
    }

    // GOD MODE

    private void god(Player player, String[] args) {
        if (!noArguments(player, args, "/god")) return;

        UUID uuid = player.getUniqueId();

        boolean enabled;

        if (godMode.contains(uuid)) {
            godMode.remove(uuid);
            enabled = false;
        } else {
            godMode.add(uuid);
            enabled = true;
        }

        player.sendMessage(
                ChatColor.GREEN + "God mode " +
                        (enabled ? "enabled." : "disabled.")
        );
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlayerDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }

        if (godMode.contains(player.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        godMode.remove(event.getPlayer().getUniqueId());
    }

    // NEAR

    private void near(Player player, String[] args) {
        if (args.length > 1) {
            player.sendMessage(ChatColor.RED + "Usage: /near [radius]");
            return;
        }

        double radius = 100;

        if (args.length == 1) {
            try {
                radius = Double.parseDouble(args[0]);

                if (!Double.isFinite(radius) || radius <= 0 || radius > 500) {
                    player.sendMessage(ChatColor.RED + "Radius must be between 1 and 500.");
                    return;
                }
            } catch (NumberFormatException e) {
                player.sendMessage(ChatColor.RED + "Please provide a valid radius.");
                return;
            }
        }

        List<String> nearby = new ArrayList<>();
        double radiusSquared = radius * radius;

        for (Player target : Bukkit.getOnlinePlayers()) {
            if (target.equals(player)) continue;
            if (!target.getWorld().equals(player.getWorld())) continue;

            double distanceSquared = player.getLocation()
                    .distanceSquared(target.getLocation());

            if (distanceSquared <= radiusSquared) {
                int distance = (int) Math.sqrt(distanceSquared);

                nearby.add(
                        ChatColor.YELLOW + target.getName() +
                                ChatColor.GRAY + " (" + distance + "m)"
                );
            }
        }

        player.sendMessage(ChatColor.GOLD + "Nearby players:");

        if (nearby.isEmpty()) {
            player.sendMessage(ChatColor.GRAY + "Nobody was found within " + radius + " blocks.");
            return;
        }

        for (String entry : nearby) {
            player.sendMessage(ChatColor.GRAY + " - " + entry);
        }
    }

    // REPAIR

    private void repair(Player player, String[] args) {
        if (!noArguments(player, args, "/repair")) return;

        ItemStack item = player.getInventory().getItemInMainHand();

        if (item.getType().isAir()) {
            player.sendMessage(ChatColor.RED + "You must hold an item to repair it.");
            return;
        }

        if (!(item.getItemMeta() instanceof Damageable damageable)) {
            player.sendMessage(ChatColor.RED + "This item cannot be repaired.");
            return;
        }

        if (damageable.getDamage() == 0) {
            player.sendMessage(ChatColor.YELLOW + "This item is already fully repaired.");
            return;
        }

        damageable.setDamage(0);
        item.setItemMeta(damageable);

        player.sendMessage(ChatColor.GREEN + "Your held item has been repaired.");
    }

    // TRASH

    private void trash(Player player, String[] args) {
        if (!noArguments(player, args, "/trash")) return;

        Inventory inventory = Bukkit.createInventory(
                null,
                27,
                Component.text("Trash")
        );

        player.openInventory(inventory);
    }

    // TAB COMPLETION

    @Override
    public List<String> onTabComplete(
            CommandSender sender,
            Command command,
            String alias,
            String[] args
    ) {
        List<String> suggestions = new ArrayList<>();

        if (args.length == 1 && command.getName().equalsIgnoreCase("near")) {
            suggestions.addAll(List.of("50", "100", "200", "500"));
        }

        String input = args[args.length - 1].toLowerCase(Locale.ROOT);

        return suggestions.stream()
                .filter(s -> s.startsWith(input))
                .toList();
    }
}
