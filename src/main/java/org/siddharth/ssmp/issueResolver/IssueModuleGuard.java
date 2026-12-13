
package org.siddharth.ssmp.issueResolver;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class IssueModuleGuard {

    // CUSTOMIZABLE MESSAGES

    private static final String ISOLATED_MESSAGE =
            "Module %module% has been isolated to prevent further problems.";

    private static final String RECOVERED_MESSAGE =
            "Module %module% is available again.";

    private static final String ALREADY_ISOLATED =
            "Module %module% is already isolated.";

    private final Map<String, ModuleState> modules =
            new LinkedHashMap<>();

    public synchronized void registerModule(String module) {
        if (module == null || module.isBlank()) return;

        modules.putIfAbsent(
                normalize(module),
                new ModuleState(
                        module,
                        ModuleStatus.ACTIVE,
                        null,
                        null,
                        Instant.now()
                )
        );
    }

    public synchronized boolean isolate(
            String module,
            String reason,
            Throwable exception
    ) {
        if (module == null || module.isBlank()) return false;

        String key = normalize(module);

        ModuleState current = modules.get(key);

        if (current != null
                && current.status() == ModuleStatus.ISOLATED) {
            return false;
        }

        modules.put(
                key,
                new ModuleState(
                        module,
                        ModuleStatus.ISOLATED,
                        reason,
                        exception,
                        Instant.now()
                )
        );

        return true;
    }

    public synchronized boolean markRecovering(String module) {
        ModuleState current = getState(module);

        if (current == null
                || current.status() != ModuleStatus.ISOLATED) {
            return false;
        }

        modules.put(
                normalize(module),
                new ModuleState(
                        current.module(),
                        ModuleStatus.RECOVERING,
                        current.reason(),
                        current.exception(),
                        current.changedAt()
                )
        );

        return true;
    }

    public synchronized boolean restore(String module) {
        ModuleState current = getState(module);

        if (current == null
                || current.status() == ModuleStatus.ACTIVE) {
            return false;
        }

        modules.put(
                normalize(module),
                new ModuleState(
                        current.module(),
                        ModuleStatus.ACTIVE,
                        null,
                        null,
                        Instant.now()
                )
        );

        return true;
    }

    public synchronized boolean isAvailable(String module) {
        ModuleState state = getState(module);

        return state == null
                || state.status() == ModuleStatus.ACTIVE;
    }

    public synchronized boolean isIsolated(String module) {
        ModuleState state = getState(module);

        return state != null
                && state.status() == ModuleStatus.ISOLATED;
    }

    public synchronized ModuleState getState(String module) {
        if (module == null) return null;

        return modules.get(normalize(module));
    }

    public synchronized Map<String, ModuleState> getAllStates() {
        return Collections.unmodifiableMap(
                new LinkedHashMap<>(modules)
        );
    }

    public synchronized int getIsolatedCount() {
        return (int) modules.values()
                .stream()
                .filter(state ->
                        state.status() == ModuleStatus.ISOLATED)
                .count();
    }

    private String normalize(String module) {
        return module.trim().toLowerCase();
    }

    public enum ModuleStatus {
        ACTIVE,
        ISOLATED,
        RECOVERING
    }

    public record ModuleState(
            String module,
            ModuleStatus status,
            String reason,
            Throwable exception,
            Instant changedAt
    ) {}
}
