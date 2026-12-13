
package org.siddharth.ssmp.issueResolver;

import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.logging.Level;

public final class IssueReporter {

    // CUSTOMIZABLE MESSAGES

    private static final String PREFIX =
            "&8[&bIssue Resolver&8] &r";

    private static final String DETECTED =
            "&cSomething went wrong in &f%module%&c.";

    private static final String DIAGNOSIS =
            "&eHere's what I found: &f%cause%";

    private static final String RECOMMENDATION =
            "&7What I'd suggest: &f%recommendation%";

    private static final String REPAIR_PROPOSED =
            "&eI've prepared a possible fix: &f%id%";

    private static final String REPAIR_SUCCESS =
            "&aAll sorted! The repair for &f%module% &aworked.";

    private static final String REPAIR_FAILURE =
            "&cThat repair didn't work for &f%module%&c. I've kept the failure details.";

    private final JavaPlugin plugin;

    public IssueReporter(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void reportDetection(String module, IssueType type) {
        String message = DETECTED.replace("%module%", module);

        plugin.getLogger().warning(strip(message)
                + " Issue type: " + type);
    }

    public void reportDiagnosis(
            IssueDiagnoser.Diagnosis diagnosis
    ) {
        plugin.getLogger().warning(
                strip(DIAGNOSIS.replace(
                        "%cause%",
                        diagnosis.getCause()
                ))
        );

        plugin.getLogger().info(
                strip(RECOMMENDATION.replace(
                        "%recommendation%",
                        diagnosis.getRecommendation()
                ))
        );
    }

    public void reportProposal(String id) {
        plugin.getLogger().info(
                strip(REPAIR_PROPOSED.replace("%id%", id))
        );
    }

    public void reportSuccess(String module) {
        plugin.getLogger().info(
                strip(REPAIR_SUCCESS.replace("%module%", module))
        );
    }

    public void reportFailure(
            String module,
            Throwable exception
    ) {
        plugin.getLogger().log(
                Level.SEVERE,
                strip(REPAIR_FAILURE.replace("%module%", module)),
                exception
        );
    }

    public void sendDiagnosis(
            CommandSender sender,
            IssueDiagnoser.Diagnosis diagnosis
    ) {
        send(sender, DETECTED.replace(
                "%module%",
                diagnosis.getModule()
        ));

        send(sender, DIAGNOSIS.replace(
                "%cause%",
                diagnosis.getCause()
        ));

        send(sender, RECOMMENDATION.replace(
                "%recommendation%",
                diagnosis.getRecommendation()
        ));
    }

    private void send(CommandSender sender, String message) {
        sender.sendMessage(
                ChatColor.translateAlternateColorCodes(
                        '&',
                        PREFIX + message
                )
        );
    }

    private String strip(String message) {
        return ChatColor.stripColor(
                ChatColor.translateAlternateColorCodes('&', message)
        );
    }
}
