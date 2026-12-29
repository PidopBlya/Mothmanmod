package com.mothman;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Шкала злости 0..100. Полная шкала = состояние hunting_raged. */
public final class Anger {
    public static boolean raged(Level level) {
        if (level.getServer() == null) return false;
        return Data.get(level.getServer()).rageUntil > level.getServer().overworld().getGameTime();
    }

    /** Длина охоты: от huntMinSeconds при спокойствии до huntMaxSeconds при полной злости. */
    static int huntTicks(Level level) {
        float anger = level.getServer() == null ? 0 : raged(level) ? 100 : Data.get(level.getServer()).anger;
        int max = Math.max(Config.huntMinSeconds, Config.huntMaxSeconds);
        return Math.round((Config.huntMinSeconds + (max - Config.huntMinSeconds) * anger / 100F) * 20);
    }

    static int value(MinecraftServer server) {
        return Math.round(Data.get(server).anger);
    }

    static void add(MinecraftServer server, float amount) {
        Data d = Data.get(server);
        ServerLevel world = server.overworld();
        if (d.rageUntil > world.getGameTime()) return;
        d.anger = Math.max(0, Math.min(100, d.anger + amount));
        if (d.anger >= 100) {
            d.rageUntil = world.getGameTime() + Config.rageSeconds * 20L;
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                p.displayClientMessage(Component.translatable("message.mothman.raged"), true);
                p.playNotifySound(MothmanMod.SOUND.get("screech"), SoundSource.HOSTILE, 2F, 0.6F);
                Director.hurry(p);
            }
        }
        d.setDirty();
    }

    static void calm(MinecraftServer server) {
        Data d = Data.get(server);
        d.anger = 0;
        d.rageUntil = 0;
        d.setDirty();
    }

    static void tick(MinecraftServer server) {
        if (server.getTickCount() % 10 != 0) return;
        Data d = Data.get(server);
        long now = server.overworld().getGameTime();
        if (d.rageUntil > 0) {
            if (now >= d.rageUntil) {
                d.rageUntil = 0;
                d.anger = 30;
                d.setDirty();
            }
        } else if (d.anger > 0) {
            d.anger = Math.max(0, d.anger - 0.2F);               // полностью остывает примерно за 4 минуты
            d.setDirty();
        }
    }

    /** Игрок сломал блок: постройки мода злят сильно, обычные стены - только если существо рядом. */
    static void broke(ServerPlayer p, BlockPos pos, BlockState state) {
        if (p.isCreative()) return;
        Noise.make(p, 20, 40, false);                       // ломаемый блок слышно даже на корточках
        ServerLevel level = p.serverLevel();
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (var structure : level.structureManager().getAllStructuresAt(pos).keySet()) {
            var key = registry.getKey(structure);
            if (key != null && key.getNamespace().equals(MothmanMod.ID)
                    && level.structureManager().getStructureWithPieceAt(pos, structure).isValid()) {
                add(p.server, 6);
                return;
            }
        }
        boolean building = state.is(BlockTags.PLANKS) || state.is(BlockTags.DOORS) || state.is(BlockTags.STONE_BRICKS)
                || state.is(BlockTags.WOODEN_STAIRS) || state.is(Blocks.BRICKS) || Places.glass(state);
        if (building && !level.getEntitiesOfClass(BaseMothman.class, new AABB(pos).inflate(48)).isEmpty()) add(p.server, 2);
    }

    /** Обычный разговор в Simple Voice Chat: выдаёт место тем, кто неподалёку, но не злит. */
    static void talk(ServerPlayer p) {
        if (!p.isAlive() || p.isCreative() || p.isSpectator()) return;
        Noise.make(p, 20, 60, false);
    }

    /** Громкий голос или крик: злит и натравливает. Вызывать только из серверного потока. */
    static void shout(ServerPlayer p) {
        if (!p.isAlive() || p.isCreative() || p.isSpectator()) return;
        Noise.make(p, 64, 160, true);
        var near = p.serverLevel().getEntitiesOfClass(BaseMothman.class, p.getBoundingBox().inflate(64));
        add(p.server, near.isEmpty() ? 2.5F : 6F);
        near.forEach(m -> m.hear(p));
    }
}
