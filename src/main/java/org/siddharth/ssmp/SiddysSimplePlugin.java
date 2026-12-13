// Wassup, welcome to Siddy's Simple Plugin's home file. This file is responsible for all the tasks the plugin performs, as it
// is the one that controls which module can be enabled and all that, also the config.yml..
// I've added various comments in this file to help you set up your own plugin if you forked this repository. This will
// get you fluent with the functions and all of the plugin. To begin with, this file contains the getters for other files
// that want to access a specfic file.
package org.siddharth.ssmp;

// UPD LOG: 5.0.0 : Adding reduced sphagetti & paper support, Complete revamp. -> this is teh commit message btw.
// General imports
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.event.HandlerList;
import java.io.File;
import java.io.IOException;
import java.util.List;

// The import of the main files
import org.siddharth.ssmp.chat.ChatFormatting;
import org.siddharth.ssmp.commands.*;
import org.siddharth.ssmp.economy.AuctionHouse;
import org.siddharth.ssmp.gui.*;
import org.siddharth.ssmp.information.JoinMotdSystem;
import org.siddharth.ssmp.issueResolver.IssueResolver;
import org.siddharth.ssmp.support.VaultSupport;
import org.siddharth.ssmp.economy.Economy;
import org.siddharth.ssmp.economy.EconomyCommands;
import org.siddharth.ssmp.economy.ShopSystem;
import org.siddharth.ssmp.mechanics.*;
import org.siddharth.ssmp.updateChecker.UpdateChecker;
import org.siddharth.ssmp.information.Information;
import org.siddharth.ssmp.controlpanel.ControlPanel;
import org.siddharth.ssmp.support.PlacholderAPISupport;
import org.siddharth.ssmp.moderation.ModerationSystem;
import org.siddharth.ssmp.moderation.ModerationCommands;
import org.siddharth.ssmp.information.SupportMain;
import org.siddharth.ssmp.economy.playerShopSystem;
import org.siddharth.ssmp.api.SiddyAPI;

// Utility files
import org.siddharth.ssmp.util.CoreUtilMethods;

import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.command.CommandExecutor;
import org.siddharth.ssmp.util.TelemetryManager;

public final class SiddysSimplePlugin extends JavaPlugin {
    String version = getDescription().getVersion(); // If you want to customize version of plugin, consider looking resources/plugin.yml
    String code_name = "Bottled"; // Use this to customize the short name (code name) of the release.
    String full_name = "Improvement Made"; // The full name of the RELEASE, not the plugin...
    String plugin_name = "Siddy's Simple Plugin"; // Name of the PLUGIN. This is used widely, be careful!
    String creator_name = "Siddy"; // Config the name of the creator (ur name :D)
    String buildIteration = "13";
    Boolean debug_mode = true; // Toggle debug mode which prints important information...

    // Defination of all the modules that have to be loaded from here
    private RankSystem ranks; // RANKSYSTEM
    private PermissionSystem permissions; // PERMISSIONSYSTEM
    private SoundSystem sounds; // SOUNDSYSTEM
    private PlacholderAPISupport papiExpansion; // PLACEHOLDERAPI
    private PlaceholderSystem placeholders; // PLACEHOLDERSYSTEM
    private TabListSystem tablist; // TABLSIT
    private ScoreboardSystem scoreboard; // SCOREBOARD
    private AuctionHouse auction; // AUCTIONHOUSESYSTEM
    private EconomyCommands economyCommands; // ECONOMYCOMMANDS
    private EnderChestSystem enderChest; // ENDERCHESTSYSTEM
    private HomeSystem homes; // HOMESYSTEM
    private WarpSystem warps; // WARPSYSTEM
    private MenuSystem menu; // MENUSYSTEM
    private NicknameSystem nicknames; // NICKNAMESYSTEM
    private KitSystem kits; // KITSYSTEM
    private KitGUI kitGui; // KITSYSTEM
    private KitCommands kitCommands; // KITSYSTEM
    private CoreUtilMethods core; // COREUTILMETHODS
    private RTPSystem rtp; // RANDOMTP
    private OptimizationSystem optimization; // OPTIMIZATIONSYSTEM
    private LevelSystem levels; // LEVELSYSTEM
    private Economy economy; // ECONOMYSYSTEM
    private ContractSystem contracts; // CONTRACTSYSTEM
    private ContractGUI contractGui; // CONTRACTSYSTEM
    private BountySystem bounties; // BOUNTYSYSTEM
    private BountyGUI bountyGui; // BOUNTYGUI
    private PlayerConfigurationSystem playerInfo; // PLAYERINFOSYSTEM
    private PlayerConfigurationGUI playerInfoGui; // PLAYERINFOSYSTEM
    private ControlPanel control; // CONTROLPANELSYSTEM
    private ModerationSystem moderation; // MODERATIONSYSTEM
    private ShopSystem shop; // SHOPSYSTEM

    private SupportMain support; // SUPPORTSYSTEM
    private InfoBarSystem infoBar; // INFOBARSYSTEM
    private InfoBarGUI infoBarMenu; // INFOBARSYSTEM
    private ConfigSystem configMenu; // CONFIGMENU
    private playerShopSystem playerShopSystem; // PSHOPSYSTEM
    private SiddyAPI siddyAPI; // SIDDYAPI
    private ShopSystemGUI shopGui; // SHOPGUI
    private TPASystem tpa; // TPA
    private ToggleSystem toggleSystem; // TOGGLESYSTEM

    private ModerationCommands moderationCommandHandler; // MODERATIONSYSTEM
    private InfoBarCommands infoBarCommands; // INFOBAR
    private NicknameCommands nicknameCommands; // NICKNAMESYSTEM
    private PlayerInformationCommands playerInformationCommands; // PLAYERINFO
    private RankCommands rankCommands; // RANKSYSTEM
    private WarpCommands warpCommands; // WARPSYSTEM
    private CommandSystem commandSystem; // COMMANDSYSTEMMAIN
    private ContractCommands contractCommands; // CONTRACTCOMMANDS
    private BountyCommands bountyCommands; // BOUNTYCOMMANDS
    private HomeCommands homeCommands; // HOMECOMMANDS
    private ItemLoreSystem itemLore; // ITEMLORESYSTEM

    private TelemetryManager telemetry; // TELEMETRYMANAGER
    private PlayerCommands playerCommands; // PLAYERCOMMANDS
    private CommunicationCommands communicationCommands; // COMMUNICATIONCOMMANDS
    private InventoryCommands inventoryCommands; // INVENTORYCOMMANDS
    private TeamCommands teamCommands; // TEAMCOMMANDS
    private PlayerUtilitiesCommands playerUtilitiesCommands; // PLAYERUTILITESCOMAMDS
    private IssueResolver issueResolver; // ISSUERESOLVER
    private PlayerSetupSystem playerSetup; // PLAYERSETUP
    public CoreUtilMethods getCore() {return core;}




