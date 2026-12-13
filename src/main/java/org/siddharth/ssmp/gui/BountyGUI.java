
package org.siddharth.ssmp.gui;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.siddharth.ssmp.economy.Economy;
import org.siddharth.ssmp.mechanics.BountySystem;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class BountyGUI implements Listener {

    private final BountySystem bounties;
    private final Economy economy;
    private final File folder;
    private final File configFile;
    private final YamlConfiguration config;

    private final Map<UUID, UUID> pendingTargets = new ConcurrentHashMap<>();

    public BountyGUI(BountySystem bounties, Economy economy) {
        this.bounties = bounties;
        this.economy = economy;

        folder = new File(bounties.getPlugin().getDataFolder(), "bountygui");

        if (!folder.exists() && !folder.mkdirs()) {
            throw new IllegalStateException("Bounty GUI folder could not be created.");
        }

        configFile = new File(folder, "config.yml");

        if (!configFile.exists()) {
            try {
                if (!configFile.createNewFile()) {
                    throw new IOException("Could not create bounty GUI config.");
                }
            } catch (IOException e) {
                throw new IllegalStateException("Could not create bounty GUI config.", e);
            }
        }

        config = YamlConfiguration.loadConfiguration(configFile);

        config.addDefault("gui.title", "&4SSMP Bounties");
        config.addDefault("gui.size", 54);
        config.addDefault("gui.max-entries", 45);
        config.options().copyDefaults(true);

        saveConfig();
    }

    private void saveConfig() {
        try {
            config.save(configFile);
        } catch (IOException e) {
            throw new IllegalStateException("Could not save bounty GUI config.", e);
        }
    }

    private String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text);
    }

    private ItemStack createItem(Material material, String name, String... lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();

        if (meta != null) {
            meta.setDisplayName(color(name));

            List<String> lines = new ArrayList<>();
            for (String line : lore) {
                lines.add(color(line));
            }

            meta.setLore(lines);
            item.setItemMeta(meta);
        }

        return item;
    }

    public void open(Player player) {
        if (player == null) return;

        int size = config.getInt("gui.size", 54);

        if (size < 18 || size > 54 || size % 9 != 0) {
            size = 54;
        }

        int maxEntries = Math.max(1,
                Math.min(config.getInt("gui.max-entries", 45), size - 9));

        Holder holder = new Holder(View.MAIN);
        Inventory inventory = Bukkit.createInventory(
                holder,
                size,
                color(config.getString("gui.title", "&4SSMP Bounties"))
        );

        holder.setInventory(inventory);

        int slot = 0;

        for (UUID uuid : bounties.getBountyTargets()) {
            if (slot >= maxEntries) break;

            OfflinePlayer target = Bukkit.getOfflinePlayer(uuid);
            String name = target.getName() == null
                    ? uuid.toString()
                    : target.getName();

            ItemStack item = createItem(
                    Material.PLAYER_HEAD,
                    "&c" + name,
                    "&7Current bounty:",
                    "&6" + (economy == null
                            ? String.valueOf(bounties.getBounty(uuid))
                            : economy.formatMoney(bounties.getBounty(uuid))),
                    "",
                    "&8Click Place Bounty to add to a bounty."
            );

            inventory.setItem(slot, item);
            holder.targets.put(slot, uuid);
            slot++;
        }

        inventory.setItem(size - 5, createItem(
                Material.GOLD_INGOT,
                "&6Place Bounty",
                "&7Select a player and enter an amount.",
                "",
                "&eClick to continue."
        ));

        player.openInventory(inventory);
    }

    private void openTargetSelection(Player player) {
        Holder holder = new Holder(View.TARGETS);
        Inventory inventory = Bukkit.createInventory(
                holder, 54, color("&4Select a Bounty Target")
        );

        holder.setInventory(inventory);

        int slot = 0;

        for (Player target : Bukkit.getOnlinePlayers()) {
            if (target.equals(player)) continue;
            if (slot >= 45) break;

            inventory.setItem(slot, createItem(
                    Material.PLAYER_HEAD,
                    "&c" + target.getName(),
                    "&7Click to place a bounty on this player."
            ));

            holder.targets.put(slot, target.getUniqueId());
            slot++;
        }

        inventory.setItem(49, createItem(
                Material.ARROW,
                "&cBack",
                "&7Return to the bounty list."
        ));

        if (slot == 0) {
            inventory.setItem(22, createItem(
                    Material.BARRIER,
                    "&cNo available targets",
                    "&7There are no other online players."
            ));
        }

        player.openInventory(inventory);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Holder holder)) {
            return;
        }

        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) return;

        int slot = event.getRawSlot();

        if (slot < 0 || slot >= event.getView().getTopInventory().getSize()) {
            return;
        }

        if (holder.view == View.MAIN) {
            if (slot == event.getView().getTopInventory().getSize() - 5) {
                openTargetSelection(player);
            }
            return;
        }

        if (holder.view == View.TARGETS) {
            if (slot == 49) {
                open(player);
                return;
            }

            UUID targetId = holder.targets.get(slot);

            if (targetId == null) return;

            Player target = Bukkit.getPlayer(targetId);

            if (target == null || !target.isOnline()) {
                player.sendMessage(color("&cThat player is no longer online."));
                openTargetSelection(player);
                return;
            }

            pendingTargets.put(player.getUniqueId(), targetId);
            player.closeInventory();

            player.sendMessage(color("&6Enter the bounty amount for &e"
                    + target.getName() + "&6 in chat."));
            player.sendMessage(color("&7Type &ccancel &7to cancel."));
        }
    }

    @EventHandler
    public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        UUID playerId = player.getUniqueId();

        if (!pendingTargets.containsKey(playerId)) return;

        event.setCancelled(true);

        String message = event.getMessage().trim();
        UUID targetId = pendingTargets.remove(playerId);

        Bukkit.getScheduler().runTask(bounties.getPlugin(), () -> {
            if (!player.isOnline()) return;

            if (message.equalsIgnoreCase("cancel")) {
                player.sendMessage(color("&cBounty placement cancelled."));
                open(player);
                return;
            }

            double amount;

            try {
                amount = Double.parseDouble(message);
            } catch (NumberFormatException e) {
                player.sendMessage(color("&cInvalid amount. Please enter a number."));
                pendingTargets.put(playerId, targetId);
                return;
            }

            Player target = Bukkit.getPlayer(targetId);

            if (target == null || !target.isOnline()) {
                player.sendMessage(color("&cThat target is no longer online."));
                openTargetSelection(player);
                return;
            }

            if (bounties.createBounty(player, target, amount)) {
                open(player);
            } else {
                player.sendMessage(color(
                        "&cCould not place that bounty. Check your balance and the configured amount limits."
                ));
                open(player);
            }
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        pendingTargets.remove(event.getPlayer().getUniqueId());
    }

    public YamlConfiguration getConfig() {
        return config;
    }

    private enum View {
        MAIN,
        TARGETS
    }

    private static class Holder implements InventoryHolder {
        private final View view;
        private final Map<Integer, UUID> targets = new ConcurrentHashMap<>();
        private Inventory inventory;

        private Holder(View view) {
            this.view = view;
        }

        public void setInventory(Inventory inventory) {
            this.inventory = inventory;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}
