
package org.siddharth.ssmp.issueResolver;

import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.List;
import java.util.logging.Level;

public final class IssueRecoveryEngine {

    // CUSTOMIZABLE MESSAGES

    private static final String RECOVERY_STARTED = "I'm checking whether I can safely recover %module%.";
    private static final String AUTO_RECOVERY = "I've isolated %module% while investigating the problem.";
    private static final String RECOVERY_COMPLETE = "%module% passed its recovery checks.";
    private static final String RECOVERY_FAILED = "I couldn't safely recover %module%. Administrator attention is needed.";
    private static final String CONFIGURATION_WARNING = "Configuration check for %module%: %result%";
    private final JavaPlugin plugin;
    private final IssueDetector detector;
    private final IssueDiagnoser diagnoser;
    private final IssueReporter reporter;
    private final IssueRepairer repairer;
    private final FixRegistry registry;
    private final IssueModuleGuard moduleGuard;
    private final IssueConfigScanner configScanner;

    private final IssueReasoner reasoner;
    private final IssueMemory issueMemory;
    private volatile IssueReasoner.Analysis lastAnalysis;
    public IssueRecoveryEngine(JavaPlugin plugin, IssueDetector detector, IssueDiagnoser diagnoser, IssueReporter reporter,
            IssueRepairer repairer, FixRegistry registry) {
        this.plugin = plugin;
        this.detector = detector;
        this.diagnoser = diagnoser;
        this.reporter = reporter;
        this.repairer = repairer;
        this.registry = registry;
        this.moduleGuard = new IssueModuleGuard();
        this.reasoner = new IssueReasoner();
        this.issueMemory = new IssueMemory();
        this.configScanner = new IssueConfigScanner(plugin, repairer, registry);
    }

    public void registerModule(String module) {moduleGuard.registerModule(module);}
    public IssueDiagnoser.Diagnosis investigate(
            String module,
            Throwable exception
    ) {
        return investigate(module, detector.detect(exception), exception);
    }

    public IssueDiagnoser.Diagnosis investigate(
            String module,
            IssueType type,
            Throwable exception
    ) {
        lastAnalysis = reasoner.analyze(module, type, exception, issueMemory);

        // smarty pants issue memory remembers issues :D
        issueMemory.remember(module, type, exception);
        IssueDiagnoser.Diagnosis diagnosis = diagnoser.diagnose(module, type, exception);

        reporter.reportDetection(module, type);
        reporter.reportDiagnosis(diagnosis);
        plugin.getLogger().info("[Issue Resolver] Reasoning confidence: " + lastAnalysis.getConfidence() + "%");
        plugin.getLogger().info("[Issue Resolver] Likely cause: " + lastAnalysis.getLikelyCause());
        plugin.getLogger().info("[Issue Resolver] Recommendation: " + lastAnalysis.getRecommendation());
        return diagnosis;
    }

    public IssueDiagnoser.Diagnosis investigateAndIsolate(String module, Throwable exception) {
        IssueDiagnoser.Diagnosis diagnosis = investigate(module, exception);
        if (diagnosis.getType() == IssueType.MODULE_INITIALIZATION) {
            isolateModule(diagnosis.getModule(), diagnosis.getCause(), exception);
        }

        return diagnosis;
    }

    public boolean isolateModule(String module, String reason, Throwable exception) {
        boolean isolated = moduleGuard.isolate(module, reason, exception);
        if (isolated) {plugin.getLogger().warning(AUTO_RECOVERY.replace("%module%", module));}
        return isolated;
    }

    public boolean isModuleAvailable(String module) {return moduleGuard.isAvailable(module);}
    public IssueModuleGuard getModuleGuard() {return moduleGuard;}
    public FixRegistry getFixRegistry() {return registry;}
    public IssueConfigScanner getConfigScanner() {return configScanner;}
    public IssueRepairer getRepairer() {return repairer;}
    public void scanConfiguration(String module, File file, String resourcePath) {
        IssueConfigScanner.ScanResult result = configScanner.scan(module, file, resourcePath);
        plugin.getLogger().info(CONFIGURATION_WARNING.replace("%module%", module).replace("%result%", result.message()));
        if (result.failed()) {
            plugin.getLogger().warning(RECOVERY_FAILED.replace("%module%", module));
        }
    }

    public void scanConfigurations(List<IssueConfigScanner.ConfigTarget> targets) {
        for (IssueConfigScanner.ScanResult result : configScanner.scanAll(targets)) {

            plugin.getLogger().info(CONFIGURATION_WARNING.replace("%module%", result.module()).replace("%result%", result.message()));
        }
    }

    public boolean attemptRecovery(String module, RecoveryCheck validation) {
        if (module == null || validation == null) {return false;}
        plugin.getLogger().info(RECOVERY_STARTED.replace("%module%", module));
        if (!moduleGuard.markRecovering(module)) {return false;}
        try {
            if (!validation.validate()) {throw new IllegalStateException("The recovery validation did not pass.");}
            moduleGuard.restore(module);
            plugin.getLogger().info(RECOVERY_COMPLETE.replace("%module%", module));
            return true;

        } catch (Exception exception) {
            plugin.getLogger().log(Level.SEVERE, RECOVERY_FAILED.replace("%module%", module), exception);
            moduleGuard.isolate(module, "Recovery validation failed.", exception);
            return false;
        }
    }

    public IssueReasoner.Analysis getLastAnalysis() {return lastAnalysis;}
    public IssueMemory getIssueMemory() {return issueMemory;}
    public IssueReasoner getReasoner() {return reasoner;}

    @FunctionalInterface
    public interface RecoveryCheck { boolean validate() throws Exception;}
}
