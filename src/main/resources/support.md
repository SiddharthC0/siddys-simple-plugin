# SSMP Support Guide

Welcome to **Siddy's Simple Plugin (SSMP)**!

SSMP is a beginner-friendly, quick and easy way to add tons of features to your Minecraft server without spending hours searching for and installing separate plugins.

From economy and moderation to player utilities, inventory tools, teams, teleportation, cosmetics and much more, SSMP aims to bring everything together in one place.

## Plugin Information

- **Name:** SiddysSimplePlugin
- **Version:** 9.1.27
- **Build:** B.U.I. 08
- **Version Identifier:** V.I. 09
- **Author:** Siddy
- **API Version:** 1.21.8

**Website:**  
https://siddys-simple-plugin.siddy.workers.dev

## Integrations

SSMP can integrate with other plugins to provide additional functionality.

**Vault**

Optional integration used for economy-related compatibility.

**PlaceholderAPI**

Optional integration that allows SSMP placeholders to be used in supported plugins.

You don't need either integration to load SSMP itself. Some features and integrations may be unavailable without their respective dependencies.

## Getting Help

You can access this guide in-game using:

`/support`

You can also open a specific topic:

`/support <name>`

Or a specific section:

`/support <name> <subname>`

`/help` is an alias for `/support`.

# COMMANDS

SSMP provides a large collection of commands. Some open menus, some manage server systems, and others provide quick utilities.

Commands may require specific permissions. Check the Permissions section if a command doesn't work.

## GeneralCommands

**`/ssmp`**

Opens the main SSMP management command.

Aliases:
- `/siddysimpleplugin`
- `/menu`

**`/ssmp reload`**

Reloads SSMP.

**`/ssmp permission`**

Accesses SSMP permission management.

**`/rtp`**

Opens the Random Teleport menu.

Aliases:
- `/randomtp`
- `/wild`
- `/wildtp`
- `/randomteleport`

## EconomyCommands

Manage player balances and transfer money.

**`/economy balance`**

Checks your balance.

Aliases: `/bal`, `/balance`

**`/economy pay <player> <amount>`**

Sends money to another player.

**`/economy give <player> <amount>`**

Gives money to a player.

**`/economy take <player> <amount>`**

Removes money from a player's balance.

**`/economy set <player> <amount>`**

Sets a player's balance.

Alias for `/economy`: `/eco`

## ShopCommands

**`/shop`**

Opens the SSMP server shop.

Alias: `/store`

## AuctionCommands

Buy and sell items through the Auction House.

**`/ah`**

Opens the Auction House.

**`/ah sell <price>`**

Lists the item you're currently holding for sale.

**`/ah remove <id>`**

Removes one of your listings.

Aliases:
- `/auctionhouse`
- `/auction`

## EnderChestCommands

**`/enderchest`**

Opens your Ender Chest.

Aliases:
- `/ec`
- `/echest`

## HomeCommands

Save locations and return to them whenever you want.

**`/sethome <name>`**

Saves your current location as a home.

**`/home <name>`**

Teleports you to a saved home.

**`/home`**

Opens the homes menu.

**`/homes`**

Opens the homes menu.

**`/delhome <name>`**

Deletes a saved home.

## WarpCommands

Server warps let players travel to shared locations.

**`/setwarp <name>`**

Creates a server warp at your current location.

**`/warp <name>`**

Teleports you to a server warp.

**`/warp`**

Opens the warps menu.

**`/warps`**

Opens the warps menu.

**`/delwarp <name>`**

Deletes a server warp.

Alias for `/warp`: `/w`

## NicknameCommands

Change how your name appears to other players.

**`/nick <nickname>`**

Changes your nickname.

**`/nick off`**

Removes your nickname.

**`/nick color`**

Opens or accesses nickname colour options.

Aliases:
- `/nickname`
- `/nicky`

**`/realname`**

Reveals the real name of a player using a nickname.

Aliases:
- `/revealname`
- `/namewhat`

## KitCommands

Create, manage and use predefined item kits.

**`/kit`**

Opens the kits menu.

**`/kit <name>`**

Uses a kit.

**`/kit create <name>`**

Creates a kit.

**`/kit delete <name>`**

Deletes a kit.

**`/kit edit <name>`**

Edits a kit.

**`/kit give <player> <kit>`**

Gives a kit to a player.

**`/kit list`**

Displays available kits.

**`/kit reload`**

Reloads kit data.

Aliases:
- `/kits`
- `/kitgui`
- `/kitsgui`
- `/kitsshop`
- `/kitshop`

## ContractCommands

**`/contracts`**

Opens the Contracts GUI.

