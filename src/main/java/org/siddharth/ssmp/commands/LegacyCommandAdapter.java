package org.siddharth.ssmp.commands;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;

public final class LegacyCommandAdapter implements BasicCommand {

    private final String label;
    private final Supplier<? extends CommandExecutor> executorSupplier;
    private final Supplier<? extends TabCompleter> completerSupplier;
    private final Command command;

    public LegacyCommandAdapter(
            String label,
            Supplier<? extends CommandExecutor> executorSupplier,
            Supplier<? extends TabCompleter> completerSupplier
    ) {
        this.label = label;
        this.executorSupplier = executorSupplier;
        this.completerSupplier = completerSupplier;

        this.command = new Command(label) {
            @Override
            public boolean execute(
                    CommandSender sender,
                    String commandLabel,
                    String[] args
            ) {
                return false;
            }
        };
    }

    @Override
    public void execute(CommandSourceStack source, String[] args) {
        CommandSender sender = source.getSender();

        if (executorSupplier == null) {
            sender.sendMessage("§c[SSMP] Command executor supplier is missing.");
            return;
        }

        CommandExecutor executor = executorSupplier.get();

        if (executor == null) {
            sender.sendMessage("§c[SSMP] Command executor is unavailable: " + label);
            return;
        }

        try {
            boolean handled = executor.onCommand(
                    sender,
                    command,
                    label,
                    args
            );

            if (!handled) {
                sender.sendMessage("§c[SSMP] Command handler returned false: " + label);
            }
        } catch (Exception exception) {
            sender.sendMessage("§c[SSMP] An error occurred while executing /" + label + ".");
            exception.printStackTrace();
        }
    }

    @Override
    public Collection<String> suggest(
            CommandSourceStack source,
            String[] args
    ) {
        if (completerSupplier == null) {
            return List.of();
        }

        TabCompleter completer = completerSupplier.get();

        if (completer == null) {
            return List.of();
        }

        List<String> suggestions = completer.onTabComplete(
                source.getSender(),
                command,
                label,
                args
        );

        return suggestions != null ? suggestions : List.of();
    }
}