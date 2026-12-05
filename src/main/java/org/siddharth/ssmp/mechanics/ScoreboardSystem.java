package org.siddharth.ssmp.mechanics;

import io.papermc.paper.scoreboard.numbers.NumberFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.siddharth.ssmp.mechanics.PlaceholderSystem;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ScoreboardSystem implements Listener {

    private static final String OBJECTIVE_NAME = "SiddysSimplePlugin";
    private static final String SETTING = "interface.scoreboard";
    private static final int MAX_LINES = 15;
    private static final Pattern HEX = Pattern.compile("&#([A-Fa-f0-9]{6})");
    private static final LegacyComponentSerializer SERIALIZER = LegacyComponentSerializer.builder().character('\u00A7').hexColors().useUnusualXRepeatedCharacterHexFormat().build();

    private static final String[] ENTRIES = {
            "§0","§1","§2","§3","§4","§5","§6","§7","§8","§9","§a","§b","§c","§d","§e","§f"
    };

    private final JavaPlugin plugin;
    private final File scoreboardFolder;
    private final File configFile;
    private final ScoreboardAnimations animations;
    private final Map<UUID, Board> boards = new HashMap<>();

    private YamlConfiguration config;
    private PlayerInformationSystem playerInformationSystem;
    private BukkitTask updateTask;
    private Method placeholderMethod;
    private List<String> lineTemplates = new ArrayList<>();
    private String titleTemplate = "&6&lSSMP";
    private int updateTicks = 2;
    private long ticks;

    public ScoreboardSystem(JavaPlugin plugin) {
        this.plugin = plugin;

        scoreboardFolder = new File(plugin.getDataFolder(), "scoreboard");
        configFile = new File(scoreboardFolder, "config.yml");

        loadConfig();

        animations = new ScoreboardAnimations(plugin, scoreboardFolder);

        loadValues();
    }

    public void setPlayerInformationSystem(PlayerInformationSystem system) {
        this.playerInformationSystem = system;

        for (Player player : Bukkit.getOnlinePlayers()) {
            refreshPlayer(player);
        }
    }

    private boolean isEnabled(Player player) {
        if (!config.getBoolean("enabled", true)) {
            return false;
        }

        return playerInformationSystem == null || playerInformationSystem.isEnabled(player, SETTING);
    }



    private void loadConfig() {
        if (!scoreboardFolder.exists() && !scoreboardFolder.mkdirs()) {
            throw new RuntimeException("Could not create scoreboard directory.");
        }

        if (!configFile.exists()) {
            try {
                if (!configFile.createNewFile()) {
                    throw new IOException("Could not create scoreboard config.");
                }
            } catch (IOException e) {
                throw new RuntimeException("Could not create scoreboard config.", e);
            }
        }

        config = YamlConfiguration.loadConfiguration(configFile);

        config.addDefault("enabled", true);
        config.addDefault("update_ticks", 2);
        config.addDefault("title", "<title_shine>");

        config.addDefault("lines.1", "&7Welcome, &f%player%");
        config.addDefault("lines.2", "");
        config.addDefault("lines.3", "&fBalance: &a$%ssmp_balance%");
        config.addDefault("lines.4", "&fOnline: &e%online%&7/&e%max_players%");
        config.addDefault("lines.5", "");
        config.addDefault("lines.6", "&7World: &f%world%");
        config.addDefault("lines.7", "&7XYZ: &f%x% %y% %z%");
        config.addDefault("lines.8", "");
        config.addDefault("lines.9", "&7Made with <rainbow_heart>");

        config.options().copyDefaults(true);

        try {
            config.save(configFile);
        } catch (IOException e) {
            throw new RuntimeException("Could not save scoreboard config.", e);
        }
    }



    private void loadValues() {
        titleTemplate = config.getString("title", "&6&lSSMP");
        updateTicks = Math.max(1, config.getInt("update_ticks", 2));
        lineTemplates = new ArrayList<>();

        ConfigurationSection section = config.getConfigurationSection("lines");

        if (section != null) {
            for (String key : section.getKeys(false)) {
                lineTemplates.add(section.getString(key, ""));
            }
        }

        if (lineTemplates.size() > MAX_LINES) {
            plugin.getLogger().warning("Scoreboard has " + lineTemplates.size() + " lines but the client only shows " + MAX_LINES + ", extra lines are ignored.");
            lineTemplates = new ArrayList<>(lineTemplates.subList(0, MAX_LINES));
        }
    }

    public void start() {
        if (updateTask != null || !config.getBoolean("enabled", true)) {return;}
        updateTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, updateTicks);
    }

    public void stop() {
        if (updateTask != null) {
            updateTask.cancel();
            updateTask = null;
        }

        for (Player player : Bukkit.getOnlinePlayers()) {
            removeScoreboard(player);
        }

        boards.clear();
    }


    public void reload() {
        stop();
        loadConfig();
        animations.load();
        loadValues();
        placeholderMethod = null;
        start();
    }


    private void tick() {
        ticks += updateTicks;

        for (Player player : Bukkit.getOnlinePlayers()) {
            refreshPlayer(player);
        }
    }

    public void refreshPlayer(Player player) {
        if (!isEnabled(player)) {
            removeScoreboard(player);
            return;
        }

        Board board = boards.get(player.getUniqueId());

        if (board == null) {
            board = createBoard(player);
        }

        updateBoard(player, board);
    }

    private Board createBoard(Player player) {
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getNewScoreboard();
        Objective objective = scoreboard.registerNewObjective(OBJECTIVE_NAME, Criteria.DUMMY, Component.empty());

        objective.numberFormat(NumberFormat.blank());
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);

        int size = lineTemplates.size();
        Team[] teams = new Team[size];

        for (int i = 0; i < size; i++) {
            teams[i] = scoreboard.registerNewTeam("line_" + i);
            teams[i].addEntry(ENTRIES[i]);

            Score score = objective.getScore(ENTRIES[i]);
            score.setScore(size - i);
            score.numberFormat(NumberFormat.blank());
        }

        Board board = new Board(scoreboard, player.getScoreboard(), objective, teams);

        boards.put(player.getUniqueId(), board);
        player.setScoreboard(scoreboard);

        return board;
    }

    private void removeScoreboard(Player player) {
        Board board = boards.remove(player.getUniqueId());

        if (board != null && player.getScoreboard() == board.scoreboard) {
            player.setScoreboard(board.previous != null ? board.previous : Bukkit.getScoreboardManager().getMainScoreboard());
        }
    }

    private void updateBoard(Player player, Board board) {
        if (player.getScoreboard() != board.scoreboard) {
            player.setScoreboard(board.scoreboard);
        }

        Map<String, String> values = values(player);
        String title = render(player, titleTemplate, values);

        if (!title.equals(board.title)) {
            board.objective.displayName(SERIALIZER.deserialize(title));
            board.title = title;
        }

        for (int i = 0; i < board.teams.length; i++) {
            String line = render(player, lineTemplates.get(i), values);

            if (!line.equals(board.lines[i])) {
                board.teams[i].prefix(SERIALIZER.deserialize(line));
                board.lines[i] = line;
            }
        }
    }

    private Map<String, String> values(Player player) {
        Location location = player.getLocation();
        Map<String, String> values = new HashMap<>();

        values.put("%player%", player.getName());
        values.put("%online%", String.valueOf(Bukkit.getOnlinePlayers().size()));
        values.put("%max_players%", String.valueOf(Bukkit.getMaxPlayers()));
        values.put("%world%", player.getWorld().getName());
        values.put("%health%", String.valueOf(Math.max(0, (int) Math.ceil(player.getHealth()))));
        values.put("%x%", String.valueOf(location.getBlockX()));
        values.put("%y%", String.valueOf(location.getBlockY()));
        values.put("%z%", String.valueOf(location.getBlockZ()));
        values.put("%balance%", "%ssmp_balance%");

        return values;
    }

    private String render(Player player, String template, Map<String, String> values) {
        String line = animations.apply(template, ticks);

        for (Map.Entry<String, String> value : values.entrySet()) {
            line = line.replace(value.getKey(), value.getValue());
        }

        return color(resolvePlaceholders(player, line));
    }

    private String resolvePlaceholders(Player player, String line) {
        if (plugin instanceof org.siddharth.ssmp.SiddysSimplePlugin ssmp) {
            PlaceholderSystem placeholders = ssmp.getPlaceholderSystem();

            if (placeholders != null) {
                line = placeholders.replace(player, line);
            }
        }

        if (line.indexOf('%') < 0) {
            return line;
        }

        Method method = placeholderMethod != null ? placeholderMethod : findPlaceholderMethod();

        if (method == null) {
            return line;
        }

        try {
            Object result = method.invoke(null, player, line);

            if (result instanceof String text) {
                line = text;
            }
        } catch (ReflectiveOperationException ignored) {
        }

        return line;
    }

    private Method findPlaceholderMethod() {
        Plugin placeholderApi = Bukkit.getPluginManager().getPlugin("PlaceholderAPI");

        if (placeholderApi == null) {
            return null;
        }

        try {
            Class<?> type = Class.forName("me.clip.placeholderapi.PlaceholderAPI", true, placeholderApi.getClass().getClassLoader());

            placeholderMethod = type.getMethod("setPlaceholders", OfflinePlayer.class, String.class);
        } catch (ReflectiveOperationException e) {
            placeholderMethod = null;
        }

        return placeholderMethod;
    }

    private String color(String text) {
        Matcher matcher = HEX.matcher(text);
        StringBuilder result = new StringBuilder();

        while (matcher.find()) {
            StringBuilder hex = new StringBuilder("&x");

            for (char digit : matcher.group(1).toCharArray()) {
                hex.append('&').append(digit);
            }

            matcher.appendReplacement(result, Matcher.quoteReplacement(hex.toString()));
        }

        matcher.appendTail(result);

        return ChatColor.translateAlternateColorCodes('&', result.toString());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Bukkit.getScheduler().runTask(plugin, () -> refreshPlayer(event.getPlayer()));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        boards.remove(event.getPlayer().getUniqueId());
    }

    private static final class Board {

        private final Scoreboard scoreboard;
        private final Scoreboard previous;
        private final Objective objective;
        private final Team[] teams;
        private final String[] lines;
        private String title;

        private Board(Scoreboard scoreboard, Scoreboard previous, Objective objective, Team[] teams) {
            this.scoreboard = scoreboard;
            this.previous = previous;
            this.objective = objective;
            this.teams = teams;
            this.lines = new String[teams.length];
        }
    }
}