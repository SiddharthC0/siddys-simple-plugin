package org.siddharth.ssmp.mechanics;

import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.configuration.file.YamlConfiguration;
import org.siddharth.ssmp.SiddysSimplePlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

public class RankSystem {

    private final File rankFolder;
    private final File ranksFile;
    private final File playersFile;

    private YamlConfiguration ranks;
    private YamlConfiguration players;

    public RankSystem(SiddysSimplePlugin plugin) {
        rankFolder = new File(plugin.getDataFolder(), "ranks");
        ranksFile = new File(rankFolder, "ranks.yml");
        playersFile = new File(rankFolder, "players.yml");

        createFiles();
    }

    private void createFiles() {
        if (!rankFolder.exists()) {
            rankFolder.mkdirs();
        }

        try {
            if (!ranksFile.exists()) {
                ranksFile.createNewFile();
            }

            if (!playersFile.exists()) {
                playersFile.createNewFile();
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }

        ranks = YamlConfiguration.loadConfiguration(ranksFile);
        players = YamlConfiguration.loadConfiguration(playersFile);

        if (!ranks.contains("ranks.default")) {
            ranks.set("ranks.default.display-name", "Member");
            ranks.set("ranks.default.prefix", "&7[Member] ");
            ranks.set("ranks.default.suffix", "");
            ranks.set("ranks.default.inherits", List.of());

            saveRanks();
        }

        migratePlayerRanks();
    }

    private void migratePlayerRanks() {
        if (!players.isConfigurationSection("players")) {
            return;
        }

        boolean changed = false;

        for (String uuid : players.getConfigurationSection("players").getKeys(false)) {
            String path = "players." + uuid;

            if (players.contains(path + ".ranks")) {
                continue;
            }

            String oldRank = players.getString(path + ".rank");

            if (oldRank != null && rankExists(oldRank)) {
                players.set(path + ".ranks", List.of(oldRank.toLowerCase()));
                changed = true;
            }
        }

        if (changed) {
            savePlayers();
        }
    }

    public boolean createRank(
            String rank,
            String displayName,
            String prefix,
            String suffix
    ) {
        if (rank == null || rank.isBlank()) {
            return false;
        }

        rank = rank.toLowerCase();

        if (rankExists(rank)) {
            return false;
        }

        ranks.set("ranks." + rank + ".display-name", displayName);
        ranks.set("ranks." + rank + ".prefix", prefix);
        ranks.set("ranks." + rank + ".suffix", suffix);
        ranks.set("ranks." + rank + ".inherits", List.of());

        saveRanks();

        return true;
    }

    public boolean deleteRank(String rank) {
        if (!rankExists(rank) || rank.equalsIgnoreCase("default")) {
            return false;
        }

        ranks.set("ranks." + rank.toLowerCase(), null);

        saveRanks();

        return true;
    }

    public boolean rankExists(String rank) {
        if (rank == null || rank.isBlank()) {
            return false;
        }

        return ranks.contains("ranks." + rank.toLowerCase());
    }

    public List<String> getRanks() {
        return ranks.getConfigurationSection("ranks") == null
                ? List.of()
                : List.copyOf(
                ranks.getConfigurationSection("ranks").getKeys(false)
        );
    }

    // MULTI-RANK SYSTEM

    public boolean setPlayerRanks(Player player, List<String> assignedRanks) {
        if (player == null || assignedRanks == null) {
            return false;
        }

        LinkedHashSet<String> validatedRanks = new LinkedHashSet<>();

        for (String rank : assignedRanks) {
            if (!rankExists(rank)) {
                return false;
            }

            validatedRanks.add(rank.toLowerCase());
        }

        String path = "players." + player.getUniqueId();

        List<String> rankList = new ArrayList<>(validatedRanks);

        players.set(path + ".ranks", rankList);

        // Keep the old single-rank field synchronized.
        if (rankList.isEmpty()) {
            players.set(path + ".rank", null);
        } else {
            players.set(path + ".rank", rankList.getFirst());
        }

        players.set(path + ".name", player.getName());

        savePlayers();

        return true;
    }

    public boolean addPlayerRank(Player player, String rank) {
        if (player == null || !rankExists(rank)) {
            return false;
        }

        List<String> assignedRanks = new ArrayList<>(
                getAssignedPlayerRanks(player)
        );

        if (assignedRanks.contains(rank.toLowerCase())) {
            return false;
        }

        assignedRanks.add(rank.toLowerCase());

        return setPlayerRanks(player, assignedRanks);
    }

    public boolean removePlayerRank(Player player, String rank) {
        if (player == null || rank == null) {
            return false;
        }

        List<String> assignedRanks = new ArrayList<>(
                getAssignedPlayerRanks(player)
        );

        if (!assignedRanks.removeIf(existing ->
                existing.equalsIgnoreCase(rank))) {
            return false;
        }

        return setPlayerRanks(player, assignedRanks);
    }

    public List<String> getAssignedPlayerRanks(Player player) {
        if (player == null) {
            return List.of();
        }

        String path = "players." + player.getUniqueId() + ".ranks";

        List<String> storedRanks;

        if (players.contains(path)) {
            storedRanks = players.getStringList(path);
        } else {
            String oldRank = players.getString(
                    "players." + player.getUniqueId() + ".rank"
            );

            if (oldRank == null) {
                return List.of();
            }

            storedRanks = List.of(oldRank);
        }

        LinkedHashSet<String> validRanks = new LinkedHashSet<>();

        for (String rank : storedRanks) {
            if (rankExists(rank)) {
                validRanks.add(rank.toLowerCase());
            }
        }

        return List.copyOf(validRanks);
    }

    public List<String> getPlayerRanks(Player player) {
        if (player == null) {
            return List.of();
        }

        List<String> assignedRanks = getAssignedPlayerRanks(player);

        return assignedRanks.isEmpty()
                ? List.of("default")
                : assignedRanks;
    }

    // BACKWARD COMPATIBILITY

    public boolean setPlayerRank(Player player, String rank) {
        if (!rankExists(rank)) {
            return false;
        }

        return setPlayerRanks(player, List.of(rank));
    }

    public boolean removePlayerRank(Player player) {
        if (player == null) {
            return false;
        }

        String path = "players." + player.getUniqueId();

        if (!players.contains(path + ".rank")
                && !players.contains(path + ".ranks")) {
            return false;
        }

        players.set(path + ".rank", null);
        players.set(path + ".ranks", null);

        savePlayers();

        return true;
    }

    public String getPlayerRank(Player player) {
        if (player == null) {
            return "default";
        }

        List<String> assignedRanks = getAssignedPlayerRanks(player);

        return assignedRanks.isEmpty()
                ? "default"
                : assignedRanks.getFirst();
    }

    // RANK INFORMATION

    public String getRankDisplayName(String rank) {
        if (!rankExists(rank)) {
            return null;
        }

        return ranks.getString(
                "ranks." + rank.toLowerCase() + ".display-name",
                rank
        );
    }

    public String getRankPrefix(String rank) {
        if (!rankExists(rank)) {
            return null;
        }

        return color(ranks.getString(
                "ranks." + rank.toLowerCase() + ".prefix",
                ""
        ));
    }

    public String getRankSuffix(String rank) {
        if (!rankExists(rank)) {
            return null;
        }

        return color(ranks.getString(
                "ranks." + rank.toLowerCase() + ".suffix",
                ""
        ));
    }

    public String getPlayerPrefix(Player player) {
        return getRankPrefix(getPlayerRank(player));
    }

    public String getPlayerSuffix(Player player) {
        return getRankSuffix(getPlayerRank(player));
    }

    public String getPlayerRankDisplayName(Player player) {
        return getRankDisplayName(getPlayerRank(player));
    }

    // RANK CONFIGURATION

    public boolean setRankDisplayName(String rank, String displayName) {
        if (!rankExists(rank)) {
            return false;
        }

        ranks.set("ranks." + rank.toLowerCase() + ".display-name", displayName);

        saveRanks();

        return true;
    }

    public boolean setRankPrefix(String rank, String prefix) {
        if (!rankExists(rank)) {
            return false;
        }

        ranks.set("ranks." + rank.toLowerCase() + ".prefix", prefix);

        saveRanks();

        return true;
    }

    public boolean setRankSuffix(String rank, String suffix) {
        if (!rankExists(rank)) {
            return false;
        }

        ranks.set("ranks." + rank.toLowerCase() + ".suffix", suffix);

        saveRanks();

        return true;
    }

    public boolean setRankInheritance(String rank, List<String> inheritedRanks) {
        if (!rankExists(rank)) {
            return false;
        }

        if (inheritedRanks == null) {
            inheritedRanks = List.of();
        }

        for (String inheritedRank : inheritedRanks) {
            if (!rankExists(inheritedRank)
                    || inheritedRank.equalsIgnoreCase(rank)) {
                return false;
            }
        }

        ranks.set(
                "ranks." + rank.toLowerCase() + ".inherits",
                inheritedRanks
        );

        saveRanks();

        return true;
    }

    public List<String> getInheritedRanks(String rank) {
        if (!rankExists(rank)) {
            return List.of();
        }

        return ranks.getStringList(
                "ranks." + rank.toLowerCase() + ".inherits"
        );
    }

    // FILE MANAGEMENT

    private void saveRanks() {
        try {
            ranks.save(ranksFile);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private void savePlayers() {
        try {
            players.save(playersFile);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text);
    }
}
