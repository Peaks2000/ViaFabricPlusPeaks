
## ViaFabricPlusPeaks is a poweful, stable, frequently updated and easy to use fork of ViaFabricPlus with the ability to join Xbox Friends, LAN worlds, Bedrock Realms and  Bedrock Servers with no hastle and a host of other changes such as working inventory compared to the base bedrock addon.
While it is built for good bedrock compatibility, it also has many other changes over ViaFabricPlus which you should check out beyond bedrock!

tested on all major bedrock servers.

Warning: ViaFabricPlusPeaks is not made for Geyser, whilst Geyser works (quite well) issues may arise as I am focused on bedrock native servers and Gesyer handles things a little different if you report bugs, they will be fixed unless they are related to hacking and have no benift to standard players (if fixing the hack improves the experience for non hacking users I will do the fix).


## The Idea, the comfort and familiarity of your Java Edition client on nearly every version of Minecraft with exact same functionality, all your mod,shaders,resoucepacks and the same look and feel but on a different version of Minecraft behind the scenes
no 2 mod nonsense here, works the exact same functionality as just 1 mod


ViaFabricPlusPeaks includes Bedrock support. If official ViaFabricPlus or its Bedrock addon is also installed, Fabric loads ViaFabricPlusPeaks in its place and leaves the other JARs on disk.

# What changed from ViaFabricPlus
    -In￼
KarimMoniem [VICE], ￼Server Tag: VICEVICE — 16:16 server lists added a menu for LAN worlds and XBOX friends
    -Adds a join anyway button to bypass Mojang Blacklisted servers
    -Fixed bedrock crafting
    -Fixed creative menu
    -locator bar
    -Privacy mode hides the Java client brand, mod list and channel announcements. Servers may still recognize client behavior. Turn it off for servers that require mod negotiation.
    -Patches bugs from upstream in regards to Realms support
    -Support for bedrock addons and some custom server elements.
    -Supports bedrock skins and even their oddities such as animations in a lightweight manner without messing with Java edition's rendering
    -Fixed many many inventory bugs
    -Fixed bedrock entities
    -Working offhand in bedrock servers
    -Resource pack translation
    -when playing with bedrock players they can see your skin
    -you can also see bedrock players skins including animated ones.
    -revert to classic ViaFabricPlus (version4) UI
    -tons of movement bugs fixed in bedrock
    -Fixed a bug in ViaFabricPlus forcing a relogin for classicube every time you restart your game thanks to shunnoni 
    -Added Version detection to Betacraft thanks to shunnoni
    -Added ClassiCube Search bar and ability to join hidden servers thanks to shunnoni (again)
    -overall incredibly playable Bedrock support 
    -Support for more alpha versions of Minecraft e.g a1.0.14
    
(this list is not updated anymore.)
All these patches also apply to Servers aswell!

# How to Join a LAN world!
install the mod from releases then launch Minecraft click on "ViaFabricPlus" then in the bottom left you should see "Server Lists" click it then Click "Bedrock friends & LAN" then the LAN worlds should show up

# How to Join a Bedrock Friends' worlds!
install the mod from releases then launch Minecraft click on "ViaFabricPlus" then in the top right you should see settings scroll down and click Add bedrock account sign in with your Mircrosoft account then back out into the main ViaFabricPlus menu  you should see "Server Lists" click it then Click "Bedrock friends & LAN" then the Bedrock Friends' worlds should show up

# Playing SinglePlayer Bedrock worlds with Addons

ViaFabricPlusPeaks supports SinglePlayer Bedrock worlds through an addon called BedrockWorlds, mainly designed to play with your Marketplace addons check it out here https://github.com/Peaks2000/BedrockWorlds !

<!--suppress HtmlDeprecatedAttribute -->
<div align="center">
  <img src="src/main/resources/assets/viafabricplus/icon.png" width="150" alt="ViaFabricPlusPeaks logo">
  <h1>ViaFabricPlusPeaks</h1>
    (these figures of socials are not accurate at all I am going to change soon)
  <a href="https://fabricmc.net"><img src="https://img.shields.io/badge/Mod%20Loader-Fabric-lightyellow?logo=fabric" alt="Mod Loader: Fabric"></a>
  <img src="https://img.shields.io/badge/Environment-Client-purple" alt="Environment: Client">
  <a href="https://discord.gg/9caMssM2BK"><img src="https://img.shields.io/discord/316206679014244363?color=0098DB&label=Discord&logo=discord&logoColor=0098DB" alt="Discord"></a><br/>
  <a href="https://modrinth.com/mod/viafabricpluspeaks"><img src="https://img.shields.io/badge/dynamic/json?color=158000&label=downloads&prefix=+%20&query=downloads&url=https://api.modrinth.com/v2/project/rIC2XJV4&logo=modrinth" alt="Modrinth Downloads"></a>
  <a href="https://curseforge.com/minecraft/mc-mods/viafabricpluspeaks"><img src="https://cf.way2muchnoise.eu/full_830604_downloads.svg" alt="CurseForge Downloads"></a>
  <a href="https://github.com/Peaks2000/ViaFabricPlusPeaks/actions/workflows/build.yml"><img src="https://github.com/Peaks2000/ViaFabricPlusPeaks/actions/workflows/build.yml/badge.svg" alt="Build Status"></a>

  <p><strong>Minecraft Fabric mod that allows you to join <em>every</em> Minecraft server version (Classic, Alpha, Beta, Release, April Fools, Bedrock)</strong></p>
