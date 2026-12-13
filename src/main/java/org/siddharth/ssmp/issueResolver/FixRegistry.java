package org.siddharth.ssmp.issueResolver;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class FixRegistry {

    private static final int MAX_HISTORY = 100;

    private final Map<String, FixProposal> pendingFixes = new LinkedHashMap<>();
    private final List<FixProposal> history = new ArrayList<>();

    private int nextId = 1;

    public synchronized FixProposal createProposal(
            String module,
            String title,
            String description,
            FixAction action,
            Duration expiry
    ) {
        if (module == null || module.isBlank()) {
            throw new IllegalArgumentException("Module cannot be empty.");
        }

        if (action == null) {
            throw new IllegalArgumentException("Fix action cannot be null.");
        }

        String prefix = module
                .replaceAll("[^a-zA-Z0-9]", "")
                .toUpperCase(Locale.ROOT);

        if (prefix.isBlank()) {
            prefix = "GENERAL";
        }

        String id = String.format(
                "FIX-%s-%03d",
                prefix,
                nextId++
        );

        FixProposal proposal = new FixProposal(
                id,
                module,
                title,
                description,
                action,
                Instant.now(),
                Instant.now().plus(expiry)
        );

        pendingFixes.put(id, proposal);

        return proposal;
    }

    public synchronized FixProposal getProposal(String id) {
        if (id == null) return null;

        expireOldFixes();

        return pendingFixes.get(id.toUpperCase(Locale.ROOT));
    }

    public synchronized List<FixProposal> getPendingFixes() {
        expireOldFixes();

        return List.copyOf(pendingFixes.values());
    }

    public synchronized List<FixProposal> getHistory() {
        return List.copyOf(history);
    }

    public boolean approve(String id, String actor) {
        FixProposal proposal;

        synchronized (this) {
            expireOldFixes();

            proposal = pendingFixes.remove(normalizeId(id));

            if (proposal == null || proposal.getStatus() != FixStatus.PENDING_APPROVAL) {
                return false;
            }

            proposal.setStatus(FixStatus.REPAIRING);
            proposal.setActor(actor);
            addToHistory(proposal);
        }

        try {
            proposal.getAction().execute();

            synchronized (this) {
                proposal.setStatus(FixStatus.RESOLVED);
                proposal.setCompletedAt(Instant.now());
            }

            return true;

        } catch (Exception exception) {
            synchronized (this) {
                proposal.setStatus(FixStatus.FAILED);
                proposal.setFailure(exception);
                proposal.setCompletedAt(Instant.now());
            }

            return false;
        }
    }

    public synchronized boolean deny(String id, String actor) {
        expireOldFixes();

        FixProposal proposal = pendingFixes.remove(normalizeId(id));

        if (proposal == null || proposal.getStatus() != FixStatus.PENDING_APPROVAL) {
            return false;
        }

        proposal.setStatus(FixStatus.REJECTED);
        proposal.setActor(actor);
        proposal.setCompletedAt(Instant.now());

        addToHistory(proposal);

        return true;
    }

    public synchronized void expireOldFixes() {
        Instant now = Instant.now();

        List<FixProposal> expired = pendingFixes.values()
                .stream()
                .filter(proposal -> now.isAfter(proposal.getExpiresAt()))
                .toList();

        for (FixProposal proposal : expired) {
            pendingFixes.remove(proposal.getId());

            proposal.setStatus(FixStatus.EXPIRED);
            proposal.setCompletedAt(now);

            addToHistory(proposal);
        }
    }

    private void addToHistory(FixProposal proposal) {
        if (history.contains(proposal)) return;

        history.add(proposal);

        while (history.size() > MAX_HISTORY) {
            history.remove(0);
        }
    }

    private String normalizeId(String id) {
        return id == null ? "" : id.toUpperCase(Locale.ROOT);
    }

    public enum FixStatus {
        PENDING_APPROVAL,
        REPAIRING,
        RESOLVED,
        REJECTED,
        EXPIRED,
        FAILED
    }

    @FunctionalInterface
    public interface FixAction {
        void execute() throws Exception;
    }

    public static final class FixProposal {

        private final String id;
        private final String module;
        private final String title;
        private final String description;
        private final FixAction action;
        private final Instant createdAt;
        private final Instant expiresAt;

        private FixStatus status = FixStatus.PENDING_APPROVAL;
        private String actor;
        private Exception failure;
        private Instant completedAt;

        private FixProposal(String id, String module, String title,
                String description, FixAction action, Instant createdAt, Instant expiresAt) {
            this.id = id;
            this.module = module;
            this.title = title;
            this.description = description;
            this.action = action;
            this.createdAt = createdAt;
            this.expiresAt = expiresAt;
        }

        public String getId() {return id;}
        public String getModule() {return module;}
        public String getTitle() {return title;}
        public String getDescription() {return description;}
        public FixAction getAction() {return action;}
        public Instant getCreatedAt() {return createdAt;}
        public Instant getExpiresAt() {return expiresAt;}
        public FixStatus getStatus() {return status;}
        public String getActor() {return actor;}
        public Exception getFailure() {return failure;}
        public Instant getCompletedAt() {return completedAt;}
        private void setStatus(FixStatus status) {this.status = status;}
        private void setActor(String actor) {this.actor = actor;}
        private void setFailure(Exception failure) {this.failure = failure;}
        private void setCompletedAt(Instant completedAt) {this.completedAt = completedAt;}
    }
}