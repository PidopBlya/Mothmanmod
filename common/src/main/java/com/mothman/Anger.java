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
            sync(server);
        }
        d.setDirty();
    }

    static void calm(MinecraftServer server) {
        Data d = Data.get(server);
        d.anger = 0;
        d.rageUntil = 0;
        d.setDirty();
        sync(server);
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
        sync(server);
    }

    private static void sync(MinecraftServer server) {
        Data d = Data.get(server);
        boolean raged = d.rageUntil > server.overworld().getGameTime();
        for (ServerPlayer p : server.getPlayerList().getPlayers())
            Platform.Holder.INSTANCE.sendAnger(p, Math.round(d.anger), raged);
    }

    /** Игрок сломал блок: постройки мода злят сильно, обычные стены - только если существо рядом. */
    static void broke(ServerPlayer p, BlockPos pos, BlockState state) {
        if (p.isCreative()) return;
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

    /** Крик в Simple Voice Chat: злит и привлекает. Вызывать только из серверного потока. */
    public static void shout(ServerPlayer p) {
        if (!p.isAlive() || p.isCreative() || p.isSpectator()) return;
        var near = p.serverLevel().getEntitiesOfClass(BaseMothman.class, p.getBoundingBox().inflate(64));
        add(p.server, near.isEmpty() ? 2.5F : 6F);
        near.forEach(m -> m.hear(p));
    }
}
