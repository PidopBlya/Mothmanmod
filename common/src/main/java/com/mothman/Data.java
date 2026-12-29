package com.mothman;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.saveddata.SavedData;

/** Сохраняется вместе с миром: шкала злости и известные дома игроков. */
final class Data extends SavedData {
    float anger;
    long rageUntil;
    CompoundTag homes = new CompoundTag();
    /** свой счётчик прожитого времени: только растёт, даже если часы мира перевели назад */
    long elapsed = -1, lastDayTime;

    static Data get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(Data::load, Data::new, "mothman");
    }

    /** Вызывается каждый тик сервера. */
    static void clock(MinecraftServer server) {
        Data d = get(server);
        ServerLevel world = server.overworld();
        long now = world.getDayTime();
        if (d.elapsed < 0) {
            // старый мир: если часы уже обнуляли, восстанавливаем дни по общему времени игры
            d.elapsed = now + Math.max(0, (world.getGameTime() - now) / 24000L) * 24000L;
        } else {
            long step = now - d.lastDayTime;
            if (!world.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT) && step == 0) step = 1;
            else if (step < -200) step = Math.floorMod(step, 24000L);     // /time set: считаем вперёд
            d.elapsed += Math.max(0, step);
        }
        d.lastDayTime = now;
        d.setDirty();
    }

    void setDay(int day) {
        elapsed = (day - 1) * 24000L + Math.floorMod(lastDayTime, 24000L);
        setDirty();
    }

    private static Data load(CompoundTag tag) {
        Data d = new Data();
        d.anger = tag.getFloat("anger");
        d.rageUntil = tag.getLong("rageUntil");
        d.homes = tag.getCompound("homes");
        if (tag.contains("elapsed")) {
            d.elapsed = tag.getLong("elapsed");
            d.lastDayTime = tag.getLong("lastDayTime");
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putFloat("anger", anger);
        tag.putLong("rageUntil", rageUntil);
        tag.put("homes", homes);
        tag.putLong("elapsed", elapsed);
        tag.putLong("lastDayTime", lastDayTime);
        return tag;
    }
}
