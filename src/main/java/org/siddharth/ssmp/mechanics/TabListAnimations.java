
package org.siddharth.ssmp.mechanics;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TabListAnimations {

    private static final Pattern TAG = Pattern.compile(
            "<([A-Za-z0-9_\\-]+)(?:\\s*,\\s*(\\d{1,5}))?(?:\\s*,\\s*(\\d{1,5}))?\\s*>"
    );

    private static final String HEART = "\u2764";

    private final JavaPlugin plugin;
    private final File file;
    private final Map<String, List<String>> animations = new HashMap<>();

    private int defaultSpeed = 4;

    public TabListAnimations(JavaPlugin plugin, File folder) {
        this.plugin = plugin;
        this.file = new File(folder, "animations.yml");

        load();
    }

    public void load() {
        if (!file.exists()) {
            writeDefaults();
        }

        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);

        defaultSpeed = Math.max(1, config.getInt("settings.default_speed", 4));
        animations.clear();

        ConfigurationSection section = config.getConfigurationSection("animations");

        if (section == null) {
            return;
        }

        for (String name : section.getKeys(false)) {
            List<String> frames = section.getStringList(name);

            if (!frames.isEmpty()) {
                animations.put(name.toLowerCase(Locale.ROOT), frames);
            }
        }
    }

    public String apply(String text, long tick) {
        if (animations.isEmpty() || text.indexOf('<') < 0) {
            return text;
        }

        Matcher matcher = TAG.matcher(text);
        StringBuilder result = new StringBuilder();

        while (matcher.find()) {
            List<String> frames = animations.get(
                    matcher.group(1).toLowerCase(Locale.ROOT)
            );

            String replacement = matcher.group(0);

            if (frames != null) {
                int length = matcher.group(2) == null
                        ? frames.size()
                        : Math.max(1, Math.min(
                        frames.size(),
                        Integer.parseInt(matcher.group(2))
                ));

                int speed = matcher.group(3) == null
                        ? defaultSpeed
                        : Math.max(1, Integer.parseInt(matcher.group(3)));

                replacement = frames.get((int) ((tick / speed) % length));
            }

            matcher.appendReplacement(
                    result,
                    Matcher.quoteReplacement(replacement)
            );
        }

        matcher.appendTail(result);

        return result.toString();
    }

    private void writeDefaults() {
        YamlConfiguration defaults = new YamlConfiguration();

        defaults.set("settings.default_speed", 4);

        defaults.set("animations.rainbow_heart", rainbowHeart());
        defaults.set("animations.title_shine", titleShine("Siddy's Default Tablist"));
        defaults.set("animations.siddys_default_tablist", defaultTablist());

        try {
            file.getParentFile().mkdirs();
            defaults.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning(
                    "Could not write tablist animations.yml: " + e.getMessage()
            );
        }
    }

    private List<String> defaultTablist() {
        List<String> frames = new ArrayList<>();

        String[] colors = {
                "&b", "&3", "&b", "&f",
                "&b", "&3", "&b", "&f"
        };

        for (String color : colors) {
            frames.add(
                    color + "&lSIDDY'S SIMPLE PLUGIN"
            );
        }

        return frames;
    }

    private List<String> rainbowHeart() {
        String[] colors = {"&c", "&6", "&e", "&a", "&b", "&9", "&d"};
        List<String> frames = new ArrayList<>();

        for (String color : colors) {
            frames.add(color + HEART);
        }

        return frames;
    }

    private List<String> titleShine(String text) {
        List<String> frames = new ArrayList<>();

        for (int position = 0; position < text.length() + 4; position++) {
            StringBuilder frame = new StringBuilder();

            for (int index = 0; index < text.length(); index++) {
                int distance = Math.abs(index - position);

                frame.append(
                        distance == 0 ? "&f&l"
                                : distance == 1 ? "&e&l"
                                : "&6&l"
                ).append(text.charAt(index));
            }

            frames.add(frame.toString());
        }

        return frames;
    }
}
