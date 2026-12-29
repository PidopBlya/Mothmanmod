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
- **Hunt:** 30 seconds, 60 when enraged. It breaks wooden doors, and glass only when enraged.
- **Enraged:** mutated model with tentacles and a separate limb-tearing kill.
- **Grab:** hit it once while it eats you for a 50% chance to escape.
- **Water:** jump in and it screams, flies off and despawns.
- **Stalking:** it only stares and vanishes.
- **Spawns:** every 4–7 minutes from day 2. Days are counted by the mod, so `/time set` does not reset them.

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
