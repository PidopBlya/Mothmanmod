# Mothman Horror Mod

**Release line:** 3.0.0  
**Minecraft:** Java Edition 1.20.1  
**Supported loaders:** Forge 47.3.0+ and Fabric Loader 0.15.11+

The mod is split into shared gameplay code and loader-specific entry points:

- `common/` — entities, AI, config, anger system, voice hooks and shared resources.
- `forge/` — Forge entry point, client integration and Forge voice integration.
- `fabric/` — Fabric entry point, client integration and mixins.

The shared source and animation are stored in small encoded chunks under `multiloader/source/` and `multiloader/animation/`. The GitHub Actions workflow reconstructs them, restores the existing binary assets in `src/main/resources/` (textures, sounds and structure templates), and builds both loader variants.

## Downloads

When the build finishes successfully, both mod JARs and a source bundle are attached to the [GitHub Release](https://github.com/PidopBlya/Mothmanmod/releases):

- **Forge:** `mothman-forge-1.20.1-3.0.0.jar`
- **Fabric:** `mothman-fabric-1.20.1-3.0.0.jar`

Fabric also needs Fabric API `0.92.2+1.20.1`. GeckoLib is bundled with both builds. Simple Voice Chat is optional and is only needed for the voice-chat feature.

## Build locally

The automated workflow uses Java 17 and Gradle 8.12.1. It reconstructs the source tree from the chunk files, then runs `gradle build` separately in `forge/` and `fabric/`.

The original root `src/` tree is retained to preserve the mod's existing binary assets and legacy Forge source history. The multiloader source is built independently from the reconstructed `common/`, `forge/` and `fabric/` directories.