Aliases:
- `/contractsgui`
- `/contractgui`
- `/contract`

Permission: `ssmp.contracts.use`

## BountyCommands

**`/bounty`**

Opens the Bounties GUI.

Aliases:
- `/bountygui`
- `/bounties`

Permission: `ssmp.bounties.use`

## PlayerInformationCommands

**`/playerinfo`**

Opens your player profile.

Aliases:
- `/pinfo`
- `/info`
- `/playerinfogui`

## ControlPanelCommands

**`/cpanel <start|stop|status>`**

Controls the SSMP Control Panel web server.

Alias: `/controlpanel`

Permission: `ssmp.cpanel`

## ConfigurationCommands

**`/configp`**

Opens the SSMP module configuration menu.

Alias: `/spconfig`

Permission: `ssmp.config`

## InfoBarCommands

**`/infobar [on/off/toggle/reload]`**

Manages your personal InfoBar.

Alias: `/ibar`

Permission for reloading: `ssmp.infobar.reload`

## TeleportCommands

Send and receive teleport requests.

**`/tpa <playername/playernickname>`**

Requests to teleport to another player.

Alias: `/tpplayer`

**`/tpahere <playername/playernickname>`**

Requests that another player teleport to your position.

**`/tpaccept`**

Accepts a teleport request.

**`/tpdeny`**

Denies a teleport request.

**`/tpcancel`**

Cancels your teleport request.

All teleport request commands use:

`ssmp.tpa`

## MessagingCommands

Communicate privately with other players.

**`/msg <player> <message>`**

Sends a private message.

Aliases:
- `/tell`
- `/whisper`

**`/reply <message>`**

Replies to your last private message.

Alias: `/r`

## MailCommands

**`/mail`**

Manages your mailbox.

Permissions:
- `ssmp.communication.mail.read`
- `ssmp.communication.mail.send`
- `ssmp.communication.mail.clear`

## ModerationCommands

Tools for managing players and keeping your server under control.

**`/mute <player> <duration|permanent> <reason>`**

Mutes a player.

**`/unmute <player>`**

Removes a player's mute.

**`/warn <player> <reason>`**

Warns a player.

**`/ban <player> <duration|permanent> <reason>`**

Bans a player.

**`/unban <player>`**

Removes a player's ban.

**`/filter <add|remove|list|reload>`**

Manages blocked chat terms.

**`/history <player>`**

Displays a player's moderation history.

**`/resetviolations <player>`**

Resets a player's chat-filter violation count.

## PlayerCommands

SSMP also includes a collection of commands for everyday player information and convenience.

**`/feed`**

Restores your hunger.

**`/heal`**

Restores your health.

**`/fly`**

Toggles flight.

**`/god`**

Toggles god mode.

**`/near`**

Finds nearby players.

**`/repair`**

Repairs your held item.

**`/trash`**

Opens a disposal inventory.

## InventoryCommands

Manage items and inventories with these commands.

**`/anvil`**

Opens a portable anvil.

**`/enchanting`**

Opens a portable enchanting table.

**`/grindstone`**

Opens a portable grindstone.

**`/smithingtable`**

Opens a portable smithing table.

**`/loom`**

Opens a portable loom.

**`/cartographytable`**

Opens a portable cartography table.

**`/stonecutter`**

Opens a portable stonecutter.

**`/furnace`**

Opens a portable furnace.

**`/blastfurnace`**

Opens a portable blast furnace.

**`/smoker`**

Opens a portable smoker.

**`/brewingstand`**

Opens a portable brewing stand.

**`/more`**

Fills your held item stack.

**`/repairall`**

Repairs all damaged items in your inventory.

**`/rename`**

Renames your held item.

**`/lore`**

Edits your held item's lore.

**`/iteminfo`**

Displays information about your held item.

**`/itemdb`**

Displays material information about your held item.

**`/durability`**

Displays your held item's durability.

**`/clear`**

Clears your inventory.

**`/stack`**

Combines compatible inventory stacks.

**`/compact`**

Compacts materials into blocks.

**`/uncompact`**

Converts blocks back into materials.

**`/equip`**

Equips held armour.

**`/unequip`**

Unequips armour.

**`/invsee`**

Views another player's inventory.

**`/endersee`**

Views another player's Ender Chest.

**`/recipe`**

Displays recipes for an item.

**`/recipes`**

Displays recipe information.

**`/invinfo`**

Displays inventory statistics.

**`/armor`**

Displays equipped armour.

## TeamCommands

SSMP includes a team management system.

**`/team <create|disband|list|info|invite|accept|deny|leave|kick|promote|demote|transfer|rename|chat|ally|unally>`**

