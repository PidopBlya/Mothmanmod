package com.mothman;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Настройки: файл config/mothman.properties (одинаковый для Forge и Fabric). */
public final class Config {
    public static int radiusMin = 20, radiusMax = 48, quietDays = 1, huntFromDay = 5;
    public static int delayMin = 60, delayMax = 150, rageSeconds = 150, voiceThresholdDb = -22;
    public static int voiceTalkDb = -38, sneakSightRange = 7;
    public static int huntMinSeconds = 60, huntMaxSeconds = 240;

    public static void load(Path dir) {
        Path file = dir.resolve("mothman.properties");
        Properties p = new Properties();
        try {
            if (Files.exists(file)) try (Reader in = Files.newBufferedReader(file)) {
                p.load(in);
            }
            p.remove("delayMinSeconds");
            p.remove("delayMaxSeconds");
            radiusMin = read(p, "spawnRadiusMin", radiusMin, 8, 64);
            radiusMax = read(p, "spawnRadiusMax", radiusMax, 12, 80);
            quietDays = read(p, "quietDays", quietDays, 0, 100);
            huntFromDay = read(p, "huntFromDay", huntFromDay, 1, 100);
            delayMin = read(p, "appearMinSeconds", delayMin, 20, 3600);
            delayMax = read(p, "appearMaxSeconds", delayMax, 30, 7200);
            rageSeconds = read(p, "rageSeconds", rageSeconds, 20, 1200);
            voiceThresholdDb = read(p, "voiceScreamThresholdDb", voiceThresholdDb, -60, 0);
            voiceTalkDb = read(p, "voiceTalkThresholdDb", voiceTalkDb, -60, 0);
            sneakSightRange = read(p, "sneakSightRange", sneakSightRange, 3, 32);
            huntMinSeconds = read(p, "huntMinSeconds", huntMinSeconds, 20, 1200);
            huntMaxSeconds = read(p, "huntMaxSeconds", huntMaxSeconds, 20, 1800);
            Files.createDirectories(dir);
            try (Writer out = Files.newBufferedWriter(file)) {
                p.store(out, "Mothman Horror");
            }
        } catch (IOException e) {
            System.err.println("[mothman] config: " + e);
        }
    }

    private static int read(Properties p, String key, int fallback, int min, int max) {
        int value = fallback;
        try {
            value = Integer.parseInt(p.getProperty(key, Integer.toString(fallback)).trim());
        } catch (NumberFormatException ignored) {
        }
        value = Math.max(min, Math.min(max, value));
        p.setProperty(key, Integer.toString(value));
        return value;
    }
}
