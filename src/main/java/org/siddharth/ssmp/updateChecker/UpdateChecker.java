
package org.siddharth.ssmp.updateChecker;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.jar.JarFile;
import java.util.regex.Pattern;

public class UpdateChecker implements Listener {

    private static final String RELEASES_URL =
            "https://api.github.com/repos/SiddharthC0/siddys-simple-plugin/releases?per_page=10";

    private static final String ISSUE_TRACKER =
            "https://github.com/SiddharthC0/siddys-simple-plugin/issues";

    private final JavaPlugin plugin;
    private final File configFile;
    private final HttpClient httpClient;

    private volatile List<String> notification = new ArrayList<>();

    public UpdateChecker(JavaPlugin plugin) {
        this.plugin = plugin;
        this.configFile = new File(
                plugin.getDataFolder(),
                "SiddysSimplePlugin-update.txt"
        );

        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    public void check() {
        if (!isUpdateCheckEnabled()) {
            plugin.getLogger().info("Update checking is disabled.");
            return;
        }

        plugin.getServer().getPluginManager().registerEvents(this, plugin);

        String currentVersion = plugin.getDescription().getVersion();

        File updateFolder = Bukkit.getUpdateFolderFile();

        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(RELEASES_URL))
                        .header("User-Agent", "SiddharthC0/siddys-simple-plugin")
                        .header("Accept", "application/vnd.github+json")
                        .timeout(Duration.ofSeconds(20))
                        .GET()
                        .build();

                HttpResponse<String> response = httpClient.send(
                        request,
                        HttpResponse.BodyHandlers.ofString()
                );

                if (response.statusCode() != 200) {
                    plugin.getLogger().warning(
                            "Could not check for updates. HTTP Status: "
                                    + response.statusCode()
                    );
                    return;
                }

                JsonArray releases =
                        JsonParser.parseString(response.body()).getAsJsonArray();

                JsonObject latest = findLatestStableRelease(releases);

                if (latest == null) {
                    plugin.getLogger().warning("No stable GitHub releases found.");
                    return;
                }

                String latestVersion = latest.get("tag_name").getAsString();
                String releaseUrl = latest.get("html_url").getAsString();

                int comparison = compareVersions(currentVersion, latestVersion);

                if (comparison < 0) {
                    plugin.getLogger().info(
                            "A new SSMP version is available: " + latestVersion
                    );

                    JsonObject asset = findPluginAsset(latest, latestVersion);

                    if (asset == null) {
                        plugin.getLogger().warning(
                                "The latest release does not contain the expected plugin JAR."
                        );

                        setNotification(List.of(
                                ChatColor.GOLD + "[SSMP] "
                                        + ChatColor.YELLOW + "A new version is available!",
                                ChatColor.GRAY + "Current: " + currentVersion
                                        + " | Latest: " + latestVersion,
                                ChatColor.RED + "Automatic download unavailable.",
                                ChatColor.GREEN + "Download: " + releaseUrl
                        ));

                        return;
                    }

                    downloadAndStage(asset, latestVersion, updateFolder);

                    setNotification(List.of(
                            ChatColor.GOLD + "[SSMP] "
                                    + ChatColor.GREEN + "An update has been downloaded!",
                            ChatColor.GRAY + "Current: " + currentVersion
                                    + " | Latest: " + latestVersion,
                            ChatColor.YELLOW + "Restart the server to install the update.",
                            ChatColor.GREEN + "Release: " + releaseUrl
                    ));

                } else if (comparison > 0) {
                    setNotification(List.of(
                            ChatColor.GOLD + "[SSMP] "
                                    + ChatColor.LIGHT_PURPLE
                                    + "You're running a development build!",
                            ChatColor.GRAY + "Installed: " + currentVersion
                                    + " | Latest release: " + latestVersion,
                            ChatColor.YELLOW + "Report bugs: " + ISSUE_TRACKER
                    ));

                    plugin.getLogger().info(
                            "SSMP is running a newer development version than the latest GitHub release."
                    );

                } else {
                    plugin.getLogger().info("SSMP is up to date!");
                    setNotification(List.of());
                }

            } catch (Exception exception) {
                plugin.getLogger().warning(
                        "Update check failed: " + exception.getMessage()
                );
            }
        });
    }

    private JsonObject findLatestStableRelease(JsonArray releases) {
        for (JsonElement element : releases) {
            JsonObject release = element.getAsJsonObject();

            if (release.has("draft")
                    && release.get("draft").getAsBoolean()) {
                continue;
            }

            if (release.has("prerelease")
                    && release.get("prerelease").getAsBoolean()) {
                continue;
            }

            return release;
        }

        return null;
    }

    private JsonObject findPluginAsset(
            JsonObject release,
            String latestVersion
    ) {
        String version = normalizeVersion(latestVersion);

        String expectedName = plugin.getName() + "-" + version + ".jar";

        JsonArray assets = release.getAsJsonArray("assets");

        if (assets == null) {
            return null;
        }

        for (JsonElement element : assets) {
            JsonObject asset = element.getAsJsonObject();

            if (asset.has("name")
                    && asset.get("name").getAsString().equalsIgnoreCase(expectedName)) {
                return asset;
            }
        }

        return null;
    }

    private void downloadAndStage(
            JsonObject asset,
            String latestVersion,
            File updateFolder
    ) throws Exception {

        String downloadUrl = asset.get("browser_download_url").getAsString();
        String assetName = asset.get("name").getAsString();
        File targetFile = new File(updateFolder, assetName);
        Files.createDirectories(updateFolder.toPath());

        File temporaryFile = new File(
                updateFolder,
                assetName + ".download"
        );

        try {
            plugin.getLogger().info(
                    "Downloading SSMP " + latestVersion + "..."
            );

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(downloadUrl))
                    .header("User-Agent", "SiddharthC0/siddys-simple-plugin")
                    .timeout(Duration.ofMinutes(5))
                    .GET()
                    .build();

            HttpResponse<InputStream> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofInputStream()
            );

            if (response.statusCode() != 200) {
                response.body().close();

                throw new IOException(
                        "GitHub download failed. HTTP Status: "
                                + response.statusCode()
                );
            }

            try (InputStream input = response.body()) {
                Files.copy(
                        input,
                        temporaryFile.toPath(),
                        StandardCopyOption.REPLACE_EXISTING
                );
            }

            if (Files.size(temporaryFile.toPath()) == 0) {
                throw new IOException("Downloaded JAR is empty.");
            }

            verifyDigest(temporaryFile, asset);
            verifyPluginJar(temporaryFile, latestVersion);

            Files.move(
                    temporaryFile.toPath(),
                    targetFile.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE
            );

            plugin.getLogger().info(
                    "SSMP " + latestVersion + " has been staged successfully."
            );

            plugin.getLogger().info(
                    "Restart the server to install the update."
            );

        } catch (Exception exception) {
            Files.deleteIfExists(temporaryFile.toPath());
            throw exception;
        }
    }

    private void verifyDigest(File file, JsonObject asset) throws Exception {
        if (!asset.has("digest") || asset.get("digest").isJsonNull()) {
            throw new IOException(
                    "GitHub did not provide a SHA-256 digest. Update rejected."
            );
        }

        String expectedDigest = asset.get("digest").getAsString();

        if (!expectedDigest.toLowerCase(Locale.ROOT).startsWith("sha256:")) {
            throw new IOException("Unsupported release digest algorithm.");
        }

        expectedDigest = expectedDigest.substring("sha256:".length());

        MessageDigest digest = MessageDigest.getInstance("SHA-256");

        try (InputStream input = Files.newInputStream(file.toPath())) {
            byte[] buffer = new byte[8192];
            int bytesRead;

            while ((bytesRead = input.read(buffer)) != -1) {
                digest.update(buffer, 0, bytesRead);
            }
        }

        String actualDigest = HexFormat.of().formatHex(digest.digest());

        if (!actualDigest.equalsIgnoreCase(expectedDigest)) {
            throw new IOException(
                    "SHA-256 verification failed. Update rejected."
            );
        }
    }

    private void verifyPluginJar(File file, String expectedVersion)
            throws Exception {

        try (JarFile jar = new JarFile(file)) {
            var entry = jar.getJarEntry("plugin.yml");

            if (entry == null) {
                throw new IOException(
                        "Downloaded JAR does not contain plugin.yml."
                );
            }

            try (InputStream input = jar.getInputStream(entry)) {
                PluginDescriptionFile description =
                        new PluginDescriptionFile(input);

                if (!description.getName().equalsIgnoreCase(plugin.getName())) {
                    throw new IOException(
                            "Downloaded JAR belongs to a different plugin."
                    );
                }

                if (!description.getMain().equals(
                        plugin.getDescription().getMain())) {
                    throw new IOException(
                            "Downloaded JAR has a different main class."
                    );
                }

                if (compareVersions(description.getVersion(), expectedVersion) != 0) {
                    throw new IOException(
                            "Downloaded JAR version does not match the release."
                    );
                }
            }
        }
    }

    private void setNotification(List<String> messages) {
        notification = List.copyOf(messages);

        if (!notification.isEmpty()) {
            plugin.getServer().getScheduler().runTask(plugin, () ->
                    notification.forEach(Bukkit::broadcastMessage)
            );
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        notification.forEach(event.getPlayer()::sendMessage);
    }

    private boolean isUpdateCheckEnabled() {
        try {
            if (!configFile.exists()) {
                File parent = configFile.getParentFile();

                if (parent != null) {
                    Files.createDirectories(parent.toPath());
                }

                Files.writeString(
                        configFile.toPath(),
                        "checkupdate=true\n"
                );
            }

            for (String line : Files.readAllLines(configFile.toPath())) {
                line = line.trim();

                if (line.startsWith("checkupdate=")) {
                    return Boolean.parseBoolean(
                            line.substring("checkupdate=".length()).trim()
                    );
                }
            }

        } catch (IOException exception) {
            plugin.getLogger().warning(
                    "Could not read update configuration: "
                            + exception.getMessage()
            );
        }

        return true;
    }

    private String normalizeVersion(String version) {
        return version.trim()
                .replaceFirst("(?i)^.*?v(?=\\d)", "")
                .split("[-+]")[0];
    }

    private int compareVersions(String current, String latest) {
        String[] currentParts = normalizeVersion(current).split("\\.");
        String[] latestParts = normalizeVersion(latest).split("\\.");

        int length = Math.max(currentParts.length, latestParts.length);

        for (int i = 0; i < length; i++) {
            int currentPart = i < currentParts.length
                    ? Integer.parseInt(currentParts[i]) : 0;

            int latestPart = i < latestParts.length
                    ? Integer.parseInt(latestParts[i]) : 0;

            if (currentPart != latestPart) {
                return Integer.compare(currentPart, latestPart);
            }
        }

        return 0;
    }
}
