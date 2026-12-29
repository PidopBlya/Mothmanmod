package com.mothman;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import java.util.ArrayList;
import java.util.List;

/**
 * Где живёт игрок: точка возрождения у кровати и места, где он часто сидит внутри построек
 * (стекло, двери, кровати, доски, булыжник). Хранится вместе с игроком и переживает смерть.
 */
public class Home {
    /** сколько замеров (раз в 5 секунд) нужно, чтобы считать место домом: 2 минуты */
    private static final int KNOWN = 24;
    private static final String KEY = "mothmanHomes";

    static void tick(ServerPlayer p) {
        if (p.tickCount % 100 != 0 || p.isSpectator() || p.level().dimension() != Level.OVERWORLD) return;
        BlockPos pos = p.blockPosition();
        if (!p.level().canSeeSky(pos.above()) && looksLikeHouse(p.level(), pos)) remember(p, pos);
    }

    static boolean looksLikeHouse(Level level, BlockPos centre) {
        int walls = 0, comfort = 0;
        for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-5, -1, -5), centre.offset(5, 3, 5))) {
            BlockState s = level.getBlockState(pos);
            if (Places.glass(s) || s.is(BlockTags.DOORS) || s.is(BlockTags.BEDS)) comfort++;
            else if (s.is(BlockTags.PLANKS) || s.is(BlockTags.LOGS) || s.is(BlockTags.WOODEN_STAIRS) || s.is(BlockTags.WOODEN_SLABS)
                    || s.is(BlockTags.STONE_BRICKS) || s.is(Blocks.COBBLESTONE) || s.is(Blocks.BRICKS)) walls++;
        }
        return walls >= 16 && comfort >= 1;
    }

    private static ListTag list(ServerPlayer p) {
        return Data.get(p.server).homes.getList(p.getStringUUID(), Tag.TAG_COMPOUND);
    }

    private static void remember(ServerPlayer p, BlockPos pos) {
        ListTag homes = list(p);
        CompoundTag place = null, weakest = null;
        for (int i = 0; i < homes.size(); i++) {
            CompoundTag h = homes.getCompound(i);
            if (at(h).distSqr(pos) < 16 * 16) place = h;
            if (weakest == null || h.getInt("score") < weakest.getInt("score")) weakest = h;
        }
        if (place == null) {
            if (homes.size() >= 6) homes.remove(weakest);
            place = new CompoundTag();
            place.putInt("x", pos.getX());
            place.putInt("y", pos.getY());
            place.putInt("z", pos.getZ());
            homes.add(place);
        }
        place.putInt("score", Math.min(10000, place.getInt("score") + 1));
        Data data = Data.get(p.server);
        data.homes.put(p.getStringUUID(), homes);
        data.setDirty();
    }

    private static BlockPos at(CompoundTag h) {
        return new BlockPos(h.getInt("x"), h.getInt("y"), h.getInt("z"));
    }

    static List<BlockPos> known(ServerPlayer p) {
        List<BlockPos> found = new ArrayList<>();
        BlockPos bed = p.getRespawnPosition();
        if (bed != null && p.getRespawnDimension() == Level.OVERWORLD) found.add(bed);
        ListTag homes = list(p);
        for (int i = 0; i < homes.size(); i++)
            if (homes.getCompound(i).getInt("score") >= KNOWN) found.add(at(homes.getCompound(i)));
        return found;
    }

    static boolean near(ServerPlayer p, double range) {
        return known(p).stream().anyMatch(h -> h.distSqr(p.blockPosition()) < range * range);
    }
}
