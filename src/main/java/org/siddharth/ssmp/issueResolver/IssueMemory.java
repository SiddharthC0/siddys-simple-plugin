
package org.siddharth.ssmp.issueResolver;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class IssueMemory {

    private static final int MAX_ENTRIES = 50;

    private final Map<String, MemoryEntry> entries = new LinkedHashMap<>();

    public synchronized MemoryEntry remember(String module, IssueType type, Throwable exception) {
        String signature = createSignature(module, type, exception);
        MemoryEntry entry = entries.get(signature);

        if (entry == null) {
            entry = new MemoryEntry(signature, module, type, describe(exception));
            entries.put(signature, entry);
        } else {
            entry.occurrences++;
            entry.lastSeen = System.currentTimeMillis();
        }

        while (entries.size() > MAX_ENTRIES) {
            String oldest = entries.keySet().iterator().next();
            entries.remove(oldest);
        }

        return entry.copy();
    }

    public synchronized MemoryEntry find(String module, IssueType type, Throwable exception) {
        MemoryEntry entry = entries.get(createSignature(module, type, exception));
        return entry == null ? null : entry.copy();
    }

    public synchronized List<MemoryEntry> getRecentIssues() {
        List<MemoryEntry> result = new ArrayList<>();

        for (MemoryEntry entry : entries.values()) {
            result.add(entry.copy());
        }

        return result;
    }

    public synchronized int getRememberedIssueCount() {
        return entries.size();
    }

    public synchronized void clear() {
        entries.clear();
    }

    public static String createSignature(String module, IssueType type, Throwable exception) {
        String moduleName = module == null ? "unknown" : module.toLowerCase(Locale.ROOT);
        String typeName = type == null ? "unknown" : type.name();

        String exceptionName = exception == null
                ? "unknown"
                : exception.getClass().getName();

        String message = exception == null || exception.getMessage() == null
                ? ""
                : exception.getMessage().toLowerCase(Locale.ROOT)
                .replaceAll("0x[0-9a-f]+", "<hex>")
                .replaceAll("\\b\\d+\\b", "<number>")
                .replaceAll("\\s+", " ")
                .trim();

        if (message.length() > 120) {
            message = message.substring(0, 120);
        }

        return moduleName + "|" + typeName + "|" + exceptionName + "|" + message;
    }

    private static String describe(Throwable exception) {
        if (exception == null) return "No exception details available.";

        String message = exception.getMessage();

        if (message == null || message.isBlank()) {
            return exception.getClass().getSimpleName();
        }

        if (message.length() > 160) {
            message = message.substring(0, 160);
        }

        return exception.getClass().getSimpleName() + ": " + message;
    }

    public static final class MemoryEntry {
        private final String signature;
        private final String module;
        private final IssueType type;
        private final String summary;
        private int occurrences;
        private long firstSeen;
        private long lastSeen;

        private MemoryEntry(String signature, String module, IssueType type, String summary) {
            this.signature = signature;
            this.module = module == null ? "Unknown" : module;
            this.type = type == null ? IssueType.UNKNOWN : type;
            this.summary = summary;
            this.occurrences = 1;
            this.firstSeen = System.currentTimeMillis();
            this.lastSeen = firstSeen;
        }

        private MemoryEntry copy() {
            MemoryEntry copy = new MemoryEntry(signature, module, type, summary);
            copy.occurrences = occurrences;
            copy.firstSeen = firstSeen;
            copy.lastSeen = lastSeen;
            return copy;
        }

        public String getSignature() { return signature; }
        public String getModule() { return module; }
        public IssueType getType() { return type; }
        public String getSummary() { return summary; }
        public int getOccurrences() { return occurrences; }
        public long getFirstSeen() { return firstSeen; }
        public long getLastSeen() { return lastSeen; }
    }
}
