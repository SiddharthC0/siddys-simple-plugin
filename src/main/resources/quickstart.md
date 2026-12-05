# SIDDY'S SIMPLE PLUGIN: IMPROVED
## Quick Start Guide
**Version:** 6.x
**Note:** To read a better version of this file, navigate to the server directory, then go to plugins and then go to SiddysSimplePlugin. The quickStartGuide.pdf is a better place to read!
**Documentation type:** Server owners and third-party documentation

-----
## Introduction
Thank you for choosing **Siddy's Simple Plugin: Improved (SSMP)**! This
quick start guide introduces the basic configuration, debugging
features, modules, Control Panel and other utilities available in SSMP.
This guide covers:
1.  Debugging features
2.  Module management
3.  Paper Dialog API-based modules
4.  Control Panel
5.  Warnings and errors
6.  Player configuration GUI and other features
7.  Trusted download sources and support

## Debugging Features
SSMP includes debugging and automatic failure-handling features designed
to identify module failures. The plugin is built around a modular
structure and includes several failsafe mechanisms.
If one or more modules fail to load, SSMP will:
-   Print the relevant **exception message** in the server console.
-   Disable the module that failed.
-   Prevent related modules from loading when their required
    dependencies are unavailable.

Debugging is straightforward: you only need access to the **server
console**. During startup, SSMP prints debugging information **only when
something goes wrong**.

## Modules
SSMP ships with multiple modules, each serving a specific purpose.
Modules can be individually enabled or disabled. Disabling a module may
also prevent other modules that depend on it from loading.
Most aspects of the plugin are configurable, although certain core
features are not.

### Economy-Based Modules
These modules depend on the **Economy** module and explicitly require it
to be enabled. Although they rely on the Economy module, their configuration is not
necessarily limited to the Economy configuration file. Most of these
modules have their own `config.yml`.
The economy-dependent modules are:
-   Auction House
-   Shop
-   Bounties
-   Player Information
-   Contracts

**IMPORTANT:** These modules will refuse to load if the Economy module
itself is disabled or unavailable.

### Moderation, Chat and Support-Based Modules
These modules provide moderation, chat filtering, chat formatting and
support for external dependencies.
They include:
-   Chat Formatting
-   Placeholders
-   Moderation Filtering
-   Moderation Database
-   Moderation System
-   External Support (PlaceholderAPI only)
-   Ranks (partially)

These modules contribute to different aspects of the server's chat and
moderation systems. Configuration is relatively straightforward. The
**Ranks** module is the primary one in this group that requires
additional setup.

### Core Modules
SSMP also includes core features that cannot be individually disabled.
These include:
-   Update checking
-   Support features
-   Menu system
-   Vault integration
-   PlaceholderAPI support

These features are considered part of SSMP's core functionality.
## Paper Dialog API-Based Modules
SSMP includes modules and screens built around the **Paper Dialog API**,
introduced in Paper versions 1.21 and later.
These screens are not completely customizable. Their buttons and button
names are part of the core interface and are kept consistent with
stability in mind. Errors in these critical screens could affect the
plugin's operation, so their core controls are not freely configurable.

## Control Panel
SSMP includes a web-based **Control Panel** that allows server owners to
manage their server and configure supported plugin settings through a
browser. This is useful when you do not have direct access to the
plugin's configuration files.

### Accessing the Control Panel
The default port is **8765**.
Open a browser and navigate to:`http://your-server-address:8765`
For example:`http://exampleserver.domain:8765`
If you use a third-party hosting provider, you may need to request an
additional port from your host. Once the port has been assigned, configure the `port` value inside:
`SiddysSimplePlugin/cpanel/panel.ssmpManifest`

### Authentication
Accessing the Control Panel requires authentication.
During the first startup with SSMP, the generated password will be
printed in the server console. 
**IMPORTANT:** The password will not be printed again after its initial
generation. Save it somewhere safe.

## Warnings and Errors
SSMP uses different warning and error categories to communicate problems
and make troubleshooting easier.

### Exception / RuntimeException
These errors are printed in the server console when a module fails to
load because of an exception. They generally indicate an unexpected issue during initialization or
execution. Check the exception message in the console to identify the
source of the problem.

### Invalid Usage
These messages can appear in both the server console and in-game,
depending on who executed the command.

They indicate that a command was used incorrectly. The message generally
provides the correct command usage.

### Fatal Failure

Fatal failures are handled by SSMP's protective mechanisms. These
mechanisms are intended to protect plugin files from damage in
situations where a critical failure occurs.

If you encounter a fatal failure, inspect the server console and
preserve the relevant logs before attempting further changes.

## Player Configuration GUI and Other Features

SSMP includes features that allow server owners and players to improve
the user experience.

When using the Escape menu, you may see a **Siddy's Simple Plugin**
button. Selecting it opens the Player Information screen. The menu
system provides an alternative way to access this screen.

Other features include:

-   Player shop
-   Animated scoreboard
-   Animated tablist
-   Player Information and configuration options

The available features depend on the modules enabled on the server.

SSMP also includes documentation and support information for its
commands and other features. You can find documentation inside the
plugin itself. A Markdown guide is also provided in the plugin folder,
alongside the PDF guide.

## Trusted Download Sources and Support

Please download SSMP only from trusted sources. The project's listed
distribution platforms are:

-   Modrinth
-   CurseForge
-   SpigotMC
-   GitHub
-   Hangar
-   BuiltByBit

The PDF guide warns users against unofficial mirrors and suspicious
websites. Copies hosted elsewhere may be unsafe or modified.
**SSMP and the author's plugins are free.** If someone asks you to pay
for a copy, treat it as a scam and do not purchase it.
The PDF specifically identifies 9Minecraft as an example of an untrusted
source. The supported distribution sites may change over time, so check
the project's official pages for the current list.

### Discord Support
For support and community updates, join the Discord server:
[SSMP Discord](https://discord.gg/ZMzrxAUxRb)

-----

Thank you for choosing **Siddy's Simple Plugin: Improved**!
Developed by **Siddyye** with **LOVE**.\
Licensed under the **MIT License**.\
Source code:
[GitHub](https://github.com/SiddharthC0/siddys-simple-plugin)