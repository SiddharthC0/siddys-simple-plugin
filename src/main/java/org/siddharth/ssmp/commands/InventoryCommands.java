
package org.siddharth.ssmp.commands;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

public final class InventoryCommands implements CommandExecutor, TabCompleter {

    private static final Map<Material, Material> COMPACTION = Map.ofEntries(
            Map.entry(Material.IRON_INGOT, Material.IRON_BLOCK),
            Map.entry(Material.GOLD_INGOT, Material.GOLD_BLOCK),
            Map.entry(Material.COPPER_INGOT, Material.COPPER_BLOCK),
            Map.entry(Material.DIAMOND, Material.DIAMOND_BLOCK),
            Map.entry(Material.EMERALD, Material.EMERALD_BLOCK),
            Map.entry(Material.COAL, Material.COAL_BLOCK),
            Map.entry(Material.REDSTONE, Material.REDSTONE_BLOCK),
            Map.entry(Material.LAPIS_LAZULI, Material.LAPIS_BLOCK),
            Map.entry(Material.NETHERITE_INGOT, Material.NETHERITE_BLOCK),
            Map.entry(Material.QUARTZ, Material.QUARTZ_BLOCK),
            Map.entry(Material.WHEAT, Material.HAY_BLOCK),
            Map.entry(Material.SLIME_BALL, Material.SLIME_BLOCK),
            Map.entry(Material.SNOWBALL, Material.SNOW_BLOCK),
            Map.entry(Material.CLAY_BALL, Material.CLAY),
            Map.entry(Material.DRIED_KELP, Material.DRIED_KELP_BLOCK)
    );

