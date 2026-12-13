
package org.siddharth.ssmp.util;

import org.bukkit.Bukkit;
import org.siddharth.ssmp.SiddysSimplePlugin;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public final class TelemetryManager {

    private static final String ENDPOINT = "https://siddys-simple-plugin.siddy.workers.dev/api/telemetry";
    private static final String SSMP_PACKAGE = "org.siddharth.ssmp.";
    private final SiddysSimplePlugin plugin;
    private final HttpClient client;
    private final Path installIdFile;
    private final String installId;

    private static final int MAX_ERROR_REPORTS = 5;
    private final Map<String, AtomicInteger> errorCounts = new ConcurrentHashMap<>();
    public TelemetryManager(SiddysSimplePlugin plugin) {
        this.plugin = plugin;

        this.client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();

        Path folder = plugin.getDataFolder().toPath();

        this.installIdFile = folder.resolve("telemetry-install-id.txt");
        this.installId = loadInstallId();
    }

    /**
     * Registers or updates this installation in the INSTALLS table.
     * The backend should UPSERT using install_id as its primary key.
     */
    public void initialize() {
        if (!isEnabled()) {
            return;
        }

        send(
                "INSTALL",
                null,
                List.of()
        );
    }

    /**
     * Reports an exception to the ERRORS table.
     * first time using javadoc, is me smart?
     */
    public void reportException(Throwable exception) {
        if (!isEnabled() || exception == null) {
            return;
        }

        List<String> frames = new ArrayList<>();
        Set<Throwable> visited = new HashSet<>();

        Throwable current = exception;

        while (current != null && visited.add(current) && frames.size() < 12) {
            for (StackTraceElement frame : current.getStackTrace()) {
                if (frame.getClassName().startsWith(SSMP_PACKAGE)) {
                    frames.add(frame.toString());

                    if (frames.size() >= 12) {
                        break;
                    }
                }
            }

            current = current.getCause();
        }

        if (frames.isEmpty()) {
            return;
        }

        String exceptionType = exception.getClass().getName();

        String errorKey = exceptionType + "|" + String.join("|", frames);

        int count = errorCounts.computeIfAbsent(
                errorKey,
                key -> new AtomicInteger()
        ).incrementAndGet();

        if (count > MAX_ERROR_REPORTS) {
            return;
        }

        send(
                "ERROR",
                exceptionType,
                frames
        );
    }

    private CompletableFuture<Boolean> send(
            String eventType,
            String exceptionType,
            List<String> frames
    ) {
        String pluginVersion = plugin.getDescription().getVersion();
        String minecraftVersion = Bukkit.getMinecraftVersion();
        String javaVersion = System.getProperty("java.version");

        StringBuilder body = new StringBuilder();

        body.append("{")
                .append("\"install_id\":\"").append(escape(installId)).append("\",")
                .append("\"event_type\":\"").append(escape(eventType)).append("\",")
                .append("\"plugin_version\":\"").append(escape(pluginVersion)).append("\",")
                .append("\"minecraft_version\":\"").append(escape(minecraftVersion)).append("\",")
                .append("\"java_version\":\"").append(escape(javaVersion)).append("\",")
                .append("\"exception_type\":");

        if (exceptionType == null) {
            body.append("null");
        } else {
            body.append("\"").append(escape(exceptionType)).append("\"");
        }

        body.append(",\"stack_frames\":[");

        for (int i = 0; i < frames.size(); i++) {
            if (i > 0) {
                body.append(",");
            }

            body.append("\"").append(escape(frames.get(i))).append("\"");
        }

        body.append("]}");

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(ENDPOINT))
                .timeout(Duration.ofSeconds(8))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        body.toString(),
                        StandardCharsets.UTF_8
                ))
                .build();

        return client.sendAsync(
                        request,
                        HttpResponse.BodyHandlers.discarding()
                )
                .thenApply(response -> {
                    int status = response.statusCode();

                    if (status >= 200 && status < 300) {
                        plugin.getLogger().info(
                                "[Telemetry] " + eventType + " submitted successfully."
                        );
                        return true;
                    }

                    plugin.getLogger().warning(
                            "[Telemetry] " + eventType +
                                    " rejected. HTTP status: " + status
                    );

                    return false;
                })
                .exceptionally(error -> {
                    plugin.getLogger().warning(
                            "[Telemetry] Request failed: " +
                                    error.getClass().getSimpleName() +
                                    " - " + error.getMessage()
                    );

                    return false;
                });
    }

    private String loadInstallId() {
        try {
            Files.createDirectories(installIdFile.getParent());

            if (Files.exists(installIdFile)) {
                String existing = Files.readString(installIdFile).trim();

                if (!existing.isEmpty()) {
                    return existing;
                }
            }

            String generated = UUID.randomUUID().toString();

            Files.writeString(installIdFile, generated);

            return generated;

        } catch (IOException exception) {
            plugin.getLogger().warning(
                    "Could not persist telemetry installation ID."
            );

            return UUID.randomUUID().toString();
        }
    }

    private boolean isEnabled() {
        return plugin.getConfig().getBoolean("telemetry.enabled", true);
    }

    private String escape(String value) {
        if (value == null) {
            return "";
        }

        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\b", "\\b")
                .replace("\f", "\\f")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }
}
