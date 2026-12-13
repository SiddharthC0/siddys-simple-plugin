package org.siddharth.ssmp.mechanics;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.siddharth.ssmp.SiddysSimplePlugin;
import org.siddharth.ssmp.util.CoreUtilMethods;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class KitSystem {

    private final SiddysSimplePlugin plugin;
    private final CoreUtilMethods core;
    private FileConfiguration config;
    private FileConfiguration cooldowns;

    public enum KitResult {
        SUCCESS,
        NOT_FOUND,
        NO_PERMISSION,
        COOLDOWN,
        DISABLED
    }

    public KitSystem(SiddysSimplePlugin plugin) {
        this.plugin = plugin;
        this.core = plugin.getCore();
        load();
    }


    private void generateDefaultKits() {
        boolean changed = false;

        changed |= addDefaultKit("starter", "Starter Kit", "CHEST",
                List.of("&7Your first adventure begins here."),
                86400,
                new ItemStack[] {
                        new ItemStack(Material.STONE_SWORD),
                        new ItemStack(Material.STONE_PICKAXE),
                        new ItemStack(Material.STONE_AXE),
                        new ItemStack(Material.BREAD, 16)
                });

        changed |= addDefaultKit("miner", "Miner Kit", "IRON_PICKAXE",
                List.of("&7Everything you need underground."),
                43200,
                new ItemStack[] {
                        new ItemStack(Material.IRON_PICKAXE),
                        new ItemStack(Material.IRON_SHOVEL),
                        new ItemStack(Material.TORCH, 32),
                        new ItemStack(Material.COOKED_BEEF, 16)
                });

        changed |= addDefaultKit("farmer", "Farmer Kit", "IRON_HOE",
                List.of("&7Grow your own fortune."),
                43200,
                new ItemStack[] {
                        new ItemStack(Material.IRON_HOE),
                        new ItemStack(Material.WHEAT_SEEDS, 32),
                        new ItemStack(Material.CARROT, 16),
                        new ItemStack(Material.POTATO, 16)
                });

        changed |= addDefaultKit("builder", "Builder Kit", "BRICKS",
                List.of("&7For builders and architects."),
                86400,
                new ItemStack[] {
                        new ItemStack(Material.BRICKS, 64),
                        new ItemStack(Material.OAK_PLANKS, 64),
                        new ItemStack(Material.GLASS, 32),
                        new ItemStack(Material.TORCH, 32)
                });

        changed |= addDefaultKit("archer", "Archer Kit", "BOW",
                List.of("&7Strike from a distance."),
                86400,
                new ItemStack[] {
                        new ItemStack(Material.BOW),
                        new ItemStack(Material.ARROW, 64),
                        new ItemStack(Material.LEATHER_HELMET),
                        new ItemStack(Material.LEATHER_CHESTPLATE)
                });

        changed |= addDefaultKit("warrior", "Warrior Kit", "IRON_SWORD",
                List.of("&7Prepare for battle."),
                172800,
                new ItemStack[] {
                        new ItemStack(Material.IRON_SWORD),
                        new ItemStack(Material.SHIELD),
                        new ItemStack(Material.IRON_HELMET),
                        new ItemStack(Material.IRON_CHESTPLATE),
                        new ItemStack(Material.IRON_LEGGINGS),
                        new ItemStack(Material.IRON_BOOTS)
                });

        changed |= addDefaultKit("fisherman", "Fisherman Kit", "FISHING_ROD",
                List.of("&7The sea is yours to explore."),
                43200,
                new ItemStack[] {
                        new ItemStack(Material.FISHING_ROD),
                        new ItemStack(Material.OAK_BOAT),
                        new ItemStack(Material.COOKED_COD, 16)
                });

        changed |= addDefaultKit("explorer", "Explorer Kit", "COMPASS",
                List.of("&7For those who wander."),
                86400,
                new ItemStack[] {
                        new ItemStack(Material.COMPASS),
                        new ItemStack(Material.MAP),
                        new ItemStack(Material.COOKED_BEEF, 32),
                        new ItemStack(Material.TORCH, 32)
                });

        changed |= addDefaultKit("enchanter", "Enchanter Kit", "ENCHANTING_TABLE",
                List.of("&7Unlock the power of enchantments."),
                172800,
                new ItemStack[] {
                        new ItemStack(Material.ENCHANTING_TABLE),
                        new ItemStack(Material.LAPIS_LAZULI, 32),
                        new ItemStack(Material.BOOK, 16),
                        new ItemStack(Material.EXPERIENCE_BOTTLE, 16)
                });

        changed |= addDefaultKit("elite", "Elite Kit", "DIAMOND_SWORD",
                List.of("&7A powerful collection of equipment."),
                604800,
                new ItemStack[] {
                        new ItemStack(Material.DIAMOND_SWORD),
                        new ItemStack(Material.DIAMOND_PICKAXE),
                        new ItemStack(Material.DIAMOND_HELMET),
                        new ItemStack(Material.DIAMOND_CHESTPLATE),
                        new ItemStack(Material.DIAMOND_LEGGINGS),
                        new ItemStack(Material.DIAMOND_BOOTS),
                        new ItemStack(Material.GOLDEN_APPLE, 4)
                });

        if (changed) {
            core.saveConfig("kits", config);
        }
    }

    private boolean addDefaultKit(
            String id,
            String displayName,
            String icon,
            List<String> description,
            int cooldown,
            ItemStack[] items
    ) {
        String path = "kits." + id;

        if (config.contains(path)) {
            return false;
        }

        config.set(path + ".display-name", displayName);
        config.set(path + ".icon", icon);
        config.set(path + ".description", description);
        config.set(path + ".cooldown", cooldown);

        for (int i = 0; i < items.length; i++) {
            config.set(path + ".items." + i, items[i]);
        }

        registerKitPermission(id);
        return true;
    }


    public void load() {
        config = core.getConfig("kits");
        cooldowns = core.getConfig("kit-cooldowns");

        config.addDefault("settings.enabled", true);
        config.addDefault("settings.default-cooldown", 86400);
        config.addDefault("settings.gui-title", "&8SSMP | Kits");
        config.options().copyDefaults(true);

        generateDefaultKits();

        core.saveConfig("kits", config);

        ConfigurationSection section = config.getConfigurationSection("kits");

        if (section != null) {
            for (String name : section.getKeys(false)) {
                registerKitPermission(name);
            }
        }
    }

    public void reload() {
        load();
    }

    public boolean createKit(Player player, String name) {
        return createKit(player, name, name);
    }

    public boolean createKit(Player player, String name, String displayName) {
        name = normalize(name);

        if (!isValidName(name) || config.contains("kits." + name)) {
            return false;
        }

        PlayerInventory inventory = player.getInventory();
        String path = "kits." + name;

        config.set(path + ".display-name", displayName);
        config.set(path + ".icon", "CHEST");
        config.set(path + ".cooldown", config.getInt("settings.default-cooldown", 86400));
        config.set(path + ".description", List.of("&7A custom SSMP kit."));
        config.set(path + ".items", null);
        config.set(path + ".armor", null);
        config.set(path + ".offhand", null);

        for (int slot = 0; slot < inventory.getStorageContents().length; slot++) {
            ItemStack item = inventory.getItem(slot);

            if (item != null && !item.getType().isAir()) {
                config.set(path + ".items." + slot, item.clone());
            }
        }

        ItemStack[] armor = inventory.getArmorContents();

        for (int slot = 0; slot < armor.length; slot++) {
            if (armor[slot] != null && !armor[slot].getType().isAir()) {
                config.set(path + ".armor." + slot, armor[slot].clone());
            }
        }

        ItemStack offhand = inventory.getItemInOffHand();

        if (offhand != null && !offhand.getType().isAir()) {
            config.set(path + ".offhand", offhand.clone());
        }

        core.saveConfig("kits", config);
        registerKitPermission(name);

        return true;
    }

    public boolean deleteKit(String name) {
        name = normalize(name);

        if (!config.contains("kits." + name)) {
            return false;
        }

        config.set("kits." + name, null);
        core.saveConfig("kits", config);

        String permissionName = getKitPermission(name);
        Permission permission = Bukkit.getPluginManager().getPermission(permissionName);

        if (permission != null) {
            Bukkit.getPluginManager().removePermission(permission);
        }

        return true;
    }

    public boolean editKit(Player player, String name) {
        name = normalize(name);

        if (!config.contains("kits." + name)) {
            return false;
        }

        config.set("kits." + name + ".items", null);
        config.set("kits." + name + ".armor", null);
        config.set("kits." + name + ".offhand", null);

        PlayerInventory inventory = player.getInventory();

        for (int slot = 0; slot < inventory.getStorageContents().length; slot++) {
            ItemStack item = inventory.getItem(slot);

            if (item != null && !item.getType().isAir()) {
                config.set("kits." + name + ".items." + slot, item.clone());
            }
        }

        ItemStack[] armor = inventory.getArmorContents();

        for (int slot = 0; slot < armor.length; slot++) {
            if (armor[slot] != null && !armor[slot].getType().isAir()) {
                config.set("kits." + name + ".armor." + slot, armor[slot].clone());
            }
        }

        ItemStack offhand = inventory.getItemInOffHand();

        if (offhand != null && !offhand.getType().isAir()) {
            config.set("kits." + name + ".offhand", offhand.clone());
        }

        core.saveConfig("kits", config);
        return true;
    }

    public KitResult giveKit(Player player, String name) {
        return giveKit(player, name, false, false);
    }

    public KitResult giveKit(Player player, String name, boolean bypassCooldown, boolean bypassPermission) {
        name = normalize(name);
        String path = "kits." + name;

        if (!config.getBoolean("settings.enabled", true)) {
            return KitResult.DISABLED;
        }

        if (!config.contains(path)) {
            return KitResult.NOT_FOUND;
        }

        if (!bypassPermission && !canUseKit(player, name)) {
            return KitResult.NO_PERMISSION;
        }

        if (!bypassCooldown && getRemainingCooldown(player, name) > 0) {
            return KitResult.COOLDOWN;
        }

        ConfigurationSection items = config.getConfigurationSection(path + ".items");

        if (items != null) {
            for (String slot : items.getKeys(false)) {
                ItemStack item = config.getItemStack(path + ".items." + slot);

                if (item != null && !item.getType().isAir()) {
                    giveItem(player, item);
                }
            }
        }

        ConfigurationSection armor = config.getConfigurationSection(path + ".armor");

        if (armor != null) {
            for (String slot : armor.getKeys(false)) {
                ItemStack item = config.getItemStack(path + ".armor." + slot);

                if (item != null && !item.getType().isAir()) {
                    giveItem(player, item);
                }
            }
        }

        ItemStack offhand = config.getItemStack(path + ".offhand");

        if (offhand != null && !offhand.getType().isAir()) {
            giveItem(player, offhand);
        }

        if (!bypassCooldown) {
            cooldowns.set(
                    "cooldowns." + player.getUniqueId() + "." + name,
                    System.currentTimeMillis()
            );

            core.saveConfig("kit-cooldowns", cooldowns);
        }

        return KitResult.SUCCESS;
    }

    private void giveItem(Player player, ItemStack item) {
        var leftovers = player.getInventory().addItem(item.clone());

        for (ItemStack leftover : leftovers.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), leftover);
        }
    }

    public boolean canUseKit(Player player, String name) {
        return player.isOp() || (
                player.hasPermission("ssmp.kits.use")
                        && player.hasPermission(getKitPermission(name))
        );
    }

    public void registerKitPermission(String name) {
        String permissionName = getKitPermission(name);

        if (Bukkit.getPluginManager().getPermission(permissionName) == null) {
            Bukkit.getPluginManager().addPermission(
                    new Permission(permissionName, PermissionDefault.FALSE)
            );
        }
    }

    public String getKitPermission(String name) {
        return "ssmp.kits.kit." + normalize(name);
    }

    public long getRemainingCooldown(Player player, String name) {
        long lastUsed = cooldowns.getLong(
                "cooldowns." + player.getUniqueId() + "." + normalize(name),
                0
        );

        long cooldown = getCooldown(name) * 1000L;
        long remaining = cooldown - (System.currentTimeMillis() - lastUsed);

        return Math.max(0, remaining / 1000L);
    }

    public long getCooldown(String name) {
        return config.getLong(
                "kits." + normalize(name) + ".cooldown",
                config.getLong("settings.default-cooldown", 86400)
        );
    }

    public String getDisplayName(String name) {
        return config.getString(
                "kits." + normalize(name) + ".display-name",
                name
        );
    }

    public String getIcon(String name) {
        return config.getString(
                "kits." + normalize(name) + ".icon",
                "CHEST"
        );
    }

    public List<String> getDescription(String name) {
        return config.getStringList(
                "kits." + normalize(name) + ".description"
        );
    }

    public List<String> getKitNames() {
        ConfigurationSection section = config.getConfigurationSection("kits");

        if (section == null) {
            return new ArrayList<>();
        }

        List<String> names = new ArrayList<>(section.getKeys(false));
        Collections.sort(names);

        return names;
    }

    public boolean exists(String name) {
        return config.contains("kits." + normalize(name));
    }

    public boolean isValidName(String name) {
        return name != null && name.matches("[a-z0-9_-]{1,32}");
    }

    public boolean isEnabled() {
        return config.getBoolean("settings.enabled", true);
    }

    private String normalize(String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}