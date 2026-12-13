
package org.siddharth.ssmp.issueResolver;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

public final class IssueConfigScanner {

    // CUSTOMIZABLE MESSAGES

    private static final String MISSING_FILE =
            "I couldn't find the configuration file for %module%. ";

    private static final String INVALID_FILE =
            "The configuration for %module% doesn't look valid.";

    private static final String RESTORED_FILE =
            "I've restored the missing configuration for %module%.";

    private static final String BACKUP_PROPOSED =
            "The configuration for %module% needs attention. I've prepared a recovery proposal.";

    private final JavaPlugin plugin;
    private final IssueRepairer repairer;
    private final FixRegistry registry;

    public IssueConfigScanner(
            JavaPlugin plugin,
            IssueRepairer repairer,
            FixRegistry registry
    ) {
        this.plugin = plugin;
        this.repairer = repairer;
        this.registry = registry;
    }

    public ScanResult scan(
            String module,
            File file,
            String resourcePath
    ) {
        if (file == null) {
            return new ScanResult(
                    ScanStatus.INVALID_PATH,
                    module,
                    null,
                    "The supplied configuration path is null."
            );
        }

        if (!file.exists()) {
            return restoreMissing(module, file, resourcePath);
        }

        if (!file.isFile()) {
            return new ScanResult(
                    ScanStatus.INVALID_PATH,
                    module,
                    file,
                    "The configuration path exists but is not a file."
            );
        }

        try {
            YamlConfiguration configuration = new YamlConfiguration();
            configuration.load(file);

            return new ScanResult(
                    ScanStatus.HEALTHY,
                    module,
                    file,
                    "Configuration loaded successfully."
            );

        } catch (Exception exception) {

            return handleInvalid(
                    module,
                    file,
                    resourcePath,
                    exception
            );
        }
    }

    private ScanResult restoreMissing(
            String module,
            File file,
            String resourcePath
    ) {
        String safeModule = module == null ? "Unknown" : module;

        if (resourcePath == null || plugin.getResource(resourcePath) == null) {
            return new ScanResult(
                    ScanStatus.MISSING_NO_DEFAULT,
                    safeModule,
                    file,
                    MISSING_FILE + "No bundled default was found."
            );
        }

        try {
            repairer.restoreMissingFile(
                    file,
                    readResource(resourcePath)
            );

            YamlConfiguration configuration = new YamlConfiguration();
            configuration.load(file);

            return new ScanResult(
                    ScanStatus.RESTORED,
                    safeModule,
                    file,
                    RESTORED_FILE + safeModule
            );

        } catch (Exception exception) {
            return new ScanResult(
                    ScanStatus.REPAIR_FAILED,
                    safeModule,
                    file,
                    exception.getMessage()
            );
        }
    }

    private ScanResult handleInvalid(
            String module,
            File file,
            String resourcePath,
            Exception exception
    ) {
        String safeModule = module == null ? "Unknown" : module;

        if (resourcePath == null || plugin.getResource(resourcePath) == null) {
            return new ScanResult(
                    ScanStatus.INVALID_NO_DEFAULT,
                    safeModule,
                    file,
                    INVALID_FILE + " No bundled default is available."
            );
        }

        FixRegistry.FixProposal proposal = registry.createProposal(
                safeModule,
                "Restore invalid configuration",
                "The existing configuration could not be loaded. "
                        + "A backup will be created before restoring "
                        + "the bundled default. Existing settings may be lost.",
                () -> {
                    repairer.createBackup(file);

                    if (!file.delete()) {
                        throw new IOException(
                                "Could not replace the invalid configuration."
                        );
                    }

                    repairer.restoreMissingFile(
                            file,
                            readResource(resourcePath)
                    );

                    YamlConfiguration validation = new YamlConfiguration();
                    validation.load(file);
                },
                java.time.Duration.ofHours(24)
        );

        return new ScanResult(
                ScanStatus.APPROVAL_REQUIRED,
                safeModule,
                file,
                BACKUP_PROPOSED + " Fix ID: " + proposal.getId()
        );
    }

    private String readResource(String resourcePath) throws IOException {
        try (InputStream input = plugin.getResource(resourcePath)) {
            if (input == null) {
                throw new IOException(
                        "Bundled resource not found: " + resourcePath
                );
            }

            return new String(
                    input.readAllBytes(),
                    java.nio.charset.StandardCharsets.UTF_8
            );
        }
    }

    public List<ScanResult> scanAll(List<ConfigTarget> targets) {
        List<ScanResult> results = new ArrayList<>();

        if (targets == null) {
            return results;
        }

        for (ConfigTarget target : targets) {
            if (target == null) continue;

            results.add(scan(
                    target.module(),
                    target.file(),
                    target.resourcePath()
            ));
        }

        return results;
    }

    public enum ScanStatus {
        HEALTHY,
        RESTORED,
        MISSING_NO_DEFAULT,
        INVALID_NO_DEFAULT,
        APPROVAL_REQUIRED,
        REPAIR_FAILED,
        INVALID_PATH
    }

    public record ConfigTarget(
            String module,
            File file,
            String resourcePath
    ) {}

    public record ScanResult(
            ScanStatus status,
            String module,
            File file,
            String message
    ) {
        public boolean isHealthy() {
            return status == ScanStatus.HEALTHY
                    || status == ScanStatus.RESTORED;
        }

        public boolean requiresApproval() {
            return status == ScanStatus.APPROVAL_REQUIRED;
        }

        public boolean failed() {
            return status == ScanStatus.REPAIR_FAILED
                    || status == ScanStatus.INVALID_NO_DEFAULT
                    || status == ScanStatus.MISSING_NO_DEFAULT
                    || status == ScanStatus.INVALID_PATH;
        }
    }
}
