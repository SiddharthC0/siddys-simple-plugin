package org.siddharth.ssmp.mechanics;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import org.siddharth.ssmp.SiddysSimplePlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class WarpSystem {

    private static final int WARPS_PER_PAGE = 8;
    private static final String DELETE_PERMISSION = "ssmp.warps.delete";

    private final SiddysSimplePlugin plugin;
    private final File warpsFile;
    private YamlConfiguration warpsData;

    public WarpSystem(SiddysSimplePlugin plugin) {
        this.plugin = plugin;

        File folder = new File(plugin.getDataFolder(), "warps");

        if (!folder.exists() && !folder.mkdirs()) {
            throw new RuntimeException("Failed to create warps folder.");
        }

        warpsFile = new File(folder, "warps.yml");

        if (!warpsFile.exists()) {
            try {
                if (!warpsFile.createNewFile()) {
                    throw new IOException("Could not create warps.yml.");
                }
            } catch (IOException e) {
                throw new RuntimeException("Failed to create warps.yml.", e);
            }
        }

        reload();
    }

    public boolean isEnabled() {
        return plugin.getConfig().getBoolean("modules.warps.enabled", true);
    }

    public void reload() {
        warpsData = YamlConfiguration.loadConfiguration(warpsFile);
    }

    public boolean setWarp(String name, Location location) {
        if (!isEnabled() || name == null || location == null
                || location.getWorld() == null) {
            return false;
        }

        name = name.trim().toLowerCase(Locale.ROOT);

        if (name.isEmpty() || name.contains(".")) {
            return false;
        }

        String path = "warps." + name;

        warpsData.set(path + ".world", location.getWorld().getName());
        warpsData.set(path + ".x", location.getX());
        warpsData.set(path + ".y", location.getY());
        warpsData.set(path + ".z", location.getZ());
        warpsData.set(path + ".yaw", location.getYaw());
        warpsData.set(path + ".pitch", location.getPitch());

        save();
        return true;
    }

    public boolean deleteWarp(String name) {
        if (!isEnabled() || name == null || name.isBlank()
                || name.contains(".")) {
            return false;
        }

        String path = "warps." + name.trim().toLowerCase(Locale.ROOT);

        if (!warpsData.contains(path)) {
            return false;
        }

        warpsData.set(path, null);
        save();
        return true;
    }

    public boolean teleportWarp(Player player, String name) {
        if (!isEnabled() || player == null || name == null
                || name.isBlank() || name.contains(".")) {
            return false;
        }

        String path = "warps." + name.trim().toLowerCase(Locale.ROOT);

        if (!warpsData.contains(path)) {
            return false;
        }

        String worldName = warpsData.getString(path + ".world");

        if (worldName == null) {
            return false;
        }

        World world = Bukkit.getWorld(worldName);

        if (world == null) {
            return false;
        }

        Location location = new Location(
                world,
                warpsData.getDouble(path + ".x"),
                warpsData.getDouble(path + ".y"),
                warpsData.getDouble(path + ".z"),
                (float) warpsData.getDouble(path + ".yaw"),
                (float) warpsData.getDouble(path + ".pitch")
        );

        return player.teleport(location);
    }

    public List<String> getWarps() {
        List<String> warps = new ArrayList<>();

        ConfigurationSection section =
                warpsData.getConfigurationSection("warps");

        if (section == null) {
            return warps;
        }

        warps.addAll(section.getKeys(false));
        warps.sort(String.CASE_INSENSITIVE_ORDER);

        return warps;
    }

    public void openGUI(Player player) {
        openGUI(player, 0);
    }

    private void openGUI(Player player, int requestedPage) {
        if (!isEnabled()) {
            player.sendMessage(
                    Component.text("Warps are disabled.", NamedTextColor.RED)
            );
            return;
        }

        List<String> warps = getWarps();

        int totalPages = Math.max(
                1,
                (int) Math.ceil((double) warps.size() / WARPS_PER_PAGE)
        );

        int page = Math.max(0, Math.min(requestedPage, totalPages - 1));
        int start = page * WARPS_PER_PAGE;
        int end = Math.min(start + WARPS_PER_PAGE, warps.size());

        List<DialogBody> body = new ArrayList<>();

        body.add(DialogBody.plainMessage(
                Component.text(
                        "Available warps: " + warps.size(),
                        NamedTextColor.GRAY
                )
        ));

        body.add(DialogBody.plainMessage(
                Component.text(
                        "Select a destination to view its details.",
                        NamedTextColor.DARK_GRAY
                )
        ));

        List<ActionButton> buttons = new ArrayList<>();

        for (int i = start; i < end; i++) {
            String warp = warps.get(i);

            buttons.add(createButton(
                    warp,
                    "View warp details",
                    player.getUniqueId(),
                    "details:" + warp
            ));
        }

        if (warps.isEmpty()) {
            body.add(DialogBody.plainMessage(
                    Component.text(
                            "No warps have been created yet.",
                            NamedTextColor.YELLOW
                    )
            ));
        }

        if (page > 0) {
            buttons.add(createButton(
                    "Previous Page",
                    "Go to the previous page",
                    player.getUniqueId(),
                    "page:" + (page - 1)
            ));
        }

        if (page < totalPages - 1) {
            buttons.add(createButton(
                    "Next Page",
                    "Go to the next page",
                    player.getUniqueId(),
                    "page:" + (page + 1)
            ));
        }

        buttons.add(createButton(
                "Close",
                "Close this menu",
                player.getUniqueId(),
                "close"
        ));

        showDialog(
                player,
                "SSMP | Warps",
                "Choose your destination.",
                body,
                buttons
        );
    }

    private void openWarpDetails(Player player, String warp) {
        String path = "warps." + warp;

        if (!warpsData.contains(path)) {
            player.sendMessage(
                    Component.text("That warp no longer exists.", NamedTextColor.RED)
            );
            openGUI(player);
            return;
        }

        String world = warpsData.getString(path + ".world", "Unknown");

        // floor, so negative coordinates show the correct block
        int x = (int) Math.floor(warpsData.getDouble(path + ".x"));
        int y = (int) Math.floor(warpsData.getDouble(path + ".y"));
        int z = (int) Math.floor(warpsData.getDouble(path + ".z"));

        List<DialogBody> body = List.of(
                DialogBody.plainMessage(
                        Component.text(warp, NamedTextColor.AQUA)
                ),
                DialogBody.plainMessage(
                        Component.text("World: " + world, NamedTextColor.GRAY)
                ),
                DialogBody.plainMessage(
                        Component.text(
                                "Coordinates: " + x + ", " + y + ", " + z,
                                NamedTextColor.GRAY
                        )
                )
        );

        List<ActionButton> buttons = new ArrayList<>();

        buttons.add(createButton(
                "Teleport",
                "Travel to this warp",
                player.getUniqueId(),
                "teleport:" + warp
        ));

        if (player.hasPermission(DELETE_PERMISSION)) {
            buttons.add(createButton(
                    "Delete",
                    "Remove this warp",
                    player.getUniqueId(),
                    "confirm-delete:" + warp
            ));
        }

        buttons.add(createButton(
                "Back",
                "Return to the warp list",
                player.getUniqueId(),
                "back"
        ));

        showDialog(
                player,
                "Warp Details",
                "Destination information",
                body,
                buttons
        );
    }

    private void confirmDelete(Player player, String warp) {
        List<DialogBody> body = List.of(
                DialogBody.plainMessage(
                        Component.text(
                                "Are you sure you want to delete '" + warp + "'?",
                                NamedTextColor.RED
                        )
                ),
                DialogBody.plainMessage(
                        Component.text(
                                "This action cannot be undone.",
                                NamedTextColor.GRAY
                        )
                )
        );

        List<ActionButton> buttons = List.of(
                createButton(
                        "Yes, delete",
                        "Permanently delete this warp",
                        player.getUniqueId(),
                        "delete:" + warp
                ),
                createButton(
                        "Cancel",
                        "Return to warp details",
                        player.getUniqueId(),
                        "details:" + warp
                )
        );

        showDialog(
                player,
                "Confirm Deletion",
                "Delete warp?",
                body,
                buttons
        );
    }

    private ActionButton createButton(
            String label,
            String tooltip,
            UUID playerId,
            String action
    ) {
        return ActionButton.builder(Component.text(label))
                .tooltip(Component.text(tooltip))
                .width(200)
                .action(createAction(playerId, action))
                .build();
    }

    private DialogAction createAction(UUID playerId, String action) {
        return DialogAction.customClick(
                (response, audience) -> {
                    Player player = Bukkit.getPlayer(playerId);

                    if (player == null || !player.isOnline()) {
                        return;
                    }

                    if (action.startsWith("page:")) {
                        openGUI(player, Integer.parseInt(
                                action.substring("page:".length())
                        ));
                    } else if (action.startsWith("details:")) {
                        openWarpDetails(
                                player,
                                action.substring("details:".length())
                        );
                    } else if (action.startsWith("teleport:")) {
                        String warp = action.substring("teleport:".length());

                        if (teleportWarp(player, warp)) {
                            player.sendMessage(
                                    Component.text(
                                            "Teleported to " + warp + ".",
                                            NamedTextColor.GREEN
                                    )
                            );
                        } else {
                            player.sendMessage(
                                    Component.text(
                                            "Could not teleport to that warp.",
                                            NamedTextColor.RED
                                    )
                            );
                        }
                    } else if (action.startsWith("confirm-delete:")) {
                        confirmDelete(
                                player,
                                action.substring("confirm-delete:".length())
                        );
                    } else if (action.startsWith("delete:")) {
                        String warp = action.substring("delete:".length());

                        if (player.hasPermission(DELETE_PERMISSION)
                                && deleteWarp(warp)) {
                            player.sendMessage(
                                    Component.text(
                                            "Deleted warp " + warp + ".",
                                            NamedTextColor.GREEN
                                    )
                            );
                        } else {
                            player.sendMessage(
                                    Component.text(
                                            "Could not delete that warp.",
                                            NamedTextColor.RED
                                    )
                            );
                        }

                        openGUI(player);
                    } else if (action.equals("back")) {
                        openGUI(player);
                    }
                },
                ClickCallback.Options.builder().build()
        );
    }

    private void showDialog(
            Player player,
            String title,
            String description,
            List<DialogBody> body,
            List<ActionButton> buttons
    ) {
        List<DialogBody> fullBody = new ArrayList<>();

        fullBody.add(DialogBody.plainMessage(
                Component.text(description, NamedTextColor.GRAY)
        ));
        fullBody.addAll(body);

        Dialog dialog = Dialog.create(builder -> builder.empty()
                .base(
                        DialogBase.builder(Component.text(title))
                                .body(fullBody)
                                .canCloseWithEscape(true)
                                .build()
                )
                .type(DialogType.multiAction(buttons, null, 2))
        );

        player.showDialog(dialog);
    }

    private void save() {
        try {
            warpsData.save(warpsFile);
        } catch (IOException e) {
            plugin.getLogger().severe(
                    "Failed to save warps.yml: " + e.getMessage()
            );
        }
    }
}