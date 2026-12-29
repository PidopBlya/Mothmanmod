package com.mothman;

import net.minecraft.world.entity.player.Player;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Что сейчас слышно от игрока: крик, разговор или ломаемый блок. Только серверный поток. */
final class Noise {
    record Sound(long at, long until, float radius, boolean loud) {}

    private static final Map<UUID, Sound> HEARD = new HashMap<>();

    static void make(Player p, float radius, int ticks, boolean loud) {
        long now = p.level().getGameTime();
        Sound old = of(p);
        if (old != null && old.radius() > radius) return;          // тихий звук не перебивает крик
        HEARD.put(p.getUUID(), new Sound(now, now + ticks, radius, loud));
    }

    /** Ещё не затихший звук игрока или null. */
    static Sound of(Player p) {
        Sound s = HEARD.get(p.getUUID());
        if (s == null) return null;
        long now = p.level().getGameTime();
        return now >= s.at() && now < s.until() ? s : null;
    }
}