Manages SSMP teams.

Alias: `/teams`

Permission: `ssmp.team.use`

The available operations include creating and disbanding teams, inviting players, managing members, transferring ownership, using team chat and managing alliances.

## PlayerUtilitiesCommands

These commands provide information about players and their activity.

**`/ping [player]`** — Views your or another player's ping.

**`/pingall`** — Views the ping of every online player.

**`/playtime [player]`** — Views a player's total playtime.

**`/playtimetop`** — Displays playtime rankings.

**`/seen <player>`** — Views when a player was last online.

**`/firstjoin <player>`** — Views when a player first joined.

**`/lastonline <player>`** — Views a player's last online date.

**`/online`** — Views the online player count.

**`/onlinecount`** — Displays the number of online players.

**`/playerlist`** — Lists online players.

**`/whois <player>`** — Views detailed player information.

**`/getuuid <player>`** — Retrieves a player's UUID.

### Location and World Information

**`/coords [player]`** — Views a player's coordinates.

**`/location [player]`** — Views a player's location.

**`/biome`** — Views your current biome.

**`/worldinfo`** — Views information about your current world.

**`/worldlist`** — Lists available worlds.

**`/height`** — Views your current height.

**`/depth`** — Views your current depth.

**`/direction`** — Views your facing direction.

**`/compass`** — Views your compass direction and target.

**`/distance <player>`** — Calculates the distance to another player.

### Player Status

**`/healthinfo [player]`** — Views a player's health information.

**`/foodinfo`** — Views your food level.

**`/saturation`** — Views your saturation.

**`/exhaustion`** — Views your exhaustion.

**`/airinfo`** — Views your remaining air.

**`/expinfo`** — Views your experience information.

**`/levelinfo`** — Views your experience level information.

**`/gamemodeinfo [player]`** — Views a player's gamemode.

**`/helditem [player]`** — Views a player's held item.

**`/armorinfo [player]`** — Views a player's armour.

**`/maxhealthinfo [player]`** — Views a player's maximum health.

### Movement

**`/walkspeed <0.0-1.0>`**

Changes your walking speed.

**`/flyspeed <0.0-1.0>`**

Changes your flying speed.

**`/speedreset`**

Resets your movement speeds.

### Personal Environment

Change your personal time and weather.

**`/ptime <ticks>`**

Changes your personal time.

**`/pweather <clear|downfall>`**

Changes your personal weather.

**`/resetptime`**

Resets your personal time.

**`/resetpweather`**

Resets your personal weather.

### Additional Utilities

**`/hat`** — Wears your held item as a hat.

**`/afk`** — Toggles your AFK status.

**`/serveruptime`** — Views server uptime.

**`/tps`** — Views server TPS.

**`/memory`** — Views server memory usage.

**`/entitycount`** — Counts entities in your current world.

**`/chunkinfo`** — Views information about your current chunk.

**`/blockinfo`** — Views information about the block beneath you.

**`/targetblock`** — Views information about the block you're looking at.

**`/lightlevel`** — Views your current block's light level.

**`/worldtime`** — Views your current world's time.

**`/worldweather`** — Views your current world's weather.

**`/highestblock`** — Finds the highest block at your coordinates.

**`/spawninfo`** — Views your world's spawn coordinates.

**`/pingtop`** — Views players with the highest ping.

## FunCommands

SSMP also includes a collection of cosmetic effects and fun commands.

These commands are intended for visual effects, sounds and harmless player interactions.

### Particle and Visual Effects

`/flames [player]` — Surrounds a player with flame particles.

`/smoke [player]` — Creates a smoke effect around a player.

`/sparkle [player]` — Creates a sparkling particle effect.

`/lightningfx [player]` — Creates cosmetic lightning.

`/explosionfx [player]` — Creates a fake explosion effect.

`/lavafx [player]` — Creates a cosmetic lava effect.

`/soulfire [player]` — Creates a soul-fire particle effect.

`/portal [player]` — Creates portal particles.

`/rainbow [player]` — Creates a rainbow particle effect.

`/fireworks [player]` — Creates a firework particle display.

`/meteor [player]` — Creates a cosmetic meteor effect.

`/firecircle [player]` — Creates a circle of flame particles.

`/lavashower [player]` — Creates a cosmetic lava shower.

`/soulstorm [player]` — Creates a soul particle storm.

### Sounds and Player Effects

`/totemfx [player]` — Plays a totem activation effect.

`/enderfx [player]` — Plays an enderman teleport effect.

`/scare [player]` — Surprises a player with a spooky effect.

