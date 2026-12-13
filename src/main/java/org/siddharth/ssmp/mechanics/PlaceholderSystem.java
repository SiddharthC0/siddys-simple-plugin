package org.siddharth.ssmp.mechanics;

import org.bukkit.Bukkit;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.siddharth.ssmp.SiddysSimplePlugin;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

public class PlaceholderSystem {

    private final SiddysSimplePlugin plugin;
    private final RankSystem ranks;

    private final Map<String, Function<Player, String>> placeholders =
            new HashMap<>();

    private final Set<String> reportedFailures = new HashSet<>();

    private double tps = 20.0;
    private long lastTickTime = System.nanoTime();
    private BukkitTask tpsTask;

    public PlaceholderSystem(SiddysSimplePlugin plugin, RankSystem ranks) {
        this.plugin = plugin;
        this.ranks = ranks;

        registerDefaults();
        startTpsTracker();
    }

    public String get(Player player, String name) {
        if (name == null || name.isBlank()) {
            return null;
        }

        String key = normalize(name);
        Function<Player, String> provider = placeholders.get(key);

        if (provider == null) {
            return null;
        }

        return evaluate(key, provider, player);
    }

    private String evaluate(
            String name,
            Function<Player, String> provider,
            Player player
    ) {
        if (provider == null || player == null) {
            return "";
        }

        try {
            String value = provider.apply(player);

            // Successful execution clears the previous failure.
            reportedFailures.remove(name);

            return value == null ? "" : value;

        } catch (Exception exception) {

            // Report each placeholder failure only once.
            if (reportedFailures.add(name)) {
                plugin.getLogger().warning(
                        "Placeholder '%" + name
                                + "%' failed. Further identical failures "
                                + "will be suppressed until it recovers."
                );

                plugin.reportException(exception);
            }

            return "";
        }
    }

    private void startTpsTracker() {
        lastTickTime = System.nanoTime();

        tpsTask = Bukkit.getScheduler().runTaskTimer(
                plugin,
                () -> {
                    long now = System.nanoTime();
                    long elapsed = now - lastTickTime;
                    lastTickTime = now;

                    if (elapsed <= 0) {
                        return;
                    }

                    double currentTps = 1_000_000_000.0 / elapsed;

                    if (currentTps > 20.0) {
                        currentTps = 20.0;
                    }

                    tps = (tps * 0.8) + (currentTps * 0.2);
                },
                1L,
                1L
        );
    }

    public void stop() {
        if (tpsTask != null) {
            tpsTask.cancel();
            tpsTask = null;
        }
    }

    private void registerDefaults() {
        register("player", Player::getName);
        register("player_name", Player::getName);
        register("realname", Player::getName);

        register("player_health", player ->
                String.valueOf(
                        Math.round(player.getHealth() * 10.0) / 10.0
                )
        );

        register("player_max_health", player -> {
            var attribute = player.getAttribute(Attribute.MAX_HEALTH);

            return attribute == null
                    ? ""
                    : String.valueOf(
                    Math.round(attribute.getValue() * 10.0) / 10.0
            );
        });

        register("player_food", player ->
                String.valueOf(player.getFoodLevel())
        );

        register("player_level", player ->
                String.valueOf(player.getLevel())
        );

        register("player_world", player ->
                player.getWorld().getName()
        );

        register("player_x", player ->
                String.valueOf(player.getLocation().getBlockX())
        );

        register("player_y", player ->
                String.valueOf(player.getLocation().getBlockY())
        );

        register("player_z", player ->
                String.valueOf(player.getLocation().getBlockZ())
        );

        register("ssmp_player_rank", player ->
                ranks == null ? "" : ranks.getPlayerRank(player)
        );

        register("ssmp_player_rank_name", player ->
                ranks == null ? "" : ranks.getPlayerRankDisplayName(player)
        );

        register("ssmp_balance", player -> {
            if (plugin.getEconomy() == null) {
                return "";
            }

            return String.valueOf(
                    plugin.getEconomy().getPlayerBalance(player)
            );
        });

        register("ssmp_player_prefix", player ->
                ranks == null ? "" : ranks.getPlayerPrefix(player)
        );

        register("ssmp_player_suffix", player ->
                ranks == null ? "" : ranks.getPlayerSuffix(player)
        );

        register("server_online", player ->
                String.valueOf(Bukkit.getOnlinePlayers().size())
        );

        register("server_max_players", player ->
                String.valueOf(Bukkit.getMaxPlayers())
        );

        register("server_tps", player ->
                String.valueOf(Math.round(tps * 100.0) / 100.0)
        );
    }

    public void register(
            String name,
            Function<Player, String> provider
    ) {
        if (name == null || name.isBlank() || provider == null) {
            return;
        }

        String key = normalize(name);

        placeholders.put(key, provider);
        reportedFailures.remove(key);
    }

    public void unregister(String name) {
        if (name == null || name.isBlank()) {
            return;
        }

        String key = normalize(name);

        placeholders.remove(key);
        reportedFailures.remove(key);
    }

    public boolean exists(String name) {
        if (name == null || name.isBlank()) {
            return false;
        }

        return placeholders.containsKey(normalize(name));
    }

    public String replace(Player player, String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }

        if (player == null) {
            return text;
        }

        String result = text;

        for (Map.Entry<String, Function<Player, String>> entry :
                placeholders.entrySet()) {

            String value = evaluate(
                    entry.getKey(),
                    entry.getValue(),
                    player
            );

            result = result.replace(
                    "%" + entry.getKey() + "%",
                    value
            );
        }

        return result;
    }

    private String normalize(String name) {
        return name.replace("%", "").toLowerCase(
                java.util.Locale.ROOT
        );
    }

    public Map<String, Function<Player, String>> getPlaceholders() {
        return Map.copyOf(placeholders);
    }
}
