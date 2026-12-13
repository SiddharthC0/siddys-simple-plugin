
package org.siddharth.ssmp.commands;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class FunCommands implements CommandExecutor, TabCompleter {

    private static final List<String> COMMANDS = List.of(
            "flames", "smoke", "sparkle", "lightningfx",
            "explosionfx", "lavafx", "soulfire", "totemfx",
            "portal", "enderfx", "scare", "creeper",
            "ghast", "burp", "laugh", "yeet",
            "spin", "confuse", "vanishfx", "jumpscare",
            "meteor", "rainbow", "fireworks", "disco",
            "earthquake", "thunderstorm", "confetti", "party",
            "celebrate", "firecircle", "lavashower", "soulstorm"
    );

    private static final List<Particle> PARTY_PARTICLES = List.of(
            Particle.END_ROD,
            Particle.ELECTRIC_SPARK,
            Particle.HAPPY_VILLAGER,
            Particle.NOTE,
            Particle.HEART,
            Particle.WITCH
    );

    @Override
    public boolean onCommand(
            CommandSender sender,
            Command command,
            String label,
            String[] args
    ) {
        String name = command.getName().toLowerCase();

        if (!COMMANDS.contains(name)) {
            return false;
        }

        if (!sender.hasPermission("ssmp.fun." + name)) {
            sender.sendMessage("§cYou don't have permission to use this command.");
            return true;
        }

        if (isGlobalCommand(name)) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                executeEffect(name, player);
            }

            sender.sendMessage("§aTriggered §e" + name + " §afor all online players.");
            return true;
        }

        Player target = getTarget(sender, args);

        if (target == null) {
            sender.sendMessage("§cUsage: /" + name + " <player>");
            return true;
        }

        executeEffect(name, target);
        sender.sendMessage("§aTriggered §e" + name + " §afor §e" + target.getName() + "§a.");
        return true;
    }

    private boolean isGlobalCommand(String name) {
        return switch (name) {
            case "disco", "thunderstorm", "confetti", "party" -> true;
            default -> false;
        };
    }

    private Player getTarget(CommandSender sender, String[] args) {
        if (args.length > 0) {
            Player target = Bukkit.getPlayerExact(args[0]);

            if (target == null) {
                sender.sendMessage("§cThat player is not online.");
            }

            return target;
        }

        if (sender instanceof Player player) {
            return player;
        }

        sender.sendMessage("§cSpecify a player.");
        return null;
    }

    private void executeEffect(String name, Player player) {
        Location location = player.getLocation();
        Location center = location.clone().add(0, 1, 0);

        switch (name) {
            case "flames" ->
                    particle(player, Particle.FLAME, center, 45, 0.5, 0.8, 0.5, 0.02);

            case "smoke" ->
                    particle(player, Particle.SMOKE, center, 55, 0.6, 0.8, 0.6, 0.04);

            case "sparkle" ->
                    particle(player, Particle.END_ROD, center, 65, 0.8, 1.0, 0.8, 0.08);

            case "lightningfx" ->
                    player.getWorld().strikeLightningEffect(location);

            case "explosionfx" -> {
                particle(player, Particle.POOF, center, 35, 0.8, 0.8, 0.8, 0.15);
                player.playSound(location, Sound.ENTITY_GENERIC_EXPLODE, 1f, 1f);
            }

            case "lavafx" ->
                    particle(player, Particle.LAVA, center, 35, 0.6, 0.8, 0.6, 0.1);

            case "soulfire" ->
                    particle(player, Particle.SOUL_FIRE_FLAME, center, 45, 0.6, 0.8, 0.6, 0.02);

            case "totemfx" -> {
                particle(player, Particle.TOTEM_OF_UNDYING, center, 80, 0.8, 1.0, 0.8, 0.5);
                player.playSound(location, Sound.ITEM_TOTEM_USE, 1f, 1f);
            }

            case "portal" ->
                    particle(player, Particle.PORTAL, center, 100, 0.8, 1.0, 0.8, 1.0);

            case "enderfx" -> {
                particle(player, Particle.PORTAL, center, 90, 0.6, 0.8, 0.6, 1.0);
                player.playSound(location, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1f);
            }

            case "scare", "jumpscare" -> {
                player.playSound(location, Sound.ENTITY_CREEPER_PRIMED, 1f, 0.7f);
                player.sendTitle("§4§lBOO!", "§cYou have been surprised.", 5, 35, 10);
                particle(player, Particle.SMOKE, center, 70, 0.8, 1.0, 0.8, 0.1);
            }

            case "creeper" ->
                    player.playSound(location, Sound.ENTITY_CREEPER_PRIMED, 1f, 1f);

            case "ghast" ->
                    player.playSound(location, Sound.ENTITY_GHAST_AMBIENT, 1f, 1f);

            case "burp" ->
                    player.playSound(location, Sound.ENTITY_PLAYER_BURP, 1f, 1f);

            case "laugh" ->
                    player.playSound(location, Sound.ENTITY_VILLAGER_YES, 1f, 1.2f);

            case "yeet" ->
                    player.setVelocity(new Vector(0, 1.2, 0));

            case "spin" ->
                    player.setRotation(location.getYaw() + 180, location.getPitch());

            case "confuse" ->
                    player.addPotionEffect(new PotionEffect(
                            PotionEffectType.NAUSEA, 20 * 5, 0, false, false, true
                    ));

            case "vanishfx" -> {
                particle(player, Particle.SMOKE, center, 70, 0.5, 0.8, 0.5, 0.1);
                particle(player, Particle.PORTAL, center, 60, 0.5, 0.8, 0.5, 0.5);
                player.playSound(location, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1f);
            }

            case "meteor" -> {
                particle(player, Particle.FLAME, center.clone().add(0, 3, 0),
                        100, 0.7, 1.5, 0.7, 0.2);
                particle(player, Particle.POOF, center, 35, 0.8, 0.5, 0.8, 0.1);
                player.playSound(location, Sound.ENTITY_GENERIC_EXPLODE, 1f, 0.6f);
            }

            case "rainbow" -> {
                for (int i = 0; i < 7; i++) {
                    particle(player, PARTY_PARTICLES.get(i % PARTY_PARTICLES.size()),
                            center.clone().add(0, i * 0.25, 0),
                            12, 0.4, 0.2, 0.4, 0.05);
                }
            }

            case "fireworks" -> {
                particle(player, Particle.END_ROD, center, 100, 1.2, 1.2, 1.2, 0.15);
                particle(player, Particle.FIREWORK, center, 60, 1.0, 1.0, 1.0, 0.1);
                player.playSound(location, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 1f, 1f);
            }

            case "disco" -> {
                for (int i = 0; i < 6; i++) {
                    Particle particle = PARTY_PARTICLES.get(
                            ThreadLocalRandom.current().nextInt(PARTY_PARTICLES.size())
                    );

                    particle(player, particle, center, 25, 1.0, 1.0, 1.0, 0.1);
                }
            }

            case "earthquake" -> {
                particle(player, Particle.CLOUD, center, 65, 1.5, 0.2, 1.5, 0.05);
                player.playSound(location, Sound.BLOCK_ANVIL_LAND, 1f, 0.5f);
            }

            case "thunderstorm" -> {
                particle(player, Particle.ELECTRIC_SPARK, center, 45, 1.0, 1.0, 1.0, 0.1);
                player.playSound(location, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1f, 1f);
            }

            case "confetti" -> {
                particle(player, Particle.HAPPY_VILLAGER, center, 100, 1.2, 1.0, 1.2, 0.1);
                particle(player, Particle.NOTE, center, 70, 1.0, 1.0, 1.0, 1.0);
            }

            case "party" -> {
                particle(player, Particle.NOTE, center, 100, 1.2, 1.0, 1.2, 1.0);
                particle(player, Particle.HAPPY_VILLAGER, center, 100, 1.2, 1.0, 1.2, 0.1);
                player.playSound(location, Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 1.5f);
            }

            case "celebrate" -> {
                particle(player, Particle.HEART, center, 35, 0.8, 1.0, 0.8, 0.1);
                particle(player, Particle.TOTEM_OF_UNDYING, center, 50, 0.8, 1.0, 0.8, 0.3);
                player.playSound(location, Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
            }

            case "firecircle" ->
                    circle(player, Particle.FLAME, 2.0, 40);

            case "lavashower" ->
                    particle(player, Particle.LAVA, center.clone().add(0, 2, 0),
                            90, 1.0, 1.5, 1.0, 0.1);

            case "soulstorm" -> {
                particle(player, Particle.SOUL, center, 100, 1.2, 1.0, 1.2, 0.1);
                particle(player, Particle.SOUL_FIRE_FLAME, center, 60, 1.0, 1.0, 1.0, 0.05);
            }
        }
    }

    private void particle(
            Player player,
            Particle particle,
            Location location,
            int count,
            double x,
            double y,
            double z,
            double speed
    ) {
        player.getWorld().spawnParticle(particle, location, count, x, y, z, speed);
    }

    private void circle(Player player, Particle particle, double radius, int points) {
        Location center = player.getLocation().add(0, 0.1, 0);

        for (int i = 0; i < points; i++) {
            double angle = 2 * Math.PI * i / points;
            double x = Math.cos(angle) * radius;
            double z = Math.sin(angle) * radius;

            particle(
                    player,
                    particle,
                    center.clone().add(x, 0, z),
                    3,
                    0.05, 0.05, 0.05,
                    0.01
            );
        }
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender,
            Command command,
            String alias,
            String[] args
    ) {
        String name = command.getName().toLowerCase();

        if (!COMMANDS.contains(name)
                || !sender.hasPermission("ssmp.fun." + name)
                || args.length != 1) {
            return List.of();
        }

        String input = args[0].toLowerCase();
        List<String> suggestions = new ArrayList<>();

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getName().toLowerCase().startsWith(input)) {
                suggestions.add(player.getName());
            }
        }

        return suggestions;
    }
}