`/creeper [player]` — Plays a creeper fuse sound.

`/ghast [player]` — Plays a ghast sound.

`/burp [player]` — Plays a burp sound.

`/laugh [player]` — Plays a funny villager sound.

`/yeet [player]` — Gives a player a harmless upward launch.

`/spin [player]` — Turns a player around.

`/confuse [player]` — Briefly confuses a player.

`/vanishfx [player]` — Creates a fake vanish effect.

`/jumpscare [player]` — Surprises a player with a jumpscare.

### Server-Wide Effects

`/disco` — Starts a server-wide disco effect.

`/earthquake [player]` — Creates a cosmetic earthquake effect.

`/thunderstorm` — Creates a server-wide cosmetic thunderstorm.

`/confetti` — Creates a server-wide confetti effect.

`/party` — Starts a server-wide party effect.

`/celebrate [player]` — Creates a celebration around a player.

## SupportCommands

**`/support`**

Opens this support guide.

**`/support <name>`**

Opens documentation for a specific topic.

**`/support <name> <subname>`**

Opens a specific section within a topic.

Alias: `/help`

# PERMISSIONS

SSMP uses permission nodes to control access to its features.

A permission node is a string that determines whether a player can use a particular command or feature.

For example:

`ssmp.shop.use`

Some permissions are available to everyone by default. Others are restricted to server operators.

The following sections describe the permission nodes declared in the plugin descriptor.

## Understanding Defaults

**Everyone**

The permission defaults to `true`. Players generally receive it without needing to be operators.

**Operators**

The permission defaults to `op`. Server operators receive it by default.

A permissions manager can be used to grant or deny permissions individually.

## Moderation Permissions

`ssmp.moderation.admin`

Grants the administrator permission group.

`ssmp.moderation.mute` — Allows muting players.

`ssmp.moderation.unmute` — Allows removing mutes.

`ssmp.moderation.warn` — Allows warning players.

`ssmp.moderation.ban` — Allows banning players.

`ssmp.moderation.unban` — Allows removing bans.

`ssmp.moderation.filter` — Allows managing blocked chat terms.

`ssmp.moderation.history` — Allows viewing moderation history.

`ssmp.moderation.reset` — Allows resetting chat-filter violations.

`ssmp.moderation.notify` — Allows receiving moderation notifications.

`ssmp.moderation.bypass` — Allows bypassing chat moderation.

All individually declared moderation permissions default to operators.

## Rank Permissions

`ssmp.rank.use` — Allows using rank commands.

`ssmp.rank.create` — Allows creating ranks.

`ssmp.rank.delete` — Allows deleting ranks.

`ssmp.rank.give` — Allows assigning ranks to players.

`ssmp.rank.remove` — Allows removing ranks from players.

`ssmp.rank.setprefix` — Allows changing rank prefixes.

`ssmp.rank.setsuffix` — Allows changing rank suffixes.

`ssmp.rank.setname` — Allows changing rank display names.

All rank permissions default to operators.

## Permission Management

`ssmp.permission.use` — Allows using SSMP permission management.

`ssmp.permission.player` — Allows managing player permissions.

`ssmp.permission.rank` — Allows managing rank permissions.

All default to operators.

## Economy Permissions

`ssmp.economy.use` — Allows using economy management commands.

`ssmp.economy.balance` — Allows viewing balances.

`ssmp.economy.pay` — Allows sending money to players.

`ssmp.economy.give` — Allows giving money to players.

`ssmp.economy.take` — Allows taking money from players.

`ssmp.economy.set` — Allows setting player balances.

Balance and pay default to everyone.

Economy management permissions default to operators.

## Shop Permissions

`ssmp.shop.use`

Allows using the SSMP shop.

Default: Everyone.

## Auction Permissions

`ssmp.auction.use` — Allows accessing the Auction House.

`ssmp.auction.sell` — Allows listing items.

`ssmp.auction.buy` — Allows buying listings.

`ssmp.auction.remove` — Allows removing your own listings.

All four permissions default to everyone.

## Kit Permissions

`ssmp.kits.use` — Allows using kits.

`ssmp.kits.create` — Allows creating and editing kits.

`ssmp.kits.delete` — Allows deleting kits.

`ssmp.kits.give` — Allows giving kits to players.

Using kits defaults to everyone.

Kit management permissions default to operators.

## Crate Permissions

`ssmp.crates.use` — Allows using crates.

`ssmp.crates.create` — Allows creating crates.

`ssmp.crates.delete` — Allows deleting crates.

`ssmp.crates.give` — Allows giving crate keys.

The administrator group includes all four crate permissions.

