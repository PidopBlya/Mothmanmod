package com.mothman;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.ArrayList;
import java.util.List;

/**
 * Где живёт игрок: точка возрождения у кровати и места, где он часто сидит внутри построек
 * (стекло, двери, кровати, доски, булыжник). Хранится вместе с игроком и переживает смерть.
 */
@Mod.EventBusSubscriber(modid = MothmanMod.ID)
public class Home {
    /** сколько замеров (раз в 5 секунд) нужно, чтобы считать место домом: 2 минуты */
    private static final int KNOWN = 24;
    private static final String KEY = "mothmanHomes";

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        if (p.tickCount % 100 != 0 || p.isSpectator() || p.level().dimension() != Level.OVERWORLD) return;
        BlockPos pos = p.blockPosition();
        if (!p.level().canSeeSky(pos.above()) && looksLikeHouse(p.level(), pos)) remember(p, pos);
    }

    static boolean looksLikeHouse(Level level, BlockPos centre) {
        int walls = 0, comfort = 0;
        for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-5, -1, -5), centre.offset(5, 3, 5))) {
            BlockState s = level.getBlockState(pos);
            if (s.is(Tags.Blocks.GLASS) || s.is(Tags.Blocks.GLASS_PANES) || s.is(BlockTags.DOORS) || s.is(BlockTags.BEDS)) comfort++;
            else if (s.is(BlockTags.PLANKS) || s.is(BlockTags.LOGS) || s.is(BlockTags.WOODEN_STAIRS) || s.is(BlockTags.WOODEN_SLABS)
                    || s.is(BlockTags.STONE_BRICKS) || s.is(Blocks.COBBLESTONE) || s.is(Blocks.BRICKS)) walls++;
        }
        return walls >= 16 && comfort >= 1;
    }

    private static ListTag list(Player p) {
        return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getList(KEY, Tag.TAG_COMPOUND);
    }

    static void remember(Player p, BlockPos pos) {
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
        CompoundTag keep = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        keep.put(KEY, homes);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, keep);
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
