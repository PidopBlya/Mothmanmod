package com.mothman;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Сохраняется вместе с миром: шкала злости и известные дома игроков. */
final class Data extends SavedData {
    float anger;
    long rageUntil;
    CompoundTag homes = new CompoundTag();

    static Data get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(Data::load, Data::new, "mothman");
    }

    private static Data load(CompoundTag tag) {
        Data d = new Data();
        d.anger = tag.getFloat("anger");
        d.rageUntil = tag.getLong("rageUntil");
        d.homes = tag.getCompound("homes");
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putFloat("anger", anger);
        tag.putLong("rageUntil", rageUntil);
        tag.put("homes", homes);
        return tag;
    }
}