The descriptor individually declares `ssmp.crates.give` with an operator default. The other crate nodes are included through the administrator group's children.

## Nickname Permissions

`ssmp.nickname.use` — Allows using nicknames.

`ssmp.nickname.color` — Allows changing nickname colours.

Both default to operators.

## Home Permissions

`ssmp.homes.use` — Allows using and viewing homes.

`ssmp.homes.sethome` — Allows setting homes.

`ssmp.homes.delete` — Allows deleting homes.

All default to everyone.

`ssmp.homes.icon` — Allows changing home icons.

Default: Everyone.

## Warp Permissions

`ssmp.warps.use` — Allows using server warps.

`ssmp.warps.set` — Allows setting server warps.

`ssmp.warps.delete` — Allows deleting server warps.

Using warps defaults to everyone.

Setting and deleting warps default to operators.

## Other Feature Permissions

`ssmp.rtp.use` — Allows using Random Teleport. Default: Everyone.

`ssmp.enderchest.use` — Allows using the Ender Chest. Default: Everyone.

`ssmp.contracts.use` — Allows using the Contracts GUI. Default: Everyone.

`ssmp.bounties.use` — Allows using the Bounties GUI. Default: Everyone.

`ssmp.playerinfo.use` — Allows using the Player Information GUI. Default: Everyone.

`ssmp.playershop` — Allows using the player shop system. Default: Everyone.

`ssmp.tpa` — Allows players to teleport to each other. Default: Everyone.

## Control and Configuration Permissions

`ssmp.config` — Allows access to the SSMP module manager. Default: Operators.

`ssmp.cpanel` — Allows access to SSMP Control Panel server controls. Default: Operators.

`ssmp.infobar.reload` — Allows reloading the InfoBar configuration. Default: Operators.

`ssmp.revealname` — Allows revealing names from nicknames. Default: Everyone.

## Player Permissions

The following permissions control player utility commands.

All of these permissions default to everyone unless otherwise stated.

`ssmp.player.feed` — Allows using `/feed`.

`ssmp.player.heal` — Allows using `/heal`.

`ssmp.player.fly` — Allows using `/fly`. Default: Operators.

`ssmp.player.god` — Allows using `/god`. Default: Operators.

`ssmp.player.near` — Allows using `/near`.

`ssmp.player.repair` — Allows using `/repair`. Default: Operators.

`ssmp.player.trash` — Allows using `/trash`.

`ssmp.player.ping` — Allows viewing player ping.

`ssmp.player.pingall` — Allows viewing all player pings.

`ssmp.player.playtime` — Allows viewing player playtime.

`ssmp.player.playtimetop` — Allows viewing playtime rankings.

`ssmp.player.seen` — Allows checking last online dates.

`ssmp.player.firstjoin` — Allows checking first join dates.

`ssmp.player.lastonline` — Allows checking last online dates.

`ssmp.player.online` — Allows viewing online status.

`ssmp.player.onlinecount` — Allows viewing online player counts.

`ssmp.player.playerlist` — Allows listing online players.

`ssmp.player.whois` — Allows viewing player information.

`ssmp.player.getuuid` — Allows retrieving player UUIDs.

`ssmp.player.coords` — Allows viewing player coordinates.

`ssmp.player.location` — Allows viewing player locations.

`ssmp.player.biome` — Allows viewing the current biome.

`ssmp.player.worldinfo` — Allows viewing world information.

`ssmp.player.worldlist` — Allows listing worlds.

`ssmp.player.height` — Allows viewing current height.

`ssmp.player.depth` — Allows viewing current depth.

`ssmp.player.direction` — Allows viewing facing direction.

`ssmp.player.compass` — Allows viewing compass information.

`ssmp.player.distance` — Allows calculating player distances.

`ssmp.player.healthinfo` — Allows viewing player health.

`ssmp.player.foodinfo` — Allows viewing food level.

`ssmp.player.saturation` — Allows viewing saturation.

`ssmp.player.exhaustion` — Allows viewing exhaustion.

`ssmp.player.airinfo` — Allows viewing remaining air.

`ssmp.player.expinfo` — Allows viewing experience information.

`ssmp.player.levelinfo` — Allows viewing level information.

`ssmp.player.walkspeed` — Allows changing walking speed.

`ssmp.player.flyspeed` — Allows changing flying speed.

`ssmp.player.speedreset` — Allows resetting movement speeds.

`ssmp.player.ptime` — Allows changing personal time.

`ssmp.player.pweather` — Allows changing personal weather.

`ssmp.player.resetptime` — Allows resetting personal time.

`ssmp.player.resetpweather` — Allows resetting personal weather.

