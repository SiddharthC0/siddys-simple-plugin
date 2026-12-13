
package org.siddharth.ssmp.issueResolver;

public final class IssueDiagnoser {

    public Diagnosis diagnose(
            String module,
            IssueType type,
            Throwable exception
    ) {
        String affectedModule = module == null || module.isBlank()
                ? "Unknown"
                : module;

        String cause;
        String recommendation;
        boolean safeToDisable = false;

        switch (type) {

            case NULL_POINTER -> {
                cause = "A required object was unexpectedly null.";
                recommendation = "Inspect the affected module and identify which object was not initialized.";
            }

            case ILLEGAL_ARGUMENT -> {
                cause = "An operation received an invalid argument.";
                recommendation = "Check the supplied value and the configuration that produced it.";
            }

            case IO_ERROR -> {
                cause = "SSMP encountered a filesystem input/output problem.";
                recommendation = "Check file availability and filesystem permissions before retrying.";
            }

            case CONFIGURATION_ERROR -> {
                cause = "A configuration file or configuration value could not be processed.";
                recommendation = "Inspect the affected configuration and preserve a backup before attempting recovery.";
            }

            case MISSING_DEPENDENCY -> {
                cause = "A required class or dependency could not be found.";
                recommendation = "Check the plugin dependencies and server environment.";
            }

            case DATABASE_ERROR -> {
                cause = "A database operation failed.";
                recommendation = "Preserve the database and inspect the underlying database error.";
            }

            case MODULE_INITIALIZATION -> {
                cause = "The module failed while being initialized.";
                recommendation = "Isolate the failed module and inspect its initialization exception.";
                safeToDisable = true;
            }

            default -> {
                cause = "SSMP encountered an issue it cannot confidently identify.";
                recommendation = "Inspect the exception and its stack trace before attempting a repair.";
            }
        }

        return new Diagnosis(
                affectedModule,
                type,
                cause,
                recommendation,
                exception,
                safeToDisable
        );
    }

    public static final class Diagnosis {

        private final String module;
        private final IssueType type;
        private final String cause;
        private final String recommendation;
        private final Throwable exception;
        private final boolean safeToDisable;

        private Diagnosis(
                String module,
                IssueType type,
                String cause,
                String recommendation,
                Throwable exception,
                boolean safeToDisable
        ) {
            this.module = module;
            this.type = type;
            this.cause = cause;
            this.recommendation = recommendation;
            this.exception = exception;
            this.safeToDisable = safeToDisable;
        }

        public String getModule() {
            return module;
        }

        public IssueType getType() {
            return type;
        }

        public String getCause() {
            return cause;
        }

        public String getRecommendation() {
            return recommendation;
        }

        public Throwable getException() {
            return exception;
        }

        public boolean isSafeToDisable() {
            return safeToDisable;
        }
    }
}
