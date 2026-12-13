package org.siddharth.ssmp.issueResolver;

import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;

public final class IssueResolver implements CommandExecutor, TabCompleter {

    // CUSTOMIZABLE MESSAGES

    private static final String PREFIX = "&8[&bIssue Resolver&8] &r";
    private static final String NO_PERMISSION = "&cYou need permission ssmp.fix to use this command.";
    private static final String NO_PENDING_FIXES = "&aNothing needs your attention right now. SSMP is looking good!";
    private static final String FIX_CREATED = "&eI've found something that needs your attention. Fix ID: &f%id%";
    private static final String FIX_APPROVED = "&aAlight bet, The proposed repair was completed successfully.";
    private static final String FIX_FAILED = "&cI tried that repair, but it didn't work. Check the server console.";
    private static final String FIX_DENIED = "&eRepair proposal &f%id% &ehas been rejected.";
    private static final String FIX_NOT_FOUND = "&cI couldn't find that fix. It may have expired or already been handled.";
    private static final String UNKNOWN_COMMAND = "&cI don't think I know that subcommand. Try &f/fix help&c.";
    private static final String ISSUE_DETECTED = "&cAn issue was detected in &f%module%&c. Type: &f%type%";
    private static final String READY_MESSAGE = "&aIssue Resolver is online. I'll keep an eye on things!";
    private static final String NO_ISSUES = "&aNo issues have been recorded.";

    private static final String PERMISSION = "ssmp.fix";
    private static final int MAX_ISSUES = 100;
    private static final Duration DEFAULT_FIX_EXPIRY = Duration.ofHours(24);
    private final JavaPlugin plugin;
    private final FixRegistry fixRegistry;
    private final IssueDetector detector;
    private final IssueDiagnoser diagnoser;
    private final IssueReporter reporter;
    private final IssueRepairer repairer;
    private final IssueRecoveryEngine recoveryEngine;

    private final Deque<IssueRecord> issueHistory = new ArrayDeque<>();

    public IssueResolver(JavaPlugin plugin) {
        this.plugin = plugin;

        // Initializing Issue Resolver components
        this.fixRegistry = new FixRegistry();
        this.detector = new IssueDetector();
        this.diagnoser = new IssueDiagnoser();
        this.reporter = new IssueReporter(plugin);
        this.repairer = new IssueRepairer(plugin);

        // Initializing recovery engine
        this.recoveryEngine = new IssueRecoveryEngine(
                plugin,
                detector,
                diagnoser,
                reporter,
                repairer,
                fixRegistry
        );

        plugin.getLogger().info(
                ChatColor.stripColor(
                        ChatColor.translateAlternateColorCodes('&', READY_MESSAGE)
                )
        );
    }
    public IssueRecoveryEngine getRecoveryEngine() {return recoveryEngine;}
    public CommandExecutor getCommandExecutor() {return this;}
    public TabCompleter getTabCompleter() {return this;}

    // ISSUE DETECTION

    public void reportException(String module, Throwable exception) {
        reportIssue(module, classify(exception), exception);
    }

    public void reportModuleInitializationFailure(
            String module,
            Throwable exception
    ) {
        reportIssue(
                module,
                IssueType.MODULE_INITIALIZATION,
                exception
        );
    }

    private void reportIssue(String module, IssueType type, Throwable exception) {
        if (exception == null) return;
        String affectedModule = module == null || module.isBlank() ? "Unknown" : module;
        IssueRecord record = new IssueRecord(affectedModule, type, exception, Instant.now());
        IssueDiagnoser.Diagnosis diagnosis = diagnoser.diagnose(affectedModule, type, exception);
        reporter.reportDetection(affectedModule, type);
        reporter.reportDiagnosis(diagnosis);

        recoveryEngine.investigate(
                affectedModule,
                type,
                exception
        );

        synchronized (issueHistory) {
            issueHistory.addFirst(record);

            while (issueHistory.size() > MAX_ISSUES) {
                issueHistory.removeLast();
            }
        }

        String message = ISSUE_DETECTED
                .replace("%module%", affectedModule)
                .replace("%type%", type.name());

        sendToConsole(message);

        plugin.getLogger().log(
                Level.SEVERE,
                "Issue Resolver detected an exception in module: "
                        + affectedModule,
                exception
        );
    }

