# Mothman Horror Mod

**Release:** 1.0.0  
**Minecraft:** Java Edition 1.20.1  
**Loaders:** Forge 47.3.0+ and Fabric Loader 0.15.11+

This repository builds two separate mod JARs from one shared codebase.

## Downloads

Get ready-to-install builds from [GitHub Releases](https://github.com/PidopBlya/Mothmanmod/releases):

- **Forge:** `mothman-forge-1.20.1-1.0.0.jar`
- **Fabric:** `mothman-fabric-1.20.1-1.0.0.jar`

Fabric additionally requires Fabric API `0.92.2+1.20.1`. GeckoLib is bundled. Simple Voice Chat is optional and is only needed for voice-chat integration.

## Gameplay

- **Stealth:** crouch and stay quiet at a distance, and Mothman loses track of you.
- **Voice:** with Simple Voice Chat, shouting draws its attack.
- **Hunt length:** depends on hidden anger, from about 1 minute when calm to 4 minutes at full rage.
- **Grab:** after dropping you it keeps hunting. There is no slow falling, so mind the height.

- **Days:** counted by the mod itself, so `/time set` no longer resets them. It shows up on its own from day 2.

## Project layout

- `common/` — shared code and game assets.
- `forge/`, `fabric/` — loader-specific code and Gradle projects.
- `tools/` — generators for sounds, animations and structures.

## Build locally

Requirements: Java 17 and Gradle 8.12.1.

```bash
gradle -p forge build
gradle -p fabric build
```

## Releases

A successful CI run publishes both loader JARs and a source archive to the [latest GitHub Release](https://github.com/PidopBlya/Mothmanmod/releases).