</div>



Bedrock networking changes quickly. When reporting a connection problem, include the Bedrock host version, whether it is LAN or an Xbox friend, and the first relevant error from `latest.log`—but remove account tokens, XUIDs, public addresses, and session identifiers.

**ViaFabricPlus** is a Minecraft mod for [Fabric](https://fabricmc.net/) that builds on
the [ViaVersion plugin](https://github.com/ViaVersion/ViaVersion).
It lets you connect to servers from almost every Minecraft version while fixing issues that the original project
couldn't.

These fixes make older servers feel much closer to how they originally played, with improvements to movement, block and
entity interactions, graphics, and more. In short, it recreates the classic Minecraft experience on today's client.

## Important to know

- Works **only with the newest Minecraft client version**
- Runs **only on [Fabric](https://fabricmc.net/)**. (There won't be a Forge or NeoForge version)
- **Clientside only** – it does not run on Multiplayer servers
- **No cross-version resource packs** – resource packs from older versions are not supported
- If you want to play using **older Minecraft clients**, you should use the
  original [ViaFabric](https://viaversion.com/fabric) instead.
  For a detailed comparison between the two projects, check out
  the [ViaFabric vs ViaFabricPlus section](https://github.com/ViaVersion/ViaFabric?tab=readme-ov-file#differences-with-viafabricplus).

## How to use

- [Step-by-step installation and usage guide](docs/USAGE.md)
- Found a Bedrock fork bug? Please report it on the [fork issue tracker](https://github.com/Peaks2000/ViaFabricPlusBedrock/issues)
- Got questions? Join the [ViaFabricPlusPeaks Discord](https://discord.gg/9caMssM2BK)


## Auto updates
Very useful since Bedrock and Java versions changes so fast and ViaFabricPlusPeaks needs to update to maintain a stable bedrock experience 
Use PeaksManager  
https://github.com/peaks2000/peaksmanager/releases

### Supported Client versions

| **Version**                    | **Feature Updates** | **Bug Fixes** |
|--------------------------------|---------------------|---------------|
| Minecraft 26.4.1               | Yes (beta)          | Yes           |
| Minecraft 26.3                 | No                  | Yes           |
| Minecraft 26.2                 | No                  | Yes           |
| Minecraft 26.1.x *(and older)* | No                  | No            |

### Supported Server versions

- Release (1.0.0–26.4.1*)
- Beta (b1.0 – b1.8.1)
- Alpha (a1.0.13 – a1.2.6)
- Classic (c0.0.15 – c0.30 including [CPE](https://wiki.vg/Classic_Protocol_Extension))
- April Fools (3D Shareware, 20w14infinite, 25w14craftmine)
- Combat Snapshots (Combat Test 8c)
- Bedrock Edition 26.70 (https://github.com/RaphiMC/ViaBedrock#features)

*[Support for new Mojang releases is usually added within a few days](https://github.com/ViaVersion/ViaVersion#snapshot-support)

## For Developers & Contributors

- [Contribution guide & dev setup](CONTRIBUTING.md)
- [API docs & integration examples](docs/DEVELOPER_API.md)


## useless remarks
the old claude folder and agents.md are from upstream, put your pichforks down.
AI pull requests are allowed, as long as you are not "vibe coding" and actually help the model and the code is high quality.
16/12/26 - I am really proud of 6.8.2m its great!
LAN World's anticheats bother me, we are starting to nail them, standard servers are so perfect!
17/12/26 - 6.9.1 is a lot better for lan world anticheats!
1/1/27 - First commit of 2027 (of course it is in the readme)

## Prefer a proxy?
https://github.com/Peaks2000/ViaProxyPeaks

## Credits

Inventory concepts adapted from [Exterminate5573/ViaBedrock PR #3](https://github.com/Exterminate5573/ViaBedrock/pull/3) 

shunnoni for the logo!

RapiMC for original ViaBedrock https://github.com/ViaVersionAddons/ViaBedrock

Florian and the ViaVersion team for the original ViaFabricPlus https://github.com/viaversion/viafabricplus

Fork-specific provenance and redistributed notices are documented in
[`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md).

## Disclaimer

We cannot guarantee this mod will be allowed on every server.
Some servers may treat it as suspicious and flag it with anti-cheat plugins.
**Use responsibly and at your own risk!**