`ssmp.player.hat` — Allows wearing held items as hats.

`ssmp.player.afk` — Allows toggling AFK status.

`ssmp.player.serveruptime` — Allows viewing server uptime.

`ssmp.player.tps` — Allows viewing server TPS.

`ssmp.player.memory` — Allows viewing server memory.

`ssmp.player.entitycount` — Allows counting world entities.

`ssmp.player.chunkinfo` — Allows viewing chunk information.

`ssmp.player.blockinfo` — Allows viewing block information.

`ssmp.player.targetblock` — Allows viewing target block information.

`ssmp.player.lightlevel` — Allows viewing light levels.

`ssmp.player.worldtime` — Allows viewing world time.

`ssmp.player.worldweather` — Allows viewing world weather.

`ssmp.player.gamemodeinfo` — Allows viewing player gamemodes.

`ssmp.player.helditem` — Allows viewing held items.

`ssmp.player.armorinfo` — Allows viewing player armour.

`ssmp.player.maxhealthinfo` — Allows viewing maximum health.

`ssmp.player.highestblock` — Allows checking highest block positions.

`ssmp.player.spawninfo` — Allows viewing world spawn information.

`ssmp.player.pingtop` — Allows viewing ping rankings.

## Communication Permissions

`ssmp.communication.message` — Allows sending private messages. Default: Everyone.

`ssmp.communication.reply` — Allows replying to private messages. Default: Everyone.

`ssmp.communication.mail.send` — Allows sending mail. Default: Everyone.

`ssmp.communication.mail.read` — Allows reading mail. Default: Everyone.

`ssmp.communication.mail.clear` — Allows clearing mail. Default: Everyone.

## Inventory Permissions

These permissions control SSMP's inventory and portable workstation commands.

### Portable Workstations

The following permissions all default to everyone:

`ssmp.inventory.anvil`

`ssmp.inventory.enchanting`

`ssmp.inventory.grindstone`

`ssmp.inventory.smithingtable`

`ssmp.inventory.loom`

`ssmp.inventory.cartographytable`

`ssmp.inventory.stonecutter`

`ssmp.inventory.furnace`

`ssmp.inventory.blastfurnace`

`ssmp.inventory.smoker`

`ssmp.inventory.brewingstand`

### Item and Inventory Management

`ssmp.inventory.more` — Allows filling held item stacks. Default: Operators.

`ssmp.inventory.repairall` — Allows repairing all damaged inventory items. Default: Operators.

`ssmp.inventory.rename` — Allows renaming held items. Default: Operators.

`ssmp.inventory.lore` — Allows editing held item lore. Default: Operators.

`ssmp.inventory.iteminfo` — Allows viewing held item information. Default: Everyone.

`ssmp.inventory.itemdb` — Allows viewing held item material information. Default: Everyone.

`ssmp.inventory.durability` — Allows viewing held item durability. Default: Everyone.

`ssmp.inventory.clear` — Allows clearing inventories. Default: Operators.

`ssmp.inventory.stack` — Allows combining compatible inventory stacks. Default: Everyone.

`ssmp.inventory.compact` — Allows compacting materials into blocks. Default: Everyone.

`ssmp.inventory.uncompact` — Allows converting blocks back into materials. Default: Everyone.

`ssmp.inventory.equip` — Allows equipping held armour. Default: Everyone.

`ssmp.inventory.unequip` — Allows unequipping armour. Default: Everyone.

`ssmp.inventory.invsee` — Allows viewing another player's inventory. Default: Operators.

`ssmp.inventory.endersee` — Allows viewing another player's Ender Chest. Default: Operators.

`ssmp.inventory.recipe` — Allows viewing item recipes. Default: Everyone.

`ssmp.inventory.recipes` — Allows viewing recipe information. Default: Everyone.

`ssmp.inventory.invinfo` — Allows viewing inventory statistics. Default: Everyone.

`ssmp.inventory.armor` — Allows viewing equipped armour. Default: Everyone.

## Team Permissions

All team permissions individually default to everyone.

`ssmp.team.use` — Allows using team commands.

`ssmp.team.create` — Allows creating teams.

`ssmp.team.disband` — Allows disbanding teams.

`ssmp.team.list` — Allows listing teams.

`ssmp.team.info` — Allows viewing team information.

`ssmp.team.invite` — Allows inviting players to teams.

`ssmp.team.accept` — Allows accepting team invitations.

`ssmp.team.deny` — Allows declining team invitations.

`ssmp.team.leave` — Allows leaving teams.

`ssmp.team.kick` — Allows removing team members.

`ssmp.team.promote` — Allows promoting team members.

