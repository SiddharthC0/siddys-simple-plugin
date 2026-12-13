
package org.siddharth.ssmp.commands;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.siddharth.ssmp.SiddysSimplePlugin;

import java.io.File;
import java.io.IOException;
import java.util.*;

public final class CommunicationCommands
        implements CommandExecutor, TabCompleter, Listener {

    private static final int MAX_MAIL = 45;
    private static final int MAX_MESSAGE_LENGTH = 256;

    private final SiddysSimplePlugin plugin;
    private final File mailFile;

    private final Map<UUID, UUID> lastMessages = new HashMap<>();
    private final Map<UUID, List<MailEntry>> inboxes = new HashMap<>();

    public CommunicationCommands(SiddysSimplePlugin plugin) {
        this.plugin = plugin;
        this.mailFile = new File(plugin.getDataFolder(), "mail.yml");

        loadMail();
    }

    @Override
    public boolean onCommand(
            CommandSender sender,
            Command command,
            String label,
            String[] args
    ) {
        String name = command.getName().toLowerCase(Locale.ROOT);

        return switch (name) {
            case "msg" -> handleMessage(sender, args);
            case "reply" -> handleReply(sender, args);
            case "mail" -> handleMail(sender, args);
            default -> true;
        };
    }

    private boolean handleMessage(CommandSender sender, String[] args) {
        if (!sender.hasPermission("ssmp.communication.message")) {
            sender.sendMessage(ChatColor.RED + "You don't have permission.");
            return true;
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatColor.RED + "Only players can use this command.");
            return true;
        }

        if (args.length < 2) {
            player.sendMessage(ChatColor.RED + "Usage: /msg <player> <message>");
            return true;
        }

        Player target = Bukkit.getPlayerExact(args[0]);

        if (target == null) {
            player.sendMessage(ChatColor.RED + "That player is not online.");
            return true;
        }

        if (target.equals(player)) {
            player.sendMessage(ChatColor.RED + "You cannot message yourself.");
            return true;
        }

        String message = joinArguments(args, 1);

        if (!validMessage(player, message)) return true;

        sendPrivateMessage(player, target, message);
        return true;
    }

    private boolean handleReply(CommandSender sender, String[] args) {
        if (!sender.hasPermission("ssmp.communication.reply")) {
            sender.sendMessage(ChatColor.RED + "You don't have permission.");
            return true;
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatColor.RED + "Only players can use this command.");
            return true;
        }

        if (args.length == 0) {
            player.sendMessage(ChatColor.RED + "Usage: /reply <message>");
            return true;
        }

        UUID targetId = lastMessages.get(player.getUniqueId());

        if (targetId == null) {
            player.sendMessage(ChatColor.RED + "Nobody has messaged you yet.");
            return true;
        }

        Player target = Bukkit.getPlayer(targetId);

        if (target == null) {
            player.sendMessage(ChatColor.RED + "That player is no longer online.");
            return true;
        }

        String message = joinArguments(args, 0);

        if (!validMessage(player, message)) return true;

        sendPrivateMessage(player, target, message);
        return true;
    }

    private boolean handleMail(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatColor.RED + "Only players can use mail.");
            return true;
        }

        if (args.length == 0 || args[0].equalsIgnoreCase("read")) {
            if (!player.hasPermission("ssmp.communication.mail.read")) {
                player.sendMessage(ChatColor.RED + "You don't have permission.");
                return true;
            }

            openInbox(player);
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "send" -> sendMail(player, args);

            case "clear" -> {
                if (!player.hasPermission("ssmp.communication.mail.clear")) {
                    player.sendMessage(ChatColor.RED + "You don't have permission.");
                    return true;
                }

                inboxes.remove(player.getUniqueId());
                saveMail();

                player.sendMessage(ChatColor.GREEN + "Your inbox has been cleared.");
            }

            default -> player.sendMessage(
                    ChatColor.RED + "Usage: /mail <send|read|clear>"
            );
        }

        return true;
    }

    private void sendPrivateMessage(
            Player sender,
            Player target,
            String message
    ) {
        lastMessages.put(target.getUniqueId(), sender.getUniqueId());
        lastMessages.put(sender.getUniqueId(), target.getUniqueId());

        sender.sendMessage(
                ChatColor.GRAY + "[You -> " + ChatColor.GOLD
                        + target.getName() + ChatColor.GRAY + "] "
                        + ChatColor.WHITE + message
        );

        target.sendMessage(
                ChatColor.GRAY + "[" + ChatColor.GOLD
                        + sender.getName() + ChatColor.GRAY + " -> You] "
                        + ChatColor.WHITE + message
        );
    }


    private void sendMail(Player sender, String[] args) {
        if (!sender.hasPermission("ssmp.communication.mail.send")) {
            sender.sendMessage(ChatColor.RED + "You don't have permission.");
            return;
        }

        if (args.length < 3) {
            sender.sendMessage(
                    ChatColor.RED + "Usage: /mail send <player> <message>"
            );
            return;
        }

        OfflinePlayer target = Bukkit.getOfflinePlayerIfCached(args[1]);

        if (target == null || target.getUniqueId() == null) {
            sender.sendMessage(
                    ChatColor.RED + "That player has never joined this server."
            );
            return;
        }

        if (target.getUniqueId().equals(sender.getUniqueId())) {
            sender.sendMessage(ChatColor.RED + "You cannot mail yourself.");
            return;
        }

        String message = joinArguments(args, 2);

        if (!validMessage(sender, message)) return;

        UUID targetId = target.getUniqueId();

        List<MailEntry> inbox = inboxes.computeIfAbsent(
                targetId,
                ignored -> new ArrayList<>()
        );

        if (inbox.size() >= MAX_MAIL) {
            sender.sendMessage(
                    ChatColor.RED + "That player's inbox is full."
            );
            return;
        }

        inbox.add(new MailEntry(
                sender.getUniqueId(),
                sender.getName(),
                message,
                System.currentTimeMillis()
        ));

        saveMail();

        sender.sendMessage(
                ChatColor.GREEN + "Mail sent to "
                        + target.getName() + "."
        );

        Player onlineTarget = Bukkit.getPlayer(targetId);

        if (onlineTarget != null) {
            onlineTarget.sendMessage(
                    ChatColor.GOLD + "You have received new mail! "
                            + ChatColor.YELLOW + "Use /mail read to view it."
            );
        }
    }

    private void openInbox(Player player) {
        List<MailEntry> inbox = inboxes.getOrDefault(
                player.getUniqueId(),
                Collections.emptyList()
        );

        MailHolder holder = new MailHolder();
        Inventory inventory = Bukkit.createInventory(
                holder,
                54,
                Component.text("Mail Inbox")
        );

        holder.setInventory(inventory);

        if (inbox.isEmpty()) {
            ItemStack empty = new ItemStack(Material.BARRIER);
            ItemMeta meta = empty.getItemMeta();

            meta.displayName(Component.text("Your inbox is empty"));
            empty.setItemMeta(meta);

            inventory.setItem(22, empty);
        } else {
            for (int i = 0; i < inbox.size(); i++) {
                MailEntry entry = inbox.get(i);

                ItemStack item = new ItemStack(Material.PAPER);
                ItemMeta meta = item.getItemMeta();

                meta.displayName(
                        Component.text("Mail from " + entry.senderName)
                );

                meta.lore(List.of(
                        Component.text(""),
                        Component.text(entry.message),
                        Component.text(""),
                        Component.text("Click to read and remove")
                ));

                item.setItemMeta(meta);
                inventory.setItem(i, item);
            }
        }

        player.openInventory(inventory);
    }

    @EventHandler
    public void onInboxClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof MailHolder)) {
            return;
        }

        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) return;

        int slot = event.getRawSlot();

        if (slot < 0 || slot >= MAX_MAIL) return;

        List<MailEntry> inbox = inboxes.get(player.getUniqueId());

        if (inbox == null || slot >= inbox.size()) return;

        MailEntry entry = inbox.remove(slot);

        if (inbox.isEmpty()) {
            inboxes.remove(player.getUniqueId());
        }

        saveMail();

        player.closeInventory();

        player.sendMessage(
                ChatColor.GOLD + "Mail from "
                        + entry.senderName + ChatColor.GRAY + ":"
        );

        player.sendMessage(ChatColor.WHITE + entry.message);
    }


    private void loadMail() {
        if (!mailFile.exists()) {
            try {
                File parent = mailFile.getParentFile();

                if (parent != null && !parent.exists()) {
                    parent.mkdirs();
                }

                mailFile.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().severe(
                        "Could not create mail.yml: " + e.getMessage()
                );
                return;
            }
        }

        YamlConfiguration config =
                YamlConfiguration.loadConfiguration(mailFile);

        ConfigurationSection section = config.getConfigurationSection("inboxes");

        if (section == null) return;

        for (String uuidString : section.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(uuidString);
                List<MailEntry> entries = new ArrayList<>();

                for (Map<?, ?> map : config.getMapList(
                        "inboxes." + uuidString
                )) {
                    UUID senderId = UUID.fromString(
                            String.valueOf(map.get("sender"))
                    );

                    String senderName = String.valueOf(
                            map.get("senderName")
                    );

                    String message = String.valueOf(map.get("message"));

                    long timestamp = Long.parseLong(
                            String.valueOf(map.get("timestamp"))
                    );

                    entries.add(new MailEntry(
                            senderId,
                            senderName,
                            message,
                            timestamp
                    ));
                }

                if (!entries.isEmpty()) {
                    inboxes.put(uuid, entries);
                }
            } catch (Exception e) {
                plugin.getLogger().warning(
                        "Skipped an invalid mail inbox: " + uuidString
                );
            }
        }
    }

    private void saveMail() {
        YamlConfiguration config = new YamlConfiguration();

        for (Map.Entry<UUID, List<MailEntry>> entry : inboxes.entrySet()) {
            List<Map<String, Object>> serialized = new ArrayList<>();

            for (MailEntry mail : entry.getValue()) {
                Map<String, Object> data = new LinkedHashMap<>();

                data.put("sender", mail.senderId.toString());
                data.put("senderName", mail.senderName);
                data.put("message", mail.message);
                data.put("timestamp", mail.timestamp);

                serialized.add(data);
            }

            config.set("inboxes." + entry.getKey(), serialized);
        }

        try {
            config.save(mailFile);
        } catch (IOException e) {
            plugin.getLogger().severe(
                    "Could not save mail.yml: " + e.getMessage()
            );
        }
    }

    private boolean validMessage(CommandSender sender, String message) {
        if (message.isBlank()) {
            sender.sendMessage(ChatColor.RED + "Message cannot be empty.");
            return false;
        }

        if (message.length() > MAX_MESSAGE_LENGTH) {
            sender.sendMessage(
                    ChatColor.RED + "Messages cannot exceed "
                            + MAX_MESSAGE_LENGTH + " characters."
            );
            return false;
        }

        return true;
    }

    private String joinArguments(String[] args, int start) {
        return String.join(
                " ",
                Arrays.copyOfRange(args, start, args.length)
        );
    }


    @Override
    public List<String> onTabComplete(
            CommandSender sender,
            Command command,
            String alias,
            String[] args
    ) {
        String name = command.getName().toLowerCase(Locale.ROOT);
        List<String> suggestions = new ArrayList<>();

        if (name.equals("msg") && args.length == 1) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                suggestions.add(player.getName());
            }
        }

        if (name.equals("mail")) {
            if (args.length == 1) {
                suggestions.addAll(List.of("send", "read", "clear"));
            } else if (args.length == 2
                    && args[0].equalsIgnoreCase("send")) {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    suggestions.add(player.getName());
                }
            }
        }

        String input = args[args.length - 1].toLowerCase(Locale.ROOT);

        return suggestions.stream()
                .filter(s -> s.toLowerCase(Locale.ROOT).startsWith(input))
                .toList();
    }

    private record MailEntry(
            UUID senderId,
            String senderName,
            String message,
            long timestamp
    ) {}

    private static final class MailHolder implements InventoryHolder {

        private Inventory inventory;

        public void setInventory(Inventory inventory) {
            this.inventory = inventory;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}