    private IssueType classify(Throwable exception) {
        return detector.detect(exception);
    }

    // REPAIR PROPOSALS

    public FixRegistry.FixProposal proposeFix(
            String module,
            String title,
            String description,
            FixRegistry.FixAction action
    ) {
        FixRegistry.FixProposal proposal = fixRegistry.createProposal(
                module,
                title,
                description,
                action,
                DEFAULT_FIX_EXPIRY
        );

        sendToConsole(
                FIX_CREATED.replace("%id%", proposal.getId())
        );

        return proposal;
    }

    public FixRegistry getFixRegistry() {
        return fixRegistry;
    }

    // COMMAND HANDLING

    @Override
    public boolean onCommand(
            CommandSender sender,
            Command command,
            String label,
            String[] args
    ) {
        if (!hasAccess(sender)) {
            send(sender, NO_PERMISSION);
            return true;
        }

        if (args.length == 0) {
            showPendingFixes(sender);
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {

            case "list" -> showPendingFixes(sender);

            case "details" -> {
                if (args.length < 2) {
                    send(sender, "&cUsage: /fix details <fixname>");
                    return true;
                }

                showFixDetails(sender, args[1]);
            }

            case "agree" -> {
                if (args.length < 2) {
                    send(sender, "&cUsage: /fix agree <fixname>");
                    return true;
                }

                approveFix(sender, args[1]);
            }

            case "deny" -> {
                if (args.length < 2) {
                    send(sender, "&cUsage: /fix deny <fixname>");
                    return true;
                }

                denyFix(sender, args[1]);
            }

            case "history" -> showHistory(sender);

            case "status" -> showStatus(sender);

            case "help" -> showHelp(sender);

            default -> send(sender, UNKNOWN_COMMAND);
        }

        return true;
    }

    private boolean hasAccess(CommandSender sender) {
        return sender instanceof ConsoleCommandSender
                || sender.isOp()
                || sender.hasPermission(PERMISSION);
    }

    private void showPendingFixes(CommandSender sender) {
        List<FixRegistry.FixProposal> fixes =
                fixRegistry.getPendingFixes();

        if (fixes.isEmpty()) {
            send(sender, NO_PENDING_FIXES);
            return;
        }

        send(sender, "&bPending repairs &8(&f" + fixes.size() + "&8)");

        for (FixRegistry.FixProposal fix : fixes) {
            send(sender,
                    "&8- &f" + fix.getId()
                            + " &7| &e" + fix.getModule()
                            + " &8| &7" + fix.getTitle()
            );
        }

        send(sender, "&7Use &f/fix details <fixname> &7to inspect a proposal.");
    }

    private void showFixDetails(CommandSender sender, String id) {
        FixRegistry.FixProposal fix = fixRegistry.getProposal(id);

        if (fix == null) {
            send(sender, FIX_NOT_FOUND);
            return;
        }

        send(sender, "&bRepair details");
        send(sender, "&7ID: &f" + fix.getId());
        send(sender, "&7Module: &f" + fix.getModule());
        send(sender, "&7Title: &f" + fix.getTitle());
        send(sender, "&7Description: &f" + fix.getDescription());
        send(sender, "&7Created: &f" + fix.getCreatedAt());
        send(sender, "&7Expires: &f" + fix.getExpiresAt());
        send(sender, "&7Status: &e" + fix.getStatus());

        send(sender, "&7To approve: &f/fix agree " + fix.getId());
        send(sender, "&7To reject: &f/fix deny " + fix.getId());
    }

    private void approveFix(CommandSender sender, String id) {
        boolean success = fixRegistry.approve(
                id,
                sender.getName()
        );

        if (success) {
            send(sender, FIX_APPROVED);
            return;
        }

        FixRegistry.FixProposal proposal = findHistoricalFix(id);

        if (proposal != null
                && proposal.getStatus() == FixRegistry.FixStatus.FAILED) {

            send(sender, FIX_FAILED);

            Exception failure = proposal.getFailure();

            if (failure != null) {
                plugin.getLogger().log(
                        Level.SEVERE,
                        "Repair failed for " + proposal.getId(),
                        failure
                );
            }

            return;
        }

        send(sender, FIX_NOT_FOUND);
    }

    private void denyFix(CommandSender sender, String id) {
        boolean success = fixRegistry.deny(
                id,
                sender.getName()
        );

        if (success) {
            send(sender, FIX_DENIED.replace("%id%", id));
        } else {
            send(sender, FIX_NOT_FOUND);
        }
    }

    private FixRegistry.FixProposal findHistoricalFix(String id) {
        for (FixRegistry.FixProposal proposal : fixRegistry.getHistory()) {
            if (proposal.getId().equalsIgnoreCase(id)) {
                return proposal;
            }
        }

        return null;
    }

    private void showHistory(CommandSender sender) {
        List<FixRegistry.FixProposal> history =
                fixRegistry.getHistory();

        if (history.isEmpty()) {
            send(sender, "&7No repair history yet.");
            return;
        }

        send(sender, "&bRepair history");

        for (FixRegistry.FixProposal fix : history) {
            send(sender,
                    "&8- &f" + fix.getId()
                            + " &7| &e" + fix.getStatus()
                            + " &8| &7" + fix.getModule()
            );
        }
    }

    private void showStatus(CommandSender sender) {
        int pending = fixRegistry.getPendingFixes().size();

        int recordedIssues;

        synchronized (issueHistory) {
            recordedIssues = issueHistory.size();
        }

        send(sender, "&bIssue Resolver status");
        send(sender, "&7Pending repairs: &f" + pending);
        send(sender, "&7Recorded issues: &f" + recordedIssues);
        send(sender, "&7Repair history: &f" + fixRegistry.getHistory().size());
    }

    private void showHelp(CommandSender sender) {
        send(sender, "&bIssue Resolver commands");
        send(sender, "&f/fix &7- View pending repairs");
        send(sender, "&f/fix list &7- List pending repairs");
        send(sender, "&f/fix details <fixname> &7- Inspect a repair");
        send(sender, "&f/fix agree <fixname> &7- Approve a repair");
        send(sender, "&f/fix deny <fixname> &7- Reject a repair");
        send(sender, "&f/fix history &7- View repair history");
        send(sender, "&f/fix status &7- View resolver status");
    }

    // TAB COMPLETION

    @Override
    public List<String> onTabComplete(
            CommandSender sender,
            Command command,
            String alias,
            String[] args
    ) {
        if (!hasAccess(sender)) {
            return List.of();
        }

        if (args.length == 1) {
            return filter(List.of(
                    "list",
                    "details",
                    "agree",
                    "deny",
                    "history",
                    "status",
                    "help"
            ), args[0]);
        }

        if (args.length == 2) {
            String subcommand = args[0].toLowerCase(Locale.ROOT);

            if (subcommand.equals("details")
                    || subcommand.equals("agree")
                    || subcommand.equals("deny")) {

                List<String> ids = new ArrayList<>();

                for (FixRegistry.FixProposal fix : fixRegistry.getPendingFixes()) {
                    ids.add(fix.getId());
                }

                return filter(ids, args[1]);
            }
        }

        return List.of();
    }

    private List<String> filter(List<String> values, String input) {
        String prefix = input.toLowerCase(Locale.ROOT);

        return values.stream()
                .filter(value -> value.toLowerCase(Locale.ROOT).startsWith(prefix))
                .toList();
    }

    // UTILITIES
    private void send(CommandSender sender, String message) {
        sender.sendMessage(ChatColor.translateAlternateColorCodes('&', PREFIX + message));
    }

    private void sendToConsole(String message) {
        plugin.getLogger().info(ChatColor.stripColor(ChatColor.translateAlternateColorCodes('&', message)));
    }

    public List<IssueRecord> getIssueHistory() {
        synchronized (issueHistory) {return List.copyOf(issueHistory);}
    }

    public static final class IssueRecord {
        private final String module;
        private final IssueType type;
        private final Throwable exception;
        private final Instant detectedAt;
        private IssueRecord(String module, IssueType type, Throwable exception, Instant detectedAt) {
            this.module = module;
            this.type = type;
            this.exception = exception;
            this.detectedAt = detectedAt;
        }
        public String getModule() {return module;}
        public IssueType getType() {return type;}
        public Throwable getException() {return exception;}
        public Instant getDetectedAt() {return detectedAt;}
    }


}