`ssmp.team.demote` — Allows demoting team members.

`ssmp.team.transfer` — Allows transferring team ownership.

`ssmp.team.rename` — Allows renaming teams.

`ssmp.team.chat` — Allows using team chat.

`ssmp.team.ally` — Allows creating team alliances.

`ssmp.team.unally` — Allows removing team alliances.

## Fun Command Permissions

All cosmetic and fun command permissions default to operators.

`ssmp.fun.flames`

`ssmp.fun.smoke`

`ssmp.fun.sparkle`

`ssmp.fun.lightningfx`

`ssmp.fun.explosionfx`

`ssmp.fun.lavafx`

`ssmp.fun.soulfire`

`ssmp.fun.totemfx`

`ssmp.fun.portal`

`ssmp.fun.enderfx`

`ssmp.fun.scare`

`ssmp.fun.creeper`

`ssmp.fun.ghast`

`ssmp.fun.burp`

`ssmp.fun.laugh`

`ssmp.fun.yeet`

`ssmp.fun.spin`

`ssmp.fun.confuse`

`ssmp.fun.vanishfx`

`ssmp.fun.jumpscare`

`ssmp.fun.meteor`

`ssmp.fun.rainbow`

`ssmp.fun.fireworks`

`ssmp.fun.disco`

`ssmp.fun.earthquake`

`ssmp.fun.thunderstorm`

`ssmp.fun.confetti`

`ssmp.fun.party`

`ssmp.fun.celebrate`

`ssmp.fun.firecircle`

`ssmp.fun.lavashower`

`ssmp.fun.soulstorm`

Each permission grants access to its matching cosmetic command.

## Administrator Permission Group

`ssmp.moderation.admin`

This is the main administrator permission group.

It grants a large collection of permissions, including:

- Moderation commands and notifications.
- Random Teleport.
- Rank management.
- Permission management.
- Economy management.
- Shop access.
- Ender Chest access.
- Auction House access.
- Order permissions.
- Kit management.
- Crate management.
- Nickname management.
- Home management.
- Warp management.

The group also grants the individual child permissions declared under it in `paper-plugin.yml`.

You can assign individual permissions or grant the administrator group through your permissions manager.

# PLACEHOLDERS

SSMP supports PlaceholderAPI integration.

**Important:** These placeholders require PlaceholderAPI. Not every placeholder is necessarily registered by default in every SSMP configuration or module setup.

Placeholders are useful for scoreboards, tab lists, chat formats, holograms and other plugins that support PlaceholderAPI.

Replace the example values with the appropriate player or identifier where necessary.

## Default Player Placeholders

`%ssmp_player_name%`

Returns the player's Minecraft username.

`%ssmp_player_displayname%`

Returns the player's display name.

`%ssmp_player_uuid%`

Returns the player's UUID.

`%ssmp_player_health%`

Returns the player's formatted health.

`%ssmp_player_max_health%`

Returns the player's formatted maximum health.

`%ssmp_player_food%`

Returns the player's food level.

`%ssmp_player_level%`

Returns the player's Minecraft level.

`%ssmp_player_exp%`

Returns the player's experience.

`%ssmp_player_world%`

Returns the world the player is currently standing in.

`%ssmp_player_x%`

Returns the player's X coordinate.

`%ssmp_player_y%`

Returns the player's Y coordinate.

`%ssmp_player_z%`

Returns the player's Z coordinate.

`%ssmp_player_gamemode%`

Returns the player's gamemode.

`%ssmp_player_ping%`

Returns the player's ping.

`%ssmp_player_online%`

Returns the total number of players online.

## Rank Placeholders

`%ssmp_rank%`

Returns the player's rank ID.

`%ssmp_rank_name%`

Returns the player's rank display name.

`%ssmp_rank_prefix%`

Returns the player's rank prefix.

`%ssmp_rank_suffix%`

Returns the player's rank suffix.

`%ssmp_rank_inherits%`

Returns the permissions inherited by the player's rank.

`%ssmp_player_rank_color%`

Returns the player's rank colour.

`%ssmp_player_has_permission_<permission>%`

Checks whether the player has a specified permission.

Replace `<permission>` with the permission node you want to check.

`%ssmp_player_is_op%`

Returns whether the player is an operator.

## Economy Placeholders

`%ssmp_balance%`

Returns the player's balance with the money symbol.

`%ssmp_balance_formatted%`

Returns the player's formatted balance, including separators and the money symbol.

`%ssmp_balance_raw%`

Returns the player's raw balance without formatting.

`%ssmp_money_symbol%`

Returns the configured money symbol.