    /*Registers config commands */
    private void registerConfigCommand() {

        getLifecycleManager().registerEventHandler(
                LifecycleEvents.COMMANDS,
                event -> event.registrar().register(
                        "configp",
                        "Opens the SSMP module configuration menu.",
                        (sender, args) -> {

                            if (!(sender.getSender() instanceof Player player)) {
                                sender.getSender().sendMessage(
                                        "Only players can use this command."
                                );
                                return;
                            }
                            ConfigSystem current = configMenu;
                            if (current == null) {
                                player.sendMessage(ChatColor.RED + "The configuration system is unavailable.");
                                return;
                            }
                            current.openMenu(player);
                        }));
    }

    private CommandExecutor unavailableCommand(String module) {
        return (sender, command, label, args) -> {
            sender.sendMessage(ChatColor.RED + "The " + module + " module is currently unavailable.");
            sender.sendMessage(ChatColor.RED + "Ask an op to configure it using /configp.");
            return true;
        };
    }

    private void registerCommands() {

        // Rank
        registerCommand("rank", new LegacyCommandAdapter(
                "rank",
                () -> rankCommands != null ? rankCommands : unavailableCommand("Ranks"),
                () -> rankCommands
        ));

        // Support
        registerCommand("support", new LegacyCommandAdapter(
                "support",
                () -> support != null ? support : unavailableCommand("Support"),
                () -> support
        ));

        // InfoBar
        registerCommand("infobar", new LegacyCommandAdapter(
                "infobar",
                () -> infoBarCommands != null ? infoBarCommands : unavailableCommand("InfoBar"),
                () -> infoBarCommands
        ));

        // Moderation
        String[] moderationCommands = {
                "mute", "unmute", "warn", "ban", "unban",
                "filter", "history", "resetviolations"
        };

        for (String name : moderationCommands) {
            registerCommand(name, new LegacyCommandAdapter(
                    name,
                    () -> moderationCommandHandler != null
                            ? moderationCommandHandler
                            : unavailableCommand("Moderation"),
                    () -> moderationCommandHandler
            ));
        }

        // Control Panel
        registerCommand("cpanel", new LegacyCommandAdapter(
                "cpanel",
                () -> (sender, command, label, args) -> {

                    if (!isEnabled("cpanel")) {
                        sender.sendMessage(ChatColor.RED + "The control panel is currently DISABLED.");
                        sender.sendMessage(ChatColor.GREEN + "Enable it from SiddysSimplePlugin/config.yml");
                        sender.sendMessage(ChatColor.AQUA + "Or use /configp.");
                        return true;
                    }

                    if (!sender.hasPermission("ssmp.cpanel")) {
                        sender.sendMessage(ChatColor.RED + "You don't have permission to use this command.");
                        return true;
                    }

                    if (control == null) {
                        sender.sendMessage(ChatColor.RED + "The Control Panel is unavailable.");
                        return true;
                    }

                    if (args.length > 1) {
                        sender.sendMessage(ChatColor.RED + "Usage: /cpanel [start|stop|status]");
                        return true;
                    }

                    String action = args.length == 0 ? "start" : args[0].toLowerCase();

                    switch (action) {
                        case "start" -> {
                            if (control.isRunning()) {
                                sender.sendMessage(ChatColor.YELLOW + "The Control Panel is already running.");
                                return true;
                            }

                            control.start();

                            if (control.isRunning()) {
                                sender.sendMessage(ChatColor.GREEN + "The Control Panel server has started.");
                                sender.sendMessage(ChatColor.GRAY + "Check the server console for its address.");
                                sender.sendMessage(ChatColor.GREEN + "And if you want any support or are confused, just do /support... only /support without any args will open the quick start guide");
                            } else {
                                sender.sendMessage(ChatColor.RED + "The Control Panel could not be started. Check the console.");
                            }
                        }

                        case "stop" -> {
                            if (!control.isRunning()) {
                                sender.sendMessage(ChatColor.YELLOW + "The Control Panel is already stopped.");
                                return true;
                            }

                            control.stop();
                            sender.sendMessage(ChatColor.GREEN + "The Control Panel server has stopped.");
                        }

                        case "status" -> sender.sendMessage(
                                ChatColor.GRAY + "Control Panel status: " +
                                        (control.isRunning()
                                                ? ChatColor.GREEN + "Running"
                                                : ChatColor.RED + "Stopped")
                        );

                        default -> sender.sendMessage(ChatColor.RED + "Usage: /cpanel [start|stop|status]");
                    }

                    return true;
                },
                null
        ));

        // Main SSMP menu
        registerCommand("ssmp", new LegacyCommandAdapter(
                "ssmp",
                () -> commandSystem != null ? commandSystem : unavailableCommand("Main menu"),
                null
        ));

        // Random teleport
        registerCommand("rtp", new LegacyCommandAdapter(
                "rtp",
                () -> rtp != null ? rtp : unavailableCommand("RTP"),
                null
        ));

        // Kits
        registerCommand("kit", new LegacyCommandAdapter(
                "kit",
                () -> kitCommands != null ? kitCommands : unavailableCommand("Kits"),
                () -> kitCommands
        ));

        // Nicknames
        registerCommand("nick", new LegacyCommandAdapter(
                "nick",
                () -> nicknameCommands != null ? nicknameCommands : unavailableCommand("Nicknames"),
                () -> nicknameCommands
        ));
        registerCommand("realname", new LegacyCommandAdapter(
                "realname",
                () -> playerUtilitiesCommands,
                () -> playerUtilitiesCommands
        ));

        // TPA
        String[] tpaCommands = {
                "tpa", "tpahere", "tpaccept", "tpdeny", "tpcancel"
        };

        for (String name : tpaCommands) {
            registerCommand(name, new LegacyCommandAdapter(
                    name,
                    () -> tpa != null ? tpa : unavailableCommand("TPA"),
                    () -> tpa
            ));
        }

        // Economy
        registerCommand("economy", new LegacyCommandAdapter(
                "economy",
                () -> economyCommands != null
                        ? economyCommands
                        : unavailableCommand("Economy"),
                () -> economyCommands
        ));

        // Shop
        registerCommand("shop", new LegacyCommandAdapter(
                "shop",
                () -> (sender, command, label, args) -> {
                    if (shopGui == null || shop == null) {
                        sender.sendMessage(ChatColor.RED + "The shop module is currently disabled.");
                        return true;
                    }

                    if (!(sender instanceof Player player)) {
                        sender.sendMessage(ChatColor.RED + "Only players can use this command.");
                        return true;
                    }

                    shopGui.openServerShop(player);
                    return true;
                },
                null
        ));

        // Contracts
        String[] contractCommandNames = {
                "contracts", "contractsgui", "contractgui", "contract"
        };

        for (String name : contractCommandNames) {
            registerCommand(name, new LegacyCommandAdapter(
                    name,
                    () -> contractCommands != null
                            ? contractCommands
                            : unavailableCommand("Contracts"),
                    null
            ));
        }

        // Bounties
        String[] bountyCommandNames = {
                "bounty", "bounties", "bountygui"
        };

        for (String name : bountyCommandNames) {
            registerCommand(name, new LegacyCommandAdapter(
                    name,
                    () -> bountyCommands != null
                            ? bountyCommands
                            : unavailableCommand("Bounties"),
                    null
            ));
        }

        // Player information
        registerCommand("playerinfo", new LegacyCommandAdapter(
                "playerinfo",
                () -> playerInformationCommands != null
                        ? playerInformationCommands
                        : unavailableCommand("Player Information"),
                null
        ));

        // Auction House
        String[] auctionCommandNames = {
                "ah", "auctionhouse", "auction"
        };

        for (String name : auctionCommandNames) {
            registerCommand(name, new LegacyCommandAdapter(
                    name,
                    () -> auction != null
                            ? auction
                            : unavailableCommand("Auction House"),
                    () -> auction
            ));
        }

        // Ender Chest
        registerCommand("enderchest", new LegacyCommandAdapter(
                "enderchest",
                () -> (sender, command, label, args) -> {
                    if (enderChest == null) {
                        sender.sendMessage(ChatColor.RED + "The Ender Chest module is currently disabled.");
                        return true;
                    }

                    if (!(sender instanceof Player player)) {
                        sender.sendMessage(ChatColor.RED + "Only players can use this command.");
                        return true;
                    }

                    if (!player.hasPermission("ssmp.enderchest.use")) {
                        player.sendMessage(ChatColor.RED + "You don't have permission to use the Ender Chest.");
                        return true;
                    }

                    enderChest.open(player);
                    return true;
                },
                null
        ));

        // Homes
        String[] homeCommandNames = {
                "sethome", "home", "homes", "delhome"
        };

        for (String name : homeCommandNames) {
            registerCommand(name, new LegacyCommandAdapter(
                    name,
                    () -> homeCommands != null
                            ? homeCommands
                            : unavailableCommand("Homes"),
                    () -> homeCommands
            ));
        }

        // Player Shops
        registerCommand("pshop", new LegacyCommandAdapter(
                "pshop",
                () -> playerShopSystem != null
                        ? playerShopSystem
                        : unavailableCommand("Player Shops"),
                () -> playerShopSystem
        ));

        // Warps
        String[] warpCommandNames = {
                "warp", "warps", "setwarp", "delwarp"
        };

        for (String name : warpCommandNames) {
            registerCommand(name, new LegacyCommandAdapter(
                    name,
                    () -> warpCommands != null
                            ? warpCommands
                            : unavailableCommand("Warps"),
                    () -> warpCommands
            ));
        }

        // Player commands
        String[] playerCommandNames = {
                "feed", "heal", "fly", "god",
                "near", "repair", "trash"
        };

        for (String name : playerCommandNames) {
            registerCommand(name, new LegacyCommandAdapter(
                    name,
                    () -> playerCommands,
                    () -> playerCommands
            ));
        }

        // Communication commands
        String[] communicationCommandNames = {
                "msg", "reply", "mail"
        };

        for (String name : communicationCommandNames) {
            registerCommand(name, new LegacyCommandAdapter(
                    name,
                    () -> communicationCommands,
                    () -> communicationCommands
            ));
        }

        // Inventory commands
        String[] inventoryCommandNames = {
                "anvil", "enchanting", "grindstone", "smithingtable",
                "loom", "cartographytable", "stonecutter",
                "furnace", "blastfurnace", "smoker", "brewingstand",
                "more", "repairall", "rename", "lore", "iteminfo",
                "itemdb", "durability", "clear", "stack", "compact",
                "uncompact", "equip", "unequip", "invsee",
                "endersee", "recipe", "recipes", "invinfo", "armor"
        };

        for (String name : inventoryCommandNames) {
            registerCommand(name, new LegacyCommandAdapter(
                    name,
                    () -> inventoryCommands,
                    () -> inventoryCommands
            ));
        }

        // Player Utilities Commands
        playerUtilitiesCommands = new PlayerUtilitiesCommands();

        // Player Utilities Commands
        playerUtilitiesCommands = new PlayerUtilitiesCommands();

        String[] playerUtilityCommands = {
                "ping", "pingall", "playtime", "playtimetop",
                "seen", "firstjoin", "lastonline", "online",
                "onlinecount", "playerlist", "whois", "getuuid",
                "coords", "location", "biome", "worldinfo",
                "worldlist", "height", "depth", "direction",
                "compass", "distance", "healthinfo", "foodinfo",
                "saturation", "exhaustion", "airinfo", "expinfo",
                "levelinfo", "walkspeed", "flyspeed", "speedreset",
                "ptime", "pweather", "resetptime", "resetpweather",
                "hat", "afk", "serveruptime", "tps",
                "memory", "entitycount", "chunkinfo", "blockinfo",
                "targetblock", "lightlevel", "worldtime", "worldweather",
                "gamemodeinfo", "helditem", "armorinfo", "maxhealthinfo",
                "highestblock", "spawninfo", "pingtop"
        };

        for (String name : playerUtilityCommands) {
            registerCommand(name, new LegacyCommandAdapter(
                    name,
                    () -> playerUtilitiesCommands,
                    () -> playerUtilitiesCommands
            ));
        }

        // Fun and cool commands
        FunCommands funCommands = new FunCommands();

        String[] funCommandNames = {
                "flames", "smoke", "sparkle", "lightningfx",
                "explosionfx", "lavafx", "soulfire", "totemfx",
                "portal", "enderfx", "scare", "creeper",
                "ghast", "burp", "laugh", "yeet",
                "spin", "confuse", "vanishfx", "jumpscare",
                "meteor", "rainbow", "fireworks", "disco",
                "earthquake", "thunderstorm", "confetti", "party",
                "celebrate", "firecircle", "lavashower", "soulstorm"
        };

        for (String name : funCommandNames) {
            registerCommand(name, new LegacyCommandAdapter(
                    name,
                    () -> funCommands,
                    () -> funCommands
            ));
        }

        // Fix (Issue resolver)
        registerCommand("fix", new LegacyCommandAdapter(
                "fix",
                () -> issueResolver != null
                        ? issueResolver.getCommandExecutor()
                        : unavailableCommand("Issue Resolver"),
                () -> issueResolver != null
                        ? issueResolver.getTabCompleter()
                        : null
        ));


        // Command Aliases
        String[][] commandAliases = {
                {"siddysimpleplugin", "ssmp"},
                {"menu", "ssmp"},
                {"randomtp", "rtp"},
                {"wild", "rtp"},
                {"wildtp", "rtp"},
                {"randomteleport", "rtp"},
                {"ranks", "rank"},
                {"eco", "economy"},
                {"store", "shop"},
                {"ec", "enderchest"},
                {"echest", "enderchest"},
                {"w", "warp"},
                {"nickname", "nick"},
                {"nicky", "nick"},
                {"kits", "kit"},
                {"kitgui", "kit"},
                {"kitsgui", "kit"},
                {"kitsshop", "kit"},
                {"kitshop", "kit"},
                {"pinfo", "playerinfo"},
                {"info", "playerinfo"},
                {"playerinfogui", "playerinfo"},
                {"revealname", "realname"},
                {"namewhat", "realname"},
                {"playershop", "pshop"},
                {"pshops", "pshop"},
                {"tpplayer", "tpa"},
                {"tell", "msg"},
                {"whisper", "msg"},
                {"r", "reply"},
                {"teams", "team"},
                {"spconfig", "configp"},
                {"controlpanel", "cpanel"},
                {"ec", "enderchest"},
                {"echest", "enderchest"},
                {"help", "support"},
                {"ibar", "infobar"},
                {"revealname", "realname"},
                {"namewhat", "realname"},
        };

        for (String[] alias : commandAliases) {
            String aliasName = alias[0];
            String targetCommand = alias[1];

            registerCommand(aliasName, new LegacyCommandAdapter(
                    aliasName,
                    () -> (sender, command, label, args) -> {
                        String commandLine = targetCommand;

                        if (args.length > 0) {
                            commandLine += " " + String.join(" ", args);
                        }

                        Bukkit.dispatchCommand(sender, commandLine);
                        return true;
                    },
                    null
            ));
        }

    }

