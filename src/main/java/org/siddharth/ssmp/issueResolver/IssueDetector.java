
package org.siddharth.ssmp.issueResolver;

import java.io.IOException;
import java.sql.SQLException;

public final class IssueDetector {

    public IssueType detect(Throwable exception) {
        if (exception == null) {
            return IssueType.UNKNOWN;
        }

        Throwable current = exception;

        while (current != null) {

            if (current instanceof NullPointerException) {
                return IssueType.NULL_POINTER;
            }

            if (current instanceof IllegalArgumentException) {
                return IssueType.ILLEGAL_ARGUMENT;
            }

            if (current instanceof IOException) {
                return IssueType.IO_ERROR;
            }

            if (current instanceof SQLException) {
                return IssueType.DATABASE_ERROR;
            }

            if (current instanceof ClassNotFoundException
                    || current instanceof NoClassDefFoundError) {
                return IssueType.MISSING_DEPENDENCY;
            }

            String name = current.getClass().getSimpleName()
                    .toLowerCase();

            if (name.contains("configuration")
                    || name.contains("yaml")) {
                return IssueType.CONFIGURATION_ERROR;
            }

            current = current.getCause();
        }

        return IssueType.UNKNOWN;
    }

    public boolean isRecognized(Throwable exception) {
        return detect(exception) != IssueType.UNKNOWN;
    }
}