`%ssmp_baltop_position%`

Returns the player's position in the balance leaderboard.

`%ssmp_baltop_balance%`

Returns the balance of the relevant leaderboard player.

## Contract Placeholders

`%ssmp_contracts_active%`

Returns the number of active contracts.

`%ssmp_contracts_completed%`

Returns the total number of completed contracts.

`%ssmp_contracts_total%`

Returns the total number of contracts.

The following placeholders require a contract ID.

Replace `<id>` with the contract's ID.

`%ssmp_contract_<id>_name%`

Returns the contract display name.

`%ssmp_contract_<id>_description%`

Returns the contract description.

`%ssmp_contract_<id>_accepted%`

Returns whether the contract has been accepted.

`%ssmp_contract_<id>_completed%`

Returns whether the contract has been completed.

`%ssmp_contract_<id>_tasks_total%`

Returns the total number of contract tasks.

`%ssmp_contract_<id>_tasks_completed%`

Returns the number of completed tasks.

`%ssmp_contract_<id>_progress%`

Returns contract progress as a percentage.

`%ssmp_contract_<id>_reward_money%`

Returns the contract's money reward.

`%ssmp_contract_<id>_reward_xp%`

Returns the contract's XP reward.

`%ssmp_contract_<id>_reward_levels%`

Returns the contract's level reward.

## Bounty Placeholders

`%ssmp_bounty%`

Returns the player's total bounty.

`%ssmp_bounty_claimed_total%`

Returns the total bounty money claimed by the player.

`%ssmp_bounty_claimed_count%`

Returns the number of bounties claimed by the player.

`%ssmp_bounty_<player>_amount%`

Returns the bounty amount associated with the specified player.

Replace `<player>` with the relevant player's name.

## Level Placeholders

`%ssmp_level%`

Returns the player's level.

`%ssmp_level_xp%`

Returns the XP of the player's current level.

`%ssmp_level_required%`

Returns the XP required to level up.

`%ssmp_level_remaining%`

Returns the remaining XP required to level up.

`%ssmp_level_progress%`

Returns the player's level progress.

`%ssmp_level_progress_bar%`

Returns a visual progress bar.

`%ssmp_level_next%`

Returns the next level.

`%ssmp_level_total_xp%`

Returns the player's total level XP.

## Home Placeholders

`%ssmp_homes_count%`

Returns the total number of homes the player has.

`%ssmp_homes_max%`

Returns the maximum number of homes available to the player.

`%ssmp_homes_remaining%`

Returns how many additional homes the player can set.

The following placeholders require a home name.

Replace `<name>` with the relevant home name.

`%ssmp_home_<name>_world%`

Returns the world's name for that home.

`%ssmp_home_<name>_x%`

Returns the home's X coordinate.

`%ssmp_home_<name>_y%`

Returns the home's Y coordinate.

`%ssmp_home_<name>_z%`

Returns the home's Z coordinate.

## Random Teleport Placeholders

`%ssmp_rtp_cooldown%`

Returns the player's Random Teleport cooldown.

`%ssmp_rtp_available%`

Returns whether Random Teleport is available.

`%ssmp_rtp_cooldown_formatted%`

Returns the formatted Random Teleport cooldown.

## Nickname Placeholders

`%ssmp_nickname%`

Returns the player's nickname.

`%ssmp_nickname_color%`

Returns the player's nickname colour.

## Auction House Placeholders

`%ssmp_auction_listings%`

Returns the total number of listings belonging to the player.

`%ssmp_auction_sales%`

Returns the player's total sales.

`%ssmp_auction_active%`

Returns the player's currently active listings.

`%ssmp_auction_top_price%`

Returns the top price associated with the player's Auction House statistics.

# TROUBLESHOOTING

## A command isn't working

Check whether you have the required permission.

Some commands are restricted to operators by default, while others are available to everyone.

Also check the command syntax. For example:

`/sethome <name>`

The angle-bracketed part is a value you need to replace, not something you should type literally.

## A placeholder isn't working

Make sure PlaceholderAPI is installed and available to SSMP.

Check the placeholder spelling carefully. Placeholder names are case-sensitive in some integrations.

Also remember that some placeholders depend on their corresponding SSMP feature or module being available.

## An integration isn't working

SSMP declares Vault and PlaceholderAPI as optional dependencies.

If you want to use their integrations, make sure the corresponding plugin is installed and functioning.

## Still need help?

Use `/support` to return to this guide.

For a specific topic, use:

`/support <name>`

For a specific section, use:

`/support <name> <subname>`

Thanks for using **SiddysSimplePlugin**!

Have fun building your server.