    @Override
    public boolean onCommand(
            CommandSender sender,
            Command command,
            String label,
            String[] args
    ) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command can only be used by players.");
            return true;
        }

        String name = command.getName().toLowerCase(Locale.ROOT);

        if (!player.hasPermission("ssmp.inventory." + name)) {
            player.sendMessage("You don't have permission to use this command.");
            return true;
        }

        switch (name) {
            case "anvil" -> open(player, InventoryType.ANVIL);
            case "enchanting" -> open(player, InventoryType.ENCHANTING);
            case "grindstone" -> open(player, InventoryType.GRINDSTONE);
            case "smithingtable" -> open(player, InventoryType.SMITHING);
            case "loom" -> open(player, InventoryType.LOOM);
            case "cartographytable" -> open(player, InventoryType.CARTOGRAPHY);
            case "stonecutter" -> open(player, InventoryType.STONECUTTER);
            case "furnace" -> open(player, InventoryType.FURNACE);
            case "blastfurnace" -> open(player, InventoryType.BLAST_FURNACE);
            case "smoker" -> open(player, InventoryType.SMOKER);
            case "brewingstand" -> open(player, InventoryType.BREWING);

            case "more" -> more(player, args);
            case "repairall" -> repairAll(player, args);
            case "rename" -> rename(player, args);
            case "lore" -> lore(player, args);
            case "iteminfo" -> itemInfo(player, args);
            case "itemdb" -> itemDb(player, args);
            case "durability" -> durability(player, args);

            case "clear" -> clear(player, args);
            case "stack" -> stack(player, args);
            case "compact" -> compact(player, args, false);
            case "uncompact" -> compact(player, args, true);
            case "equip" -> equip(player, args);
            case "unequip" -> unequip(player, args);

            case "enderchest" -> enderChest(player, args);
            case "invsee" -> inspect(player, args, false);
            case "endersee" -> inspect(player, args, true);

            case "recipe" -> recipe(player, args);
            case "recipes" -> recipes(player, args);
            case "invinfo" -> inventoryInfo(player, args);
            case "armor" -> armor(player, args);

            default -> {
                return false;
            }
        }

        return true;
    }

    private void open(Player player, InventoryType type) {
        player.openInventory(Bukkit.createInventory(player, type));
    }

    private void more(Player player, String[] args) {
        if (args.length != 0) {
            player.sendMessage("Usage: /more");
            return;
        }

        ItemStack item = player.getInventory().getItemInMainHand();

        if (item.getType().isAir()) {
            player.sendMessage("Hold an item first.");
            return;
        }

        item.setAmount(item.getMaxStackSize());
        player.sendMessage("Your held stack has been filled.");
    }

    private void repairAll(Player player, String[] args) {
        if (args.length != 0) {
            player.sendMessage("Usage: /repairall");
            return;
        }

        int repaired = 0;

        for (ItemStack item : player.getInventory().getContents()) {
            if (item == null || item.getType().isAir()) continue;

            ItemMeta meta = item.getItemMeta();

            if (meta instanceof Damageable damageable && damageable.getDamage() > 0) {
                damageable.setDamage(0);
                item.setItemMeta(meta);
                repaired++;
            }
        }

        player.sendMessage("Repaired " + repaired + " item stacks.");
    }

    private void rename(Player player, String[] args) {
        if (args.length == 0) {
            player.sendMessage("Usage: /rename <name>");
            return;
        }

        ItemStack item = player.getInventory().getItemInMainHand();

        if (item.getType().isAir()) {
            player.sendMessage("Hold an item first.");
            return;
        }

        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(String.join(" ", args)));
        item.setItemMeta(meta);

        player.sendMessage("Item renamed.");
    }

    private void lore(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage("Usage: /lore <add|set|remove> <text or line>");
            return;
        }

        ItemStack item = player.getInventory().getItemInMainHand();

        if (item.getType().isAir()) {
            player.sendMessage("Hold an item first.");
            return;
        }

        ItemMeta meta = item.getItemMeta();
        List<Component> lines = meta.lore() == null
                ? new ArrayList<>()
                : new ArrayList<>(meta.lore());

        String action = args[0].toLowerCase(Locale.ROOT);

        switch (action) {
            case "add" -> lines.add(Component.text(String.join(" ", Arrays.copyOfRange(args, 1, args.length))));

            case "set" -> {
                int line = parseLine(args[1], lines.size());

                if (line < 1 || line > lines.size()) {
                    player.sendMessage("That lore line doesn't exist.");
                    return;
                }

                lines.set(line - 1,
                        Component.text(String.join(" ", Arrays.copyOfRange(args, 2, args.length))));
            }

            case "remove" -> {
                int line = parseLine(args[1], lines.size());

                if (line < 1 || line > lines.size()) {
                    player.sendMessage("That lore line doesn't exist.");
                    return;
                }

                lines.remove(line - 1);
            }

            default -> {
                player.sendMessage("Usage: /lore <add|set|remove> <text or line>");
                return;
            }
        }

        meta.lore(lines.isEmpty() ? null : lines);
        item.setItemMeta(meta);
        player.sendMessage("Item lore updated.");
    }

    private int parseLine(String input, int fallback) {
        try {
            return Integer.parseInt(input);
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }

    private void itemInfo(Player player, String[] args) {
        if (args.length != 0) {
            player.sendMessage("Usage: /iteminfo");
            return;
        }

        ItemStack item = player.getInventory().getItemInMainHand();

        if (item.getType().isAir()) {
            player.sendMessage("Hold an item first.");
            return;
        }

        player.sendMessage("Material: " + item.getType());
        player.sendMessage("Amount: " + item.getAmount());
        player.sendMessage("Maximum stack: " + item.getMaxStackSize());
        player.sendMessage("Key: " + item.getType().getKey());

        if (item.hasItemMeta()) {
            ItemMeta meta = item.getItemMeta();
            player.sendMessage("Has custom metadata: Yes");
            player.sendMessage("Has custom name: " + meta.hasDisplayName());
            player.sendMessage("Has lore: " + meta.hasLore());
        }
    }

    private void itemDb(Player player, String[] args) {
        if (args.length != 0) {
            player.sendMessage("Usage: /itemdb");
            return;
        }

        ItemStack item = player.getInventory().getItemInMainHand();

        if (item.getType().isAir()) {
            player.sendMessage("Hold an item first.");
            return;
        }

        NamespacedKey key = item.getType().getKey();

        player.sendMessage("Material: " + item.getType().name());
        player.sendMessage("Namespaced key: " + key);
    }

    private void durability(Player player, String[] args) {
        if (args.length != 0) {
            player.sendMessage("Usage: /durability");
            return;
        }

        ItemStack item = player.getInventory().getItemInMainHand();

        if (item.getType().isAir()) {
            player.sendMessage("Hold an item first.");
            return;
        }

        if (!(item.getItemMeta() instanceof Damageable damageable)) {
            player.sendMessage("This item has no durability.");
            return;
        }

        int maximum = item.getType().getMaxDurability();
        int remaining = maximum - damageable.getDamage();

        player.sendMessage("Durability: " + remaining + "/" + maximum);
    }

    private void clear(Player player, String[] args) {
        if (args.length != 0) {
            player.sendMessage("Usage: /clear");
            return;
        }

        player.getInventory().clear();
        player.sendMessage("Inventory cleared.");
    }

    private void stack(Player player, String[] args) {
        if (args.length != 0) {
            player.sendMessage("Usage: /stack");
            return;
        }

        ItemStack[] contents = player.getInventory().getStorageContents();
        int combined = 0;

        for (int i = 0; i < contents.length; i++) {
            ItemStack first = contents[i];

            if (first == null || first.getType().isAir()) continue;

            for (int j = i + 1; j < contents.length; j++) {
                ItemStack second = contents[j];

                if (second == null || second.getType().isAir()
                        || !first.isSimilar(second)) {
                    continue;
                }

                int space = first.getMaxStackSize() - first.getAmount();
                int transfer = Math.min(space, second.getAmount());

                if (transfer <= 0) continue;

                first.setAmount(first.getAmount() + transfer);
                second.setAmount(second.getAmount() - transfer);
                combined += transfer;

                if (second.getAmount() <= 0) {
                    contents[j] = null;
                }
            }
        }

        player.getInventory().setStorageContents(contents);
        player.sendMessage("Combined " + combined + " items into existing stacks.");
    }

    private void compact(Player player, String[] args, boolean reverse) {
        if (args.length != 1) {
            player.sendMessage("Usage: /" + (reverse ? "uncompact" : "compact") + " <material>");
            return;
        }

        Material input = Material.matchMaterial(args[0]);

        if (input == null) {
            player.sendMessage("Unknown material.");
            return;
        }

        Material source;
        Material result;

        if (reverse) {
            source = input;
            result = COMPACTION.entrySet().stream()
                    .filter(entry -> entry.getValue() == input)
                    .map(Map.Entry::getKey)
                    .findFirst()
                    .orElse(null);
        } else {
            source = input;
            result = COMPACTION.get(input);
        }

        if (result == null) {
            player.sendMessage("That material cannot be "
                    + (reverse ? "uncompacted." : "compacted."));
            return;
        }

        int required = reverse ? 1 : 9;
        int available = count(player, source);
        int conversions = available / required;

        if (conversions < 1) {
            player.sendMessage("You don't have enough " + source + ".");
            return;
        }

        remove(player, source, conversions * required);
        player.getInventory().addItem(new ItemStack(result, conversions));

        player.sendMessage("Converted " + (conversions * required) + " "
                + source + " into " + conversions + " " + result + ".");
    }

    private int count(Player player, Material material) {
        int total = 0;

        for (ItemStack item : player.getInventory().getStorageContents()) {
            if (item != null && item.getType() == material) {
                total += item.getAmount();
            }
        }

        return total;
    }

    private void remove(Player player, Material material, int amount) {
        for (ItemStack item : player.getInventory().getStorageContents()) {
            if (item == null || item.getType() != material) continue;

            int removed = Math.min(amount, item.getAmount());
            item.setAmount(item.getAmount() - removed);
            amount -= removed;

            if (amount <= 0) break;
        }
    }

    private void equip(Player player, String[] args) {
        if (args.length != 0) {
            player.sendMessage("Usage: /equip");
            return;
        }

        ItemStack held = player.getInventory().getItemInMainHand();

        if (held.getType().isAir()) {
            player.sendMessage("Hold an armor item first.");
            return;
        }

        String type = held.getType().name();
        String slot;

        if (type.endsWith("_HELMET") || type.equals("TURTLE_HELMET")) {
            slot = "helmet";
        } else if (type.endsWith("_CHESTPLATE") || type.equals("ELYTRA")) {
            slot = "chestplate";
        } else if (type.endsWith("_LEGGINGS")) {
            slot = "leggings";
        } else if (type.endsWith("_BOOTS")) {
            slot = "boots";
        } else {
            player.sendMessage("That item cannot be equipped as armor.");
            return;
        }

        ItemStack previous = switch (slot) {
            case "helmet" -> player.getInventory().getHelmet();
            case "chestplate" -> player.getInventory().getChestplate();
            case "leggings" -> player.getInventory().getLeggings();
            default -> player.getInventory().getBoots();
        };

        switch (slot) {
            case "helmet" -> player.getInventory().setHelmet(held);
            case "chestplate" -> player.getInventory().setChestplate(held);
            case "leggings" -> player.getInventory().setLeggings(held);
            default -> player.getInventory().setBoots(held);
        }

        player.getInventory().setItemInMainHand(
                previous == null ? new ItemStack(Material.AIR) : previous
        );

        player.sendMessage("Equipped item.");
    }

    private void unequip(Player player, String[] args) {
        if (args.length != 1) {
            player.sendMessage("Usage: /unequip <helmet|chestplate|leggings|boots>");
            return;
        }

        ItemStack item = switch (args[0].toLowerCase(Locale.ROOT)) {
            case "helmet" -> player.getInventory().getHelmet();
            case "chestplate" -> player.getInventory().getChestplate();
            case "leggings" -> player.getInventory().getLeggings();
            case "boots" -> player.getInventory().getBoots();
            default -> null;
        };

        if (item == null || item.getType().isAir()) {
            player.sendMessage("That armor slot is empty.");
            return;
        }

        Map<Integer, ItemStack> leftovers = player.getInventory().addItem(item.clone());

        if (!leftovers.isEmpty()) {
            player.sendMessage("Make room in your inventory first.");
            return;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "helmet" -> player.getInventory().setHelmet(null);
            case "chestplate" -> player.getInventory().setChestplate(null);
            case "leggings" -> player.getInventory().setLeggings(null);
            case "boots" -> player.getInventory().setBoots(null);
        }

        player.sendMessage("Unequipped armor.");
    }

    private void enderChest(Player player, String[] args) {
        if (args.length != 0) {
            player.sendMessage("Usage: /enderchest");
            return;
        }

        player.openInventory(player.getEnderChest());
    }

    private void inspect(Player player, String[] args, boolean ender) {
        if (args.length != 1) {
            player.sendMessage("Usage: /" + (ender ? "endersee" : "invsee") + " <player>");
            return;
        }

        Player target = Bukkit.getPlayerExact(args[0]);

        if (target == null) {
            player.sendMessage("That player is not online.");
            return;
        }

        if (ender) {
            player.openInventory(target.getEnderChest());
        } else {
            player.openInventory(target.getInventory());
        }
    }

    private void recipe(Player player, String[] args) {
        if (args.length != 1) {
            player.sendMessage("Usage: /recipe <material>");
            return;
        }

        Material material = Material.matchMaterial(args[0]);

        if (material == null || !material.isItem()) {
            player.sendMessage("Unknown item material.");
            return;
        }

        List<Recipe> matches = Bukkit.getRecipesFor(new ItemStack(material));

        if (matches.isEmpty()) {
            player.sendMessage("No recipes found for " + material + ".");
            return;
        }

        player.sendMessage("Recipes producing " + material + ":");

        for (int i = 0; i < Math.min(matches.size(), 10); i++) {
            ItemStack result = matches.get(i).getResult();
            player.sendMessage("- " + result.getAmount() + "x " + result.getType());
        }
    }

    private void recipes(Player player, String[] args) {
        if (args.length != 0) {
            player.sendMessage("Usage: /recipes");
            return;
        }

        player.sendMessage("Use /recipe <material> to inspect recipes for an item.");
    }

    private void inventoryInfo(Player player, String[] args) {
        if (args.length != 0) {
            player.sendMessage("Usage: /invinfo");
            return;
        }

        int occupied = 0;
        int items = 0;

        for (ItemStack item : player.getInventory().getStorageContents()) {
            if (item == null || item.getType().isAir()) continue;
            occupied++;
            items += item.getAmount();
        }

        player.sendMessage("Inventory slots used: " + occupied + "/36");
        player.sendMessage("Total item count: " + items);
        player.sendMessage("Free slots: " + (36 - occupied));
    }

    private void armor(Player player, String[] args) {
        if (args.length != 0) {
            player.sendMessage("Usage: /armor");
            return;
        }

        sendArmor(player, "Helmet", player.getInventory().getHelmet());
        sendArmor(player, "Chestplate", player.getInventory().getChestplate());
        sendArmor(player, "Leggings", player.getInventory().getLeggings());
        sendArmor(player, "Boots", player.getInventory().getBoots());
    }

    private void sendArmor(Player player, String slot, ItemStack item) {
        player.sendMessage(slot + ": "
                + (item == null || item.getType().isAir()
                ? "Empty"
                : item.getType() + " x" + item.getAmount()));
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender,
            Command command,
            String alias,
            String[] args
    ) {
        if (!(sender instanceof Player player)
                || !player.hasPermission("ssmp.inventory." + command.getName())) {
            return List.of();
        }

        String name = command.getName().toLowerCase(Locale.ROOT);

        if ((name.equals("invsee") || name.equals("endersee"))
                && args.length == 1) {
            return Bukkit.getOnlinePlayers().stream()
                    .map(Player::getName)
                    .filter(playerName -> playerName.toLowerCase(Locale.ROOT)
                            .startsWith(args[0].toLowerCase(Locale.ROOT)))
                    .toList();
        }

        if ((name.equals("compact") || name.equals("uncompact")
                || name.equals("recipe")) && args.length == 1) {
            return Arrays.stream(Material.values())
                    .filter(Material::isItem)
                    .map(material -> material.name().toLowerCase(Locale.ROOT))
                    .filter(material -> material.startsWith(args[0].toLowerCase(Locale.ROOT)))
                    .limit(100)
                    .toList();
        }

        if (name.equals("lore") && args.length == 1) {
            return List.of("add", "set", "remove").stream()
                    .filter(value -> value.startsWith(args[0].toLowerCase(Locale.ROOT)))
                    .toList();
        }

        if (name.equals("unequip") && args.length == 1) {
            return List.of("helmet", "chestplate", "leggings", "boots").stream()
                    .filter(value -> value.startsWith(args[0].toLowerCase(Locale.ROOT)))
                    .toList();
        }

        return List.of();
    }
}
