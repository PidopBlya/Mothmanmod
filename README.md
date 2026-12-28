# Mothman Mod

**Current release:** 3.0.0  
**Minecraft:** 1.20.1  
**Loaders:** Forge and Fabric

This repository contains the Mothman horror mod. The current 3.0.0 multiloader source is stored in `multiloader/mothman-v3-source.tar.xz`; GitHub Actions unpacks it, combines it with the existing binary game assets, and builds both loader variants.

## Downloads

Once both builds pass, GitHub Actions publishes the two JAR files in the [Releases](https://github.com/PidopBlya/Mothmanmod/releases) page:

- **Forge:** `mothman-forge-1.20.1-3.0.0.jar` (Forge 47.3.0)
- **Fabric:** `mothman-fabric-1.20.1-3.0.0.jar` (Fabric Loader 0.15.11)

Fabric also requires Fabric API 0.92.2+1.20.1. GeckoLib is included in the mod builds. Simple Voice Chat is optional and is only needed for the voice-related feature.

## Build

The workflow `.github/workflows/build-multiloader.yml` builds Forge and Fabric separately with Gradle 8.12.1 and Java 17/21. You can start it from the Actions tab with **Run workflow**.

The original root `src/` tree is retained as the earlier Forge project and as the source of the existing binary resources (textures, audio and structure templates) used by the 3.0.0 shared project.
