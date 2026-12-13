
package org.siddharth.ssmp.mechanics;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.configuration.file.YamlConfiguration;
import org.siddharth.ssmp.SiddysSimplePlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class HomeSystem implements Listener {

    private static final int HOMES_PER_PAGE = 8;

    private final SiddysSimplePlugin plugin;
    private final File homesFile;
    private final YamlConfiguration homesData;

    public HomeSystem(SiddysSimplePlugin plugin) {
        this.plugin = plugin;

        File folder = new File(plugin.getDataFolder(), "homes");

        if (!folder.exists() && !folder.mkdirs()) {
            throw new IllegalStateException("Failed to create homes directory.");
        }

        homesFile = new File(folder, "homes.yml");

        if (!homesFile.exists()) {
            try {
                if (!homesFile.createNewFile()) {
                    throw new IOException("Could not create homes.yml.");
                }
            } catch (IOException e) {
                throw new IllegalStateException("Failed to create homes.yml.", e);
            }
        }

        homesData = YamlConfiguration.loadConfiguration(homesFile);
    }

    public boolean isEnabled() {
        return plugin.getConfig().getBoolean("modules.homes.enabled", true);
    }

    public int getMaxHomes(Player player) {
        return plugin.getConfig().getInt("modules.homes.max-homes", 3);
    }

    public boolean setHome(Player player, String name) {
        if (!isEnabled() || player == null || name == null) {
            return false;
        }

        name = name.toLowerCase();
        UUID uuid = player.getUniqueId();
        String base = "players." + uuid + ".homes." + name;

        if (!homesData.contains(base)
                && getHomeCount(player) >= getMaxHomes(player)) {
            return false;
        }

        Location location = player.getLocation();

        homesData.set(base + ".world", location.getWorld().getName());
        homesData.set(base + ".x", location.getX());
        homesData.set(base + ".y", location.getY());
        homesData.set(base + ".z", location.getZ());
        homesData.set(base + ".yaw", location.getYaw());
        homesData.set(base + ".pitch", location.getPitch());

        save();
        return true;
    }

    public boolean deleteHome(Player player, String name) {
        if (player == null || name == null) return false;

        String path = "players." + player.getUniqueId()
                + ".homes." + name.toLowerCase();

        if (!homesData.contains(path)) return false;

        homesData.set(path, null);
        save();

        return true;
    }

    public boolean teleportHome(Player player, String name) {
        if (player == null || name == null) return false;

        String path = "players." + player.getUniqueId()
                + ".homes." + name.toLowerCase();

        if (!homesData.contains(path)) return false;

        String worldName = homesData.getString(path + ".world");

        if (worldName == null) return false;

        if (Bukkit.getWorld(worldName) == null) return false;

        Location location = new Location(
                Bukkit.getWorld(worldName),
                homesData.getDouble(path + ".x"),
                homesData.getDouble(path + ".y"),
                homesData.getDouble(path + ".z"),
                (float) homesData.getDouble(path + ".yaw"),
                (float) homesData.getDouble(path + ".pitch")
        );

        return player.teleport(location);
    }

    public int getHomeCount(Player player) {
        if (player == null) return 0;

        String path = "players." + player.getUniqueId() + ".homes";

        if (homesData.getConfigurationSection(path) == null) return 0;

        return homesData.getConfigurationSection(path)
                .getKeys(false).size();
    }

    public List<String> getHomes(Player player) {
        List<String> homes = new ArrayList<>();

        if (player == null) return homes;

        String path = "players." + player.getUniqueId() + ".homes";

        if (homesData.getConfigurationSection(path) == null) {
            return homes;
        }

        homes.addAll(homesData.getConfigurationSection(path).getKeys(false));

        return homes;
    }

    // Home icons

    public boolean setHomeIcon(Player player, String name, Material material) {
        if (player == null || name == null || material == null) return false;
        if (!material.isItem() || material.isAir()) return false;

        String path = "players." + player.getUniqueId()
                + ".homes." + name.toLowerCase();

        if (!homesData.contains(path)) return false;

        homesData.set(path + ".icon", material.name());
        save();

        return true;
    }

    public Material getHomeIcon(Player player, String name) {
        if (player == null || name == null) return Material.ENDER_EYE;

        String path = "players." + player.getUniqueId()
                + ".homes." + name.toLowerCase() + ".icon";

        Material material = Material.matchMaterial(
                homesData.getString(path, "ENDER_EYE")
        );

        if (material == null || !material.isItem() || material.isAir()) {
            return Material.ENDER_EYE;
        }

        return material;
    }

    // GUI

    public void openGUI(Player player) {
        openGUI(player, 0);
    }

    private void openGUI(Player player, int page) {
        if (player == null) return;

        List<String> homes = getHomes(player);

        int totalPages = Math.max(1,
                (int) Math.ceil((double) homes.size() / HOMES_PER_PAGE));

        page = Math.max(0, Math.min(page, totalPages - 1));

        int start = page * HOMES_PER_PAGE;
        int end = Math.min(start + HOMES_PER_PAGE, homes.size());

        List<DialogBody> bodies = new ArrayList<>();
        List<ActionButton> buttons = new ArrayList<>();

        bodies.add(DialogBody.plainMessage(
                Component.text(
                        "Your homes: " + homes.size() + "/" + getMaxHomes(player),
                        NamedTextColor.GRAY
                )
        ));

        if (homes.isEmpty()) {
            bodies.add(DialogBody.plainMessage(
                    Component.text(
                            "You haven't created any homes yet.\nUse /sethome <name> to create one.",
                            NamedTextColor.YELLOW
                    )
            ));
        }

        for (int i = start; i < end; i++) {
            String home = homes.get(i);
            Material icon = getHomeIcon(player, home);

            bodies.add(DialogBody.item(
                    new ItemStack(icon),
                    DialogBody.plainMessage(
                            Component.text(home, NamedTextColor.AQUA)
                    ),
                    false,
                    true,
                    16,
                    16
            ));

            int finalPage = page;
            buttons.add(createButton(
                    player,
                    home,
                    () -> openHomeDetails(player, home, finalPage)
            ));
        }

        if (page > 0) {
            int previousPage = page - 1;

            buttons.add(createButton(
                    player,
                    "Previous Page",
                    () -> openGUI(player, previousPage)
            ));
        }

        if (page < totalPages - 1) {
            int nextPage = page + 1;

            buttons.add(createButton(
                    player,
                    "Next Page",
                    () -> openGUI(player, nextPage)
            ));
        }

        buttons.add(createButton(
                player,
                "Close",
                player::closeDialog
        ));

        showDialog(
                player,
                "Your Homes",
                "Manage and visit your saved locations.",
                bodies,
                buttons
        );
    }

    private void openHomeDetails(Player player, String home, int page) {
        if (player == null) return;

        Material icon = getHomeIcon(player, home);

        List<DialogBody> bodies = List.of(
                DialogBody.item(
                        new ItemStack(icon),
                        DialogBody.plainMessage(
                                Component.text(home, NamedTextColor.AQUA)
                        ),
                        false,
                        true,
                        16,
                        16
                ),
                DialogBody.plainMessage(
                        Component.text(
                                "What would you like to do with this home?",
                                NamedTextColor.GRAY
                        )
                )
        );

        List<ActionButton> buttons = new ArrayList<>();

        buttons.add(createButton(
                player,
                "Teleport",
                () -> {
                    if (teleportHome(player, home)) {
                        player.sendMessage(
                                Component.text(
                                        "Teleported to home '" + home + "'.",
                                        NamedTextColor.GREEN
                                )
                        );
                        player.closeDialog();
                    } else {
                        player.sendMessage(
                                Component.text(
                                        "Could not teleport to this home.",
                                        NamedTextColor.RED
                                )
                        );
                    }
                }
        ));

        buttons.add(createButton(
                player,
                "Delete",
                () -> confirmDelete(player, home, page)
        ));

        buttons.add(createButton(
                player,
                "Back",
                () -> openGUI(player, page)
        ));

        showDialog(
                player,
                "Home: " + home,
                "Home management",
                bodies,
                buttons
        );
    }

    private void confirmDelete(Player player, String home, int page) {
        List<ActionButton> buttons = new ArrayList<>();

        buttons.add(createButton(
                player,
                "Confirm Delete",
                () -> {
                    if (deleteHome(player, home)) {
                        player.sendMessage(
                                Component.text(
                                        "Deleted home '" + home + "'.",
                                        NamedTextColor.RED
                                )
                        );
                    }

                    openGUI(player, page);
                }
        ));

        buttons.add(createButton(
                player,
                "Cancel",
                () -> openHomeDetails(player, home, page)
        ));

        showDialog(
                player,
                "Delete Home",
                "Are you sure you want to delete '" + home + "'?",
                List.of(),
                buttons
        );
    }

    private ActionButton createButton(
            Player player,
            String label,
            Runnable action
    ) {
        return ActionButton.builder(Component.text(label))
                .width(200)
                .action(createAction(player, action))
                .build();
    }

    private DialogAction createAction(Player player, Runnable action) {
        UUID uuid = player.getUniqueId();

        return DialogAction.customClick(
                (response, audience) -> {
                    if (!(audience instanceof Player clicker)) return;
                    if (!clicker.getUniqueId().equals(uuid)) return;

                    action.run();
                },
                ClickCallback.Options.builder()
                        .uses(1)
                        .build()
        );
    }

    private void showDialog(
            Player player,
            String title,
            String description,
            List<DialogBody> bodies,
            List<ActionButton> buttons
    ) {
        List<DialogBody> dialogBodies = new ArrayList<>(bodies);

        if (!description.isBlank()) {
            dialogBodies.add(0, DialogBody.plainMessage(
                    Component.text(description, NamedTextColor.GRAY)
            ));
        }

        Dialog dialog = Dialog.create(builder -> builder
                .empty()
                .base(
                        DialogBase.builder(
                                        Component.text(title, NamedTextColor.GOLD)
                                )
                                .canCloseWithEscape(true)
                                .body(dialogBodies)
                                .build()
                )
                .type(DialogType.multiAction(buttons, null, 2))
        );

        player.showDialog(dialog);
    }

    private void save() {
        try {
            homesData.save(homesFile);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to save homes.yml.", e);
        }
    }
}
