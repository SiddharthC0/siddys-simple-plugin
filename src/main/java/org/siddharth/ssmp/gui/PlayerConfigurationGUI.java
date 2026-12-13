package org.siddharth.ssmp.gui;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.siddharth.ssmp.mechanics.PlayerConfigurationSystem;
import org.siddharth.ssmp.mechanics.ScoreboardSystem;
import org.siddharth.ssmp.mechanics.InfoBarSystem;
import org.siddharth.ssmp.mechanics.ToggleSystem;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class PlayerConfigurationGUI implements Listener {

    private final PlayerConfigurationSystem playerInfo;
    private ScoreboardSystem scoreboardSystem;
    private InfoBarSystem infoBarSystem;
    private ToggleSystem toggleSystem;

    public PlayerConfigurationGUI(PlayerConfigurationSystem playerInfo) {
        this.playerInfo = playerInfo;
    }

    public void open(Player viewer, Player target) {
        if (viewer == null || target == null) return;

        List<ActionButton> buttons = new ArrayList<>();

        buttons.add(createButton(viewer, "Interface", () ->
                openCategory(viewer, "Interface", List.of(
                        createToggleButton(viewer, "Scoreboard", "interface.scoreboard")
                ))
        ));

        buttons.add(createButton(viewer, "Notifications", () ->
                openCategory(viewer, "Notifications", List.of(
                        createToggleButton(
                                viewer,
                                "Chat Ping Notifications",
                                PlayerConfigurationSystem.CHAT_PING_NOTIFICATIONS
                        )
                ))
        ));

        buttons.add(createButton(viewer, "Chat", () ->
                openCategory(viewer, "Chat", List.of(
                        createToggleButton(viewer, "Chat Enabled", "chat.enabled"),
                        createToggleButton(viewer, "Show Nicknames", "chat.show-nicknames"),
                        createToggleButton(
                                viewer,
                                "Send Chat Pings",
                                PlayerConfigurationSystem.CHAT_PINGS
                        ),
                        createToggleButton(
                                viewer,
                                "Chat Sounds",
                                PlayerConfigurationSystem.CHAT_SOUNDS
                        )
                ))
        ));

        if (playerInfo.hasBounties()) {
            buttons.add(createCommandButton(viewer, "Bounties", "bounty"));
        }

        if (playerInfo.hasContracts()) {
            buttons.add(createCommandButton(viewer, "Contracts", "contracts"));
        }

        buttons.add(createButton(viewer, "Close", viewer::closeDialog));

        showDialog(
                viewer,
                "Player Information",
                "Manage your personal settings and access SSMP features.",
                buttons
        );
    }

    private void openCategory(
            Player player,
            String title,
            List<ActionButton> buttons
    ) {
        List<ActionButton> actions = new ArrayList<>(buttons);

        actions.add(createButton(player, "Back", () -> open(player, player)));

        showDialog(
                player,
                title,
                "Configure your personal " + title.toLowerCase() + " settings.",
                actions
        );
    }

    private ActionButton createToggleButton(
            Player player,
            String label,
            String setting
    ) {
        boolean enabled = playerInfo.isEnabled(player, setting);

        return createButton(
                player,
                label + ": " + (enabled ? "ON" : "OFF"),
                () -> {
                    playerInfo.toggleSetting(player, setting);
                    open(player, player);
                }
        );
    }

    private ActionButton createCommandButton(
            Player player,
            String label,
            String command
    ) {
        return createButton(player, label, () -> {
            player.closeDialog();
            player.performCommand(command);
        });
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
            List<ActionButton> buttons
    ) {
        Dialog dialog = Dialog.create(builder -> builder
                .empty()
                .base(
                        DialogBase.builder(Component.text(
                                        title,
                                        NamedTextColor.GOLD
                                ))
                                .canCloseWithEscape(true)
                                .body(List.of(
                                        io.papermc.paper.registry.data.dialog.body.DialogBody
                                                .plainMessage(Component.text(description))
                                ))
                                .build()
                )
                .type(DialogType.multiAction(buttons, null, 2))
        );

        player.showDialog(dialog);
    }

    public void setScoreboardSystem(ScoreboardSystem scoreboardSystem) {
        this.scoreboardSystem = scoreboardSystem;
    }

    public void setInfoBarSystem(InfoBarSystem infoBarSystem) {
        this.infoBarSystem = infoBarSystem;
    }

    public void setToggleSystem(ToggleSystem toggleSystem) {
        this.toggleSystem = toggleSystem;
    }
}
