package com.mothman;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.AbstractGlassBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.List;

/** Поиск окон, дверей, потолков и свободных мест рядом с игроком. */
final class Places {
    record Spot(BlockPos pos, Direction out) {}

    private static boolean open(Level level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    static boolean glass(BlockState s) {
        return s.getBlock() instanceof AbstractGlassBlock
                || s.getBlock() instanceof IronBarsBlock && BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath().contains("glass");
    }

    static Spot window(Level level, Player p, RandomSource random) {
        List<Spot> found = new ArrayList<>();
        BlockPos o = p.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(o.offset(-9, 0, -9), o.offset(9, 3, 9))) {
            if (!glass(level.getBlockState(pos))) continue;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                double side = (p.getX() - pos.getX() - 0.5) * d.getStepX() + (p.getZ() - pos.getZ() - 0.5) * d.getStepZ();
                if (side < -0.8 && open(level, pos.relative(d)) && open(level, pos.relative(d, 2)) && open(level, pos.relative(d.getOpposite())))
                    found.add(new Spot(pos.immutable(), d));
            }
        }
        return found.isEmpty() ? null : found.get(random.nextInt(found.size()));
    }

    static Spot door(Level level, Player p, RandomSource random) {
        List<Spot> found = new ArrayList<>();
        BlockPos o = p.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(o.offset(-12, -2, -12), o.offset(12, 3, 12))) {
            BlockState s = level.getBlockState(pos);
            if (!s.is(BlockTags.WOODEN_DOORS) || !(s.getBlock() instanceof DoorBlock)
                    || s.getValue(DoorBlock.HALF) != DoubleBlockHalf.LOWER || s.getValue(DoorBlock.OPEN)) continue;
            Direction f = s.getValue(DoorBlock.FACING);
            double side = (p.getX() - pos.getX() - 0.5) * f.getStepX() + (p.getZ() - pos.getZ() - 0.5) * f.getStepZ();
            if (Math.abs(side) > 1.2) found.add(new Spot(pos.immutable(), side > 0 ? f.getOpposite() : f));
        }
        return found.isEmpty() ? null : found.get(random.nextInt(found.size()));
    }

    /** Твёрдый потолок, под которым есть три блока пустоты. */
    static BlockPos ceiling(Level level, Player p, RandomSource random) {
        for (int i = 0; i < 80; i++) {
            BlockPos.MutableBlockPos pos = p.blockPosition().offset(random.nextInt(25) - 12, 1, random.nextInt(25) - 12).mutable();
            if (pos.distSqr(p.blockPosition()) < 49 || !level.getBlockState(pos).isAir()) continue;
            for (int up = 0; up < 12; up++) {
                pos.move(0, 1, 0);
                if (level.getBlockState(pos).isAir()) continue;
                if (level.getBlockState(pos).isFaceSturdy(level, pos, Direction.DOWN) && open(level, pos.below())
                        && open(level, pos.below(2)) && open(level, pos.below(3))) return pos.immutable();
                break;
            }
        }
        return null;
    }

    static Vec3 ground(Level level, Player p, RandomSource random, double min, double max, boolean inView) {
        for (int i = 0; i < 40; i++) {
            float yaw = inView ? p.getYRot() + random.nextInt(71) - 35 : random.nextFloat() * 360F;
            Vec3 dir = Vec3.directionFromRotation(0, yaw);
            double r = min + random.nextDouble() * (max - min);
            int x = (int) Math.floor(p.getX() + dir.x * r), z = (int) Math.floor(p.getZ() + dir.z * r);
            for (int k = 0; k <= 48; k++) {
                int y = p.blockPosition().getY() + (k % 2 == 0 ? k / 2 : -(k + 1) / 2);
                BlockPos below = new BlockPos(x, y - 1, z);
                if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP) || !level.getFluidState(below.above()).isEmpty()) continue;
                Vec3 at = new Vec3(x + 0.5, y, z + 0.5);
                if (!level.noCollision(new AABB(at.x - 0.4, y + 0.01, at.z - 0.4, at.x + 0.4, y + 2.9, at.z + 0.4))) continue;
                if (inView && level.clip(new ClipContext(p.getEyePosition(), at.add(0, 2.2, 0), ClipContext.Block.VISUAL,
                        ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS) continue;
                return at;
            }
        }
        return null;
    }
}