    // Stuff that happens when the server starts with the plugin installed
    // Check for updates, Update manifest (if any changes), Create/Edit configuration file and load modules
    @Override
    public void onEnable() {
        UpdateChecker updateChecker = new UpdateChecker(this);
        updateChecker.check();
        new Information(this).create();
        core = new CoreUtilMethods(this);
        createConfig();

        // telemetry
        telemetry = new TelemetryManager(this);
        telemetry.initialize();

        // Issue resolver
        issueResolver = new IssueResolver(this);

        // Player authentication and setup
        try {
            playerSetup = new PlayerSetupSystem(this);
            playerSetup.registerListeners();

            getLogger().info("Player Setup initialized.");
        } catch (Exception exception) {
            reportException("Player Setup initialization", exception);

            getLogger().severe(
                    "Player Setup could not initialize. Disabling SSMP to prevent authentication bypass."
            );

            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        siddyAPI = new SiddyAPI(this);
        registerConfigCommand();
        initializeModules();

        // Initing some commands
        playerCommands = new PlayerCommands();
        communicationCommands = new CommunicationCommands(this);
        inventoryCommands = new InventoryCommands();
        teamCommands = new TeamCommands(this);

        registerCommand("team", new LegacyCommandAdapter(
                "team",
                () -> teamCommands != null
                        ? teamCommands
                        : unavailableCommand("Teams"),
                () -> teamCommands
        ));
        getServer().getPluginManager().registerEvents(communicationCommands, this);
        getServer().getPluginManager().registerEvents(playerCommands, this);

        registerCommands();

        // config this message if you want.
        getLogger().info("**************************************************");
        getLogger().info("Enabled " + plugin_name + " plugin version " + version + " (B.I. "+ buildIteration +").");
        getLogger().info("By " + creator_name);
        getLogger().info("Code " + code_name + " Release " + full_name);
        getLogger().info("Join our discord to find problems and new releases right before they even release!");
        getLogger().info("Join now at https://discord.gg/ZMzrxAUxRb");
        getLogger().info("For documentation and extra support, visit https://siddys-simple-plugin.siddy.workers.dev/wiki/");
        getLogger().info("**************************************************");
    }

    // uhh this method was added for that hot reloading thing... Because we wanna hot reload some time in the near future, ts, it REQUIRED.
    // if you want to configure multiple stuff or smth, use this.

    public void initializeModules() {
        // Very very very critical stuff
        configMenu = new ConfigSystem(this);
        if (isEnabled("cpanel")) {
            control = new ControlPanel(this);
        }
        // Rank system
        try {
            ranks = new RankSystem(this);
        } catch (Exception e) {
            reportException("Rank", e);
            ranks = null;
            getLogger().severe("The ranks system failed to load: " + e.getMessage());
            e.printStackTrace();
        }

        // Permission system
        try {
            if (isEnabled("permissions") && ranks != null) {
                permissions = new PermissionSystem(this, ranks);
            } else if (ranks != null) {
                permissions = null;
            } else {
                getLogger().warning("The permissions failed to load becauuse ranks was null.");
            }
        } catch (Exception e) {
            reportException("Permission",e);
            permissions = null;
            getLogger().severe("The permissions system failed to load: " + e.getMessage());
            e.printStackTrace();
        }

        // Rank commands
        try {
            if (ranks != null && permissions != null) {
                rankCommands = new RankCommands(ranks, permissions);
            } else {
                rankCommands = null;
                getLogger().severe("Rank commands were disabled because their dependencies failed to load.");
            }
        } catch (Exception e) {
            reportException("Rank commands",e);
            rankCommands = null;
            getLogger().severe("Rank commands failed to load: " + e.getMessage());
            e.printStackTrace();
        }

        // Sounds
        try {
            sounds = new SoundSystem(this);
        } catch (Exception e) {
            reportException("Sounds",e);
            getLogger().warning("The sounds system failed to load: " + e.getMessage());
        }

        // Nicknames
        try {
            nicknames = new NicknameSystem(this);
        } catch (Exception e) {
            reportException("Nicknames",e);
            getLogger().warning("The nicknames system failed to load: " + e.getMessage());
        }

        // Menu system
        try {
            if (sounds != null) {
                menu = new MenuSystem(this, sounds);
                getServer().getPluginManager().registerEvents(menu, this);
            } else {
                getLogger().warning("The menu system was disabled because sounds failed to load");
            }
        } catch (Exception e) {
            reportException("Menu", e);
            getLogger().warning("The menu system failed to load: " + e.getMessage());
        }

        // Support system
        try {
            support = new SupportMain(this);
        } catch (Exception e) {
            reportException("Support", e);
            getLogger().warning("The support system failed to load: " + e.getMessage());
        }

        // Join MOTD
        try {
            getServer().getPluginManager().registerEvents(new JoinMotdSystem(this), this);
        } catch (Exception e) {
            reportException("MOTD",e);
            getLogger().warning("The Join MOTD system failed to load: " + e.getMessage());
        }

        // Info bar
        try {
            if (isEnabled("infobar")) {
                infoBar = new InfoBarSystem(this);
                if (infoBar.isAvailable()) {
                    infoBarMenu = new InfoBarGUI(this, infoBar);
                    infoBarCommands = new InfoBarCommands(this, infoBar, infoBarMenu);
                }
            }
        } catch (Exception e) {
            reportException("Infobar",e);
            getLogger().severe("InfoBar subsystem failed: " + e.getMessage());
        }

        // Moderation System
        try {
            moderation = new ModerationSystem(this);
            moderationCommandHandler = new ModerationCommands(moderation);
        } catch (Exception e) {
            reportException("Moderation",e);
            getLogger().severe("Moderation failed to load: " + e.getMessage());
            e.printStackTrace();
        }

        // Control Panel
        // Command registration is handled separately in registerCommands().
        // Keep this section for Control Panel initialization when implemented.

        // Optimizer
        try {
            optimization = new OptimizationSystem(this);
            optimization.initialize();
        } catch (Exception e) {
            reportException("Control panel",e);
            if (debug_mode == true) {
                getLogger().warning("Failed to start optimization system: " + e.getMessage());
            }
        }

        // Main menu system
        try {
            if (sounds != null && menu != null && support != null) {
                commandSystem = new CommandSystem(this, sounds, menu, support);
            } else {
                getLogger().warning("Fatal fallback: menu system couldn't load because some important modules were disabled. SiddysSimplePlugin will FAIL to load...");
            }
        } catch (Exception e) {
            reportException("Main menu",e);
            if (debug_mode == true) {
                getLogger().warning("Failed to start menu system: " + e.getMessage());
            }
        }

        // Levels system
        try {
            if (isEnabled("levels")) {
                levels = new LevelSystem(this);
            }
        } catch (Exception e) {
            reportException("Levels",e);
            if (debug_mode == true) {
                getLogger().warning("Failed to start level system: " + e.getMessage());
            }
        }

        // Tablist System
        try {
            if (isEnabled("tablist") && ranks != null) {
                tablist = new TabListSystem(this, ranks);

                getServer().getPluginManager().registerEvents(tablist, this);

                if (optimization != null) {
                    optimization.registerShutdownAction(tablist::stop);
                }

                tablist.start();
            } else if (isEnabled("tablist")) {
                getLogger().warning("Tablist was disabled because ranks failed to load.");
            }
        } catch (Exception e) {
            reportException("Tablist",e);
            if (debug_mode == true) {
                getLogger().warning("Failed to start tablist system: " + e.getMessage());
            }
        }

        // Random teleport system
        try {
            if (isEnabled("rtp")) {
                rtp = new RTPSystem(this);
                getServer().getPluginManager().registerEvents(rtp, this);
            }
        } catch (Exception e) {
            reportException("RTP",e);
            if (debug_mode == true) {
                getLogger().warning("Failed to start rtp system: " + e.getMessage());
            }
        }

        // Kits system
        try {
            if (isEnabled("kits")) {
                kits = new KitSystem(this);
                kitGui = new KitGUI(this, kits);
                getServer().getPluginManager().registerEvents(kitGui, this);

                kitCommands = new KitCommands(this, kits, kitGui);
            }
        } catch (Exception e) {
            reportException("Kits", e);
            if (debug_mode == true) {
                getLogger().warning("Failed to start kits system: " + e.getMessage());
            }
        }

        // Nickname system
        try {
            if (nicknames != null) {
                nicknameCommands = new NicknameCommands(nicknames);
            }
        } catch (Exception e) {
            reportException("Nicknames", e);
            if (debug_mode == true) {
                getLogger().warning("Failed to start nickname system: " + e.getMessage());
            }
        }

        // TPA System
        try {
            if (isEnabled("tpa") && nicknames != null) {
                tpa = new TPASystem(this, nicknames);
                getServer().getPluginManager().registerEvents(tpa, this);
            }
        } catch (Exception e) {
            reportException("TPA", e);
            getLogger().severe("Failed to start TPA system: " + e.getMessage());
            e.printStackTrace();
        }

        // Economy system
        try {
            economy = null;

            if (isEnabled("economy")) {
                economy = new Economy(this, sounds);
                getServer().getPluginManager().registerEvents(economy, this);

                economyCommands = new EconomyCommands(this, economy);

                if (Bukkit.getPluginManager().getPlugin("Vault") != null) {
                    Bukkit.getServicesManager().register(
                            net.milkbowl.vault.economy.Economy.class,
                            new VaultSupport(this, economy),
                            this,
                            org.bukkit.plugin.ServicePriority.Normal
                    );

                    getLogger().info("Vault economy support enabled.");
                }
            } else {
                getConfig().set("modules.shop.enabled", false);
                getConfig().set("modules.contracts.enabled", false);
                getConfig().set("modules.bounties.enabled", false);
                getConfig().set("modules.playerinfo.enabled", false);
                getConfig().set("modules.auction.enabled", false);
                saveConfig();
            }
        } catch (Exception e) {
            reportException("Economy", e);
            if (debug_mode == true) {
                getLogger().warning("Failed to start economy system: " + e.getMessage());
            }
        }

        // Shop system
        try {
            if (isEnabled("shop") && economy != null) {
                shop = new ShopSystem(economy, this, sounds);
                shopGui = new ShopSystemGUI(shop);

                getServer().getPluginManager().registerEvents(shopGui, this);

                getLogger().info("Shop system enabled.");
            }
        } catch (Exception e) {
            reportException("Shop", e);
            getLogger().severe("Failed to start shop system: " + e.getMessage());
            e.printStackTrace();
        }

        // Universal Item Lore System
        try {
            if (shop != null) {
                itemLore = new ItemLoreSystem(this, shop);
            }
        } catch (Exception e) {
            reportException("Item lore", e);
            itemLore = null;
            getLogger().severe("Failed to start Item Lore System: " + e.getMessage());
            e.printStackTrace();
        }

        // Contracts system
        try {
            if (isEnabled("contracts") && economy != null && levels != null) {
                contracts = new ContractSystem(this, economy, levels);
                contractGui = new ContractGUI(contracts);

                getServer().getPluginManager().registerEvents(contracts, this);
                getServer().getPluginManager().registerEvents(contractGui, this);

                contractCommands = new ContractCommands(contractGui);
            }
        } catch (Exception e) {
            reportException("Contracts", e);
            if (debug_mode == true) {
                getLogger().warning("Failed to start contracts system: " + e.getMessage());
            }
        }

        // Bounty system
        try {
            if (isEnabled("bounties") && economy != null) {
                bounties = new BountySystem(this, economy);
                bountyGui = new BountyGUI(bounties, economy);
                getServer().getPluginManager().registerEvents(bounties, this);
                getServer().getPluginManager().registerEvents(bountyGui, this);
                bountyCommands = new BountyCommands(bountyGui, bounties);
            }
        } catch (Exception e) {
            reportException("Bounty", e);
            if (debug_mode == true) {
                getLogger().warning("Failed to start bounty system: " + e.getMessage());
            }
        }

        // Player information system
        try {
            if (economy != null && levels != null && contracts != null && bounties != null && isEnabled("playerinfo")) {
                playerInfo = new PlayerConfigurationSystem(this, economy, levels, contracts, bounties);
                playerInfoGui = new PlayerConfigurationGUI(playerInfo);

                getServer().getPluginManager().registerEvents(playerInfoGui, this);

                playerInformationCommands = new PlayerInformationCommands(playerInfoGui);
            } else if (isEnabled("playerinfo")) {
                getLogger().warning("PInfo failed to load because its dependent module failed to load.");
            }
        } catch (Exception e) {
            reportException("PlayerInfo", e);
            if (debug_mode == true) {
                getLogger().warning("Failed to start playerinfo system: " + e.getMessage());
            }
        }

        if (playerInfo != null) {
            toggleSystem = new ToggleSystem(playerInfo);
        }

        if (toggleSystem != null && playerInfoGui != null) {
            playerInfoGui.setToggleSystem(toggleSystem);
        }

        // Connect player information to other systems
        if (playerInfo != null) {
            if (isEnabled("scoreboard") && scoreboard != null) {
                scoreboard.setPlayerInformationSystem(playerInfo);

                if (playerInfoGui != null) {
                    playerInfoGui.setScoreboardSystem(scoreboard);
                }
            }

            if (isEnabled("infobar") && infoBar != null) {
                infoBar.setPlayerInformationSystem(playerInfo);

                if (playerInfoGui != null) {
                    playerInfoGui.setInfoBarSystem(infoBar);
                }
            }
        }

        // Scoreboard system
        try {
            if (isEnabled("scoreboard")) {
                scoreboard = new ScoreboardSystem(this);
                if (playerInfo != null) {scoreboard.setPlayerInformationSystem(playerInfo);}
                getServer().getPluginManager().registerEvents(scoreboard, this);

                if (optimization != null) {optimization.registerShutdownAction(scoreboard::stop);}
                if (playerInfoGui != null) {playerInfoGui.setScoreboardSystem(scoreboard);}
                if (toggleSystem != null) {toggleSystem.setScoreboardSystem(scoreboard);}
                scoreboard.start();
                scoreboard.reload();
            }
        } catch (Exception e) {
            reportException("Scoreboard", e);
            getLogger().warning("Failed to start scoreboard system: " + e.getMessage());
        }

        // Menu ITEM system
        try {
            if (isEnabled("menu")) {
                MenuItemSystem menuItem = new MenuItemSystem(this);
                getServer().getPluginManager().registerEvents(menuItem, this);
            }
        } catch (Exception e) {
            reportException("Menuitem",e);
            if (debug_mode == true) {
                getLogger().warning("Failed to start menu system: " + e.getMessage());
            }
        }

        // Auction house system
        try {
            if (isEnabled("auction") && economy != null && permissions != null && sounds != null) {
                auction = new AuctionHouse(this, economy, permissions, sounds);
                getServer().getPluginManager().registerEvents(auction.getGUI(), this);
            }
        } catch (Exception e) {
            reportException("Auctionhouse",e);
            if (debug_mode == true) {
                getLogger().warning("Failed to start auction system: " + e.getMessage());
            }
        }

        // Ender chest system
        try {
            if (isEnabled("enderchest")) {
                enderChest = new EnderChestSystem(this);
                getServer().getPluginManager().registerEvents(enderChest, this);
            }
        } catch (Exception e) {
            reportException("Enderchest",e);
            if (debug_mode == true) {
                getLogger().warning("Failed to start enderchest system: " + e.getMessage());
            }
        }

        // Homes system
        try {
            if (isEnabled("homes")) {
                homes = new HomeSystem(this);
                getServer().getPluginManager().registerEvents(homes, this);

                homeCommands = new HomeCommands(homes);
            }
        } catch (Exception e) {
            reportException("Homes",e);
            if (debug_mode == true) {
                getLogger().warning("Failed to start homes system: " + e.getMessage());
            }
        }

        // Player Shop system
        try {
            if (economy != null && shop != null && shopGui != null) {
                playerShopSystem = new playerShopSystem(
                        this, economy, sounds, shop, shopGui
                );

                getServer().getPluginManager().registerEvents(playerShopSystem, this);
            }
        } catch (Exception e) {
            reportException("Playershop",e);
            getLogger().warning("Failed to start player shop system: " + e.getMessage());
            e.printStackTrace();
        }

        // Warps system
        try {
            if (isEnabled("warps")) {
                warps = new WarpSystem(this);
                warpCommands = new WarpCommands(warps);
            }
        } catch (Exception e) {
            reportException("Warps",e);
            if (debug_mode == true) {
                getLogger().warning("Failed to start warpsSystem: " + e.getMessage());
            }
        }

        // Placeholder System
        try {
            if (isEnabled("placeholders") && ranks != null) {
                placeholders = new PlaceholderSystem(this, ranks);

                if (getServer().getPluginManager().getPlugin("PlaceholderAPI") != null) {
                    papiExpansion = new PlacholderAPISupport(
                            this,
                            placeholders,
                            ranks,
                            contracts,
                            bounties,
                            levels,
                            economy
                    );

                    if (papiExpansion.register()) {
                        getLogger().info("PlaceholderAPI expansion registered.");
                    } else {
                        getLogger().warning("Failed to register PlaceholderAPI expansion.");
                    }
                }
            } else {
                placeholders = null;
            }
        } catch (Exception e) {
            reportException("Placeholders",e);
            if (debug_mode == true) {
                getLogger().warning("Failed to start placeholdersSystem: " + e.getMessage());
            }
        }

        // Chat system
        try {
            if (isEnabled("chat")) {
                ChatFormatting chat = new ChatFormatting(this, ranks, placeholders);

                chat.setNameProvider(player ->
                        nicknames != null
                                ? nicknames.getFormattedNickname(player)
                                : player.getName()
                );

                getServer().getPluginManager().registerEvents(chat, this);
            }
        } catch (Exception e) {
            reportException("Chat",e);
            if (debug_mode == true) {
                getLogger().warning("Failed to start chat system: " + e.getMessage());
            }
        }
    }



    // Tasks that are performed when the server is stopped with the plugin installed
    @Override
    public void onDisable() {
        // Safely shutdown critical modules
        shutdownSafely("Control Panel", () -> {if (control != null) control.stop();});
        shutdownSafely("TPA", () -> {if (tpa != null) tpa.shutdown();});
        if (optimization != null) {
            shutdownSafely("Optimization", optimization::shutdown);
        } else {
            shutdownSafely("Tablist", () -> {if (tablist != null) tablist.stop();});
            shutdownSafely("Scoreboard", () -> {if (scoreboard != null) scoreboard.stop();});}
        shutdownSafely("Placeholders", () -> {if (placeholders != null) placeholders.stop();});
        shutdownSafely("Moderation", () -> {if (moderation != null) moderation.close();});
        shutdownSafely("InfoBar", () -> {if (infoBar != null) {infoBar.shutdown();}});
        if (playerSetup != null) {playerSetup.shutdown();}

        // Save and reload
        try {
            if (levels != null) {
                levels.save();
            }
        } catch (Exception e) {reportException("Levels",e);getLogger().warning("Failed to save levels: " + e.getMessage());}
        try {
            if (bounties != null) {
                bounties.save();
            }
        } catch (Exception e) {reportException("Bounties",e);getLogger().warning("Failed to save bounties: " + e.getMessage());}
        if (contracts != null) {
            contracts.reload();
        }
        if (papiExpansion != null) {
            papiExpansion.unregister();
        }

        // Finally print the message notifying user that plugin disabled.
        getLogger().info(plugin_name+" has been disabled");
    }


    // meth that unloads modules
    private void unloadModules() {
        shutdownSafely("Control Panel", () -> {if (control != null) control.stop();});
        shutdownSafely("Optimization", () -> {if (optimization != null) optimization.shutdown();});
        shutdownSafely("Placeholders", () -> {if (placeholders != null) placeholders.stop();});
        shutdownSafely("Moderation", () -> {if (moderation != null) moderation.close();});
        shutdownSafely("InfoBar", () -> {if (infoBar != null) infoBar.shutdown();});
        shutdownSafely("Levels", () -> {if (levels != null) levels.save();});
        shutdownSafely("Bounties", () -> {if (bounties != null) bounties.save();});
        shutdownSafely("Contracts", () -> {if (contracts != null) contracts.reload();});
        shutdownSafely("PlaceholderAPI", () -> {if (papiExpansion != null) papiExpansion.unregister();});
        shutdownSafely("TPA", () -> {if (tpa != null) tpa.shutdown();});
        shutdownSafely("Item Lore", () -> {if (itemLore != null) itemLore.shutdown();});
        Bukkit.getScheduler().cancelTasks(this);
        HandlerList.unregisterAll(this);
        Bukkit.getServicesManager().unregisterAll(this);
        HandlerList.unregisterAll(this);

        if (playerSetup != null) {playerSetup.registerListeners();}
        ranks = null;
        permissions = null;
        sounds = null;
        papiExpansion = null;
        placeholders = null;
        tablist = null;
        scoreboard = null;
        auction = null;
        economyCommands = null;
        enderChest = null;
        homes = null;
        warps = null;
        menu = null;
        nicknames = null;
        tpa = null;
        kits = null;
        kitGui = null;
        kitCommands = null;
        rtp = null;
        optimization = null;
        levels = null;
        economy = null;
        contracts = null;
        contractGui = null;
        bounties = null;
        bountyGui = null;
        playerInfo = null;
        playerInfoGui = null;
        control = null;
        moderation = null;
        shop = null;
        auction = null;
        support = null;
        infoBar = null;
        infoBarMenu = null;
        configMenu = null;
        toggleSystem = null;
        rankCommands = null;
        moderationCommandHandler = null;
        infoBarCommands = null;
        nicknameCommands = null;
        playerInformationCommands = null;
        warpCommands = null;
        commandSystem = null;
        contractCommands = null;
        bountyCommands = null;
        homeCommands = null;
        playerShopSystem = null;
        shopGui = null;
        itemLore = null;
    }

    // meth that reloads modules.. not the entire plugin.
    public boolean reloadModules() {
        try {
            unloadModules();
            reloadConfig();
            initializeModules();

            getLogger().info(plugin_name+" modules have been reloaded.");
            return true;
        } catch (Exception e) {
            reportException("Reloading",e);
            getLogger().severe("Failed to reload " + plugin_name + " modules: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }


    // Reload the plugin (a command btw)
    // A bug: if you randomly encounter the scoreboard only showing SSMP as title and empty lines, do not plug this method in onEnable(), it crashes dude.
    public boolean reloadSSMP() {
        try {
            reloadConfig();
            if (optimization != null) {optimization.refresh();}
            if (sounds != null) {sounds.reload();}
            if (rtp != null) {rtp.reload();}
            if (scoreboard != null && playerInfo != null) {scoreboard.setPlayerInformationSystem(playerInfo);}
            if (scoreboard != null) {scoreboard.reload();}
            if (economy != null) {economy.reload();}
            if (scoreboard != null) {scoreboard.reload();}
            if (tablist != null) {tablist.reload();}
            if (kits != null) {kits.reload();}
            if (shop != null) {shop.reload();}
            if (itemLore != null) {itemLore.reload();}
            if (moderation != null) {moderation.reloadFromConfig();}
            if (infoBar != null) { infoBar.reload(); }
            if (tpa != null) {tpa.reload();}
            if (contracts != null) {contracts.reload();}
            getLogger().info(plugin_name+"'s configuration has been reloaded succesfully'");
            return true;
        } catch (Exception e) {
            reportException("Reloading",e);
            getLogger().severe("Failed to reload"+plugin_name+"configuration because of exception: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }
    public void reportException(Throwable exception) {
        if (telemetry != null) {
            telemetry.reportException(exception);
        }

        if (issueResolver != null) {
            issueResolver.reportException("Unknown", exception);
        }
    }

    public void reportException(String module, Throwable exception) {
        if (telemetry != null) {
            telemetry.reportException(exception);
        }

        if (issueResolver != null) {
            issueResolver.reportException(module, exception);
        }
    }

    // Method that creates the configuration (config.yml) file
    private void createConfig() {
        if (!getDataFolder().exists() && !getDataFolder().mkdirs()) {
            throw new RuntimeException("Failed to create "+plugin_name+" data folder.");
        }
        File configFile = new File(getDataFolder(), "config.yml");
        if (!configFile.exists()) {
            try {
                if (!configFile.createNewFile()) {
                    throw new IOException("Could not create config.yml.");
                }
            } catch (IOException e) {
                throw new RuntimeException("Failed to create config.yml because exception: ", e);
            }
        }

        reloadConfig();
        FileConfiguration config = getConfig();

        // All the values that will be added to the module config (config.yml). This is in order btw. Pls do not write memes here,
        // becuz memes belong in classes, not in final product...

        config.options().setHeader(List.of(
                "Welcome to Siddy's Simple Plugin config.yml",
                "This file contains all the core enabling and disabling of modules, along with the configuration of standalone modules.",
                "If you do not understand this, I recommend reading QuickStartGuide.pdf in the SiddysSimplePlugin folder.",
                "The Quick Start Guide does not cover every feature, but it should be enough to get started.",
                "Read the documentation and please report bugs on the issue tracker.",
                "Thank you :)"
        ));

        // The most important thing on top, telemetry, because ppl just can't seem to find it (blindness IV)
        config.addDefault("telemetry.enabled", true);

        // These are modules with standalone configs.
        config.setComments("modules", List.of("Use this modules section to enable and disable modules (both core and standalone) and also configure some of them..."));
        config.addDefault("modules.permissions.enabled", true);
        config.addDefault("modules.economy.enabled", true);
        config.addDefault("modules.contracts.enabled", true);
        config.addDefault("modules.bounties.enabled", true);
        config.addDefault("modules.shop.enabled", true);
        config.addDefault("shop.selection-screen", true);
        config.addDefault("modules.warps.enabled", true);
        config.addDefault("modules.kits.enabled", true);
        config.addDefault("modules.rtp.enabled", true);
        config.addDefault("modules.cpanel.enabled", false);
        config.addDefault("modules.levels.enabled", true);
        config.addDefault("modules.scoreboard.enabled", true);
        config.addDefault("modules.chat.enabled", true);
        config.addDefault("modules.placeholders.enabled", true);
        config.addDefault("modules.menu.enabled", true);
        config.addDefault("modules.auction.enabled", true);
        config.addDefault("modules.tablist.enabled", true);
        config.addDefault("modules.enderchest.enabled", true);
        config.addDefault("modules.homes.enabled", true);
        config.addDefault("modules.infobar.enabled", true);
        config.addDefault("modules.nickname.enabled", true);
        config.addDefault("modules.tpa.enabled", true);
        config.addDefault("modules.playerinfo.enabled", true);
        config.addDefault("modules.item-lore.enabled", true);

        // These are modules with core config
        // Auction house
        config.addDefault("modules.auction.max-auction-price", 1000000);
        config.addDefault("modules.auction.negate-buy-price", 0);
        config.addDefault("modules.auction.max-pages", 10);
        config.addDefault("modules.auction.non-sellable-items", List.of("COMPASS"));

        // Tablist
        config.addDefault("modules.tablist.header.enabled", true);
        config.addDefault("modules.tablist.header.lines", List.of(
                "",
                "&8&m--------------------------------",
                "<title_shine>",
                "&7Welcome, &f%player_nickname%",
                "&7Online: &a%online%&7/&a%max_players%",
                ""
        ));

        config.addDefault("modules.tablist.footer.enabled", true);
        config.addDefault("modules.tablist.footer.lines", List.of(
                "",
                "&7Ping: &f%ping%ms",
                "&7Thanks a &lLOT&r&7 for getting &l&6Siddy's Simple Plugin&r&7!",
                "&7<rainbow_heart>",
                "&8&m--------------------------------",
                ""
        ));

        config.addDefault("modules.tablist.player-list.enabled", true);
        config.addDefault("modules.tablist.player-list.format",
                "%player_prefix%%player_nickname%%player_suffix%");

        // Ender chest
        config.addDefault("modules.enderchest.doubled", false);

        // Homes
        config.addDefault("modules.homes.max-homes", 3);


        config.options().copyDefaults(true);
        saveConfig();
    }

    // This method provides a failsafe for shutting down (disabling) modules...
    private void shutdownSafely(String module, Runnable action) {
        try {
            action.run();
        } catch (Exception e) {
            reportException("Shutdowning safely", e);
            getLogger().severe("Failed to shut down " + module + ": " + e.getMessage());
            e.printStackTrace();
        }
    }

    // Meth that returns weather module enabled or no
    private boolean isEnabled(String module) {
        return getConfig().getBoolean("modules." + module + ".enabled", true);
    }

    // Getters : These meths allow other files to access module classes directly
    public HomeSystem getHomes() {return homes;}
    public EnderChestSystem getEnderChest() {return enderChest;}
    public WarpSystem getWarps() {return warps;}
    public Economy getEconomy() {return economy;}
    public ContractSystem getContracts() {return contracts;}
    public ContractGUI getContractGui() {return contractGui;}
    public BountySystem getBounties() {return bounties;}
    public BountyGUI getBountyGui() {return bountyGui;}
    public PlayerConfigurationSystem getPlayerInfo() {return playerInfo;}
    public PlayerConfigurationGUI getPlayerInfoGui() {return playerInfoGui;}
    public LevelSystem getLevels() {return levels;}
    public KitGUI getKitGui() {return kitGui;}
    public RTPSystem getRTP() {return rtp;}
    public RankSystem getRanks() {return ranks;}
    public PlaceholderSystem getPlaceholders() {return placeholders;}
    public ConfigSystem getConfigSystem() {return configMenu;}
    public SupportMain getSupport() {return support;}
    public TPASystem getTPA() {return tpa;}
    public SiddyAPI getSiddyAPI() {return siddyAPI;}

    // for api
    public PermissionSystem getPermissions() {return permissions;}
    public SoundSystem getSounds() {return sounds;}
    public PlacholderAPISupport getPapiExpansion() {return papiExpansion;}
    public TabListSystem getTablist() {return tablist;}
    public ScoreboardSystem getScoreboard() {return scoreboard;}
    public AuctionHouse getAuction() {return auction;}
    public EconomyCommands getEconomyCommands() {return economyCommands;}
    public NicknameSystem getNicknames() {return nicknames;}
    public KitSystem getKits() {return kits;}
    public KitCommands getKitCommands() {return kitCommands;}
    public OptimizationSystem getOptimization() {return optimization;}
    public ControlPanel getControl() {return control;}
    public ModerationSystem getModeration() {return moderation;}
    public ShopSystem getShop() {return shop;}
    public InfoBarSystem getInfoBar() {return infoBar;}
    public InfoBarGUI getInfoBarMenu() {return infoBarMenu;}
    public MenuSystem getMenu() {return menu;}
    public ShopSystemGUI getShopGui() { return shopGui; }
    public PlaceholderSystem getPlaceholderSystem() {return placeholders; }
    public ToggleSystem getToggleSystem() {return toggleSystem;}
    public ItemLoreSystem getItemLore() {return itemLore;}
    public ConfigSystem getConfigMenu() {return configMenu;}
    public PlayerSetupSystem getPlayerSetup() {return playerSetup;}
}

// Thank you for choosing Siddy's Simple Plugin :D
// If you are a developer, consider emailing me directly at siddy0060@gmail.com if you find any MAJOR BUGS
// Or just put them in the Issue Tracker in github. It would be very grateful if you could point out some
// Thanks, again?