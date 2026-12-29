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

## Project layout

- `multiloader/source/` — chunked archive of the shared, Forge and Fabric source projects.
- `multiloader/animation/` — chunked archive containing the Mothman animation resource.
- `src/main/resources/` — binary game assets retained in the repository (textures, sounds, structure templates and metadata).
- `.github/workflows/build-multiloader.yml` — the canonical CI build for both loaders.

The old Forge-only Java sources and root-level Gradle project have been retired. The old binary assets under `src/main/resources/` remain because the CI workflow restores them into the shared resources before building.

## Build locally

Requirements: Java 17 and Gradle 8.12.1.

### Linux / macOS (bash)

```bash
mkdir -p multiloader-build
cat multiloader/source/mothman-src-*.b64 | base64 --decode | xz -dc | tar -xf - -C multiloader-build
cat multiloader/animation/mothman-animation-*.b64 | base64 --decode | xz -dc | tar -xf - -C multiloader-build
mkdir -p multiloader-build/common/src/main/resources
cp -a src/main/resources/. multiloader-build/common/src/main/resources/
rm -rf multiloader-build/common/src/main/resources/META-INF
gradle -p multiloader-build/forge build
gradle -p multiloader-build/fabric build
```

### Windows (PowerShell)

```powershell
New-Item -ItemType Directory -Force multiloader-build | Out-Null
Get-Content multiloader/source/mothman-src-*.b64 -Raw | Set-Content -NoNewline source.b64
certutil -decode source.b64 source.tar.xz
tar -xJf source.tar.xz -C multiloader-build
Get-Content multiloader/animation/mothman-animation-*.b64 -Raw | Set-Content -NoNewline animation.b64
certutil -decode animation.b64 animation.tar.xz
tar -xJf animation.tar.xz -C multiloader-build
New-Item -ItemType Directory -Force multiloader-build/common/src/main/resources | Out-Null
Copy-Item src/main/resources/* multiloader-build/common/src/main/resources/ -Recurse -Force
Remove-Item multiloader-build/common/src/main/resources/META-INF -Recurse -Force -ErrorAction SilentlyContinue
gradle -p multiloader-build/forge build
gradle -p multiloader-build/fabric build
```

The CI workflow performs the same reconstruction and resource restoration automatically on pushes to `main` and through **Actions → Build Mothman (Forge + Fabric) → Run workflow**.

## Releases

A successful CI run publishes both loader JARs and a source archive to the [latest GitHub Release](https://github.com/PidopBlya/Mothmanmod/releases).
