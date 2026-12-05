package org.siddharth.ssmp.gui;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.plugin.java.JavaPlugin;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SupportGUI {
    private final JavaPlugin plugin;
    public SupportGUI(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void initialize() {
        if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
            plugin.getLogger().warning("Could not create SSMP documentation folder.");
            return;
        }

        extractResource("quickStartGuide.pdf"); // make sure that ts is in resources
        extractResource("quickstart.md"); // and this too
    }

    private void extractResource(String name) {
        File file = new File(plugin.getDataFolder(), name);

        if (file.exists()) return;

        try (InputStream input = plugin.getResource(name)) {
            if (input == null) {
                plugin.getLogger().warning("Missing support resource: " + name);
                return;
            }

            Files.copy(input, file.toPath());
            plugin.getLogger().info("Successfully extracted " + name);
        } catch (Exception e) {
            plugin.getLogger().severe("Failed to extract " + name + " due to exception " + e.getMessage());
        }
    }

    public void openQuickstart(Player player) {
        File file = new File(plugin.getDataFolder(), "quickstart.md");
        if (!file.exists()) {
            player.sendMessage(ChatColor.RED + "The quickstart guide could not be found.");
            return;
        }

        try {
            String content = Files.readString(file.toPath(), StandardCharsets.UTF_8);
            openBook(player, "SSMP Quickstart", content);
        } catch (Exception e) {
            plugin.getLogger().warning("Failed to read quickstart guide: " + e.getMessage());
            player.sendMessage(ChatColor.RED + "Could not open the quickstart guide.");
        }
    }

    public void openBook(Player player, String title, String content) {
        ItemStack book = new ItemStack(Material.WRITTEN_BOOK);
        BookMeta meta = (BookMeta) book.getItemMeta();
        if (meta == null) {return;}
        meta.setTitle(title.length() > 32 ? title.substring(0, 32) : title);
        meta.setAuthor("Siddy");

        List<String> pages = createPages(content);
        if (pages.isEmpty()) {
            pages.add(ChatColor.GRAY + "Documentation has no content... Maybe the load failed.");
        }
        meta.setPages(pages);
        book.setItemMeta(meta);
        player.openBook(book);
    }

    private List<String> createPages(String content) {
        List<String> pages = new ArrayList<>();
        StringBuilder page = new StringBuilder();
        String[] lines = content.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
        for (String originalLine : lines) {
            String line = formatMarkdown(originalLine);
            if (page.length() + line.length() + 1 > 240) {
                if (!page.isEmpty()) {
                    pages.add(page.toString());
                    page.setLength(0);
                }
            }

            if (line.length() > 240) {
                int position = 0;
                while (position < line.length()) {
                    int end = Math.min(position + 240, line.length());
                    pages.add(line.substring(position, end));
                    position = end;
                }

                continue;
            }

            if (!page.isEmpty()) page.append('\n');
            page.append(line);
        }

        if (!page.isEmpty()) {
            pages.add(page.toString());
        }

        return pages;
    }


    private String formatMarkdown(String line) {
        String text = line;
        String baseColor = ChatColor.WHITE.toString();

        // Headings
        if (text.startsWith("### ")) {
            baseColor = ChatColor.YELLOW.toString();
            text = text.substring(4);
        } else if (text.startsWith("## ")) {
            baseColor = ChatColor.AQUA.toString();
            text = text.substring(3);
        } else if (text.startsWith("# ")) {
            baseColor = ChatColor.GOLD.toString();
            text = text.substring(2);
        }

        // Horizontal separators
        if (text.trim().equals("---")) {
            return ChatColor.DARK_GRAY + "━━━━━━━━━━━━━━━━";
        }

        // Lists
        if (text.startsWith("- ") || text.startsWith("* ")) {
            text = ChatColor.GRAY + "• "
                    + ChatColor.WHITE + text.substring(2);
        }

        // Numbered lists
        else if (text.matches("^\\d+\\. .*")) {
            text = ChatColor.GRAY + text.replaceFirst(
                    "^(\\d+\\.)", "$1"
            ) + ChatColor.WHITE;
        }

        text = ChatColor.translateAlternateColorCodes('&', text);

        StringBuilder result = new StringBuilder(baseColor);

        Pattern pattern = Pattern.compile(
                "\\[([^\\]]+)]\\(([^)]+)\\)" +
                        "|\\*\\*(.+?)\\*\\*" +
                        "|\\*(.+?)\\*" +
                        "|`([^`]+)`"
        );

        Matcher matcher = pattern.matcher(text);
        int lastEnd = 0;

        while (matcher.find()) {
            result.append(text, lastEnd, matcher.start());

            if (matcher.group(1) != null) {
                // Markdown link: display its label and destination
                result.append(ChatColor.AQUA)
                        .append(ChatColor.UNDERLINE)
                        .append(matcher.group(1))
                        .append(ChatColor.DARK_GRAY)
                        .append(" (")
                        .append(matcher.group(2))
                        .append(")")
                        .append(baseColor);

            } else if (matcher.group(3) != null) {
                // Bold
                result.append(ChatColor.BOLD)
                        .append(matcher.group(3))
                        .append(ChatColor.RESET)
                        .append(baseColor);

            } else if (matcher.group(4) != null) {
                // Ilalic
                result.append(ChatColor.ITALIC)
                        .append(matcher.group(4))
                        .append(ChatColor.RESET)
                        .append(baseColor);

            } else if (matcher.group(5) != null) {
                // Inline code
                result.append(ChatColor.DARK_AQUA)
                        .append(matcher.group(5))
                        .append(ChatColor.RESET)
                        .append(baseColor);
            }

            lastEnd = matcher.end();
        }

        result.append(text.substring(lastEnd));
        result.append(ChatColor.RESET);

        return result.toString();
    }

}
