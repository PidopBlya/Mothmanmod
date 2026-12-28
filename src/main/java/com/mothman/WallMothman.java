package com.mothman;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Стоит снаружи у окна или двери. */
public abstract class WallMothman extends BaseMothman {
    protected BlockPos spot;
    protected Direction out;
    private Vec3 stand;
    private int searching;

    protected WallMothman(EntityType<? extends WallMothman> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
    }

    public void anchor(BlockPos pos, Direction outward) {
        spot = pos;
        out = outward;
        stand = standAt(pos, outward);
        moveTo(stand.x, stand.y, stand.z, outward.getOpposite().toYRot(), 0);
        turnTo(outward.getOpposite().toYRot());
        time = 0;
    }

    protected abstract Vec3 standAt(BlockPos pos, Direction outward);

    /** Ищет подходящее место рядом с игроком (для яйца призыва). */
    protected abstract boolean find(Player p);

    protected abstract void haunting(Player p);

    /** Вероятность зайти растёт с днями: от 30% до 65%. */
    protected boolean wantsIn() {
        return random.nextFloat() < Math.min(0.65F, 0.3F + 0.05F * Math.max(0, Director.day(level()) - 3));
    }

    /** Оказывается внутри, за дверью или окном. До дня охоты только стоит и смотрит. */
    boolean enter(Player p) {
        Direction in = out.getOpposite();
        for (int dist = 1; dist <= 2; dist++) {
            for (int dy = 1; dy >= -3; dy--) {
                BlockPos at = spot.relative(in, dist).above(dy), below = at.below();
                if (!level().getBlockState(below).isFaceSturdy(level(), below, Direction.UP)) continue;
                AABB room = new AABB(at.getX() + 0.15, at.getY() + 0.01, at.getZ() + 0.15, at.getX() + 0.85, at.getY() + 1.9, at.getZ() + 0.85);
                if (!level().noCollision(this, room)) continue;
                boolean hunt = mortal(p) && (!natural || Director.mayHunt(level()));
                BaseMothman next = (hunt ? MothmanMod.HUNTER.get() : MothmanMod.STALKER.get()).create(level());
                if (next == null) return false;
                next.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, in.toYRot(), 0);
                next.haunt(p);
                next.natural = natural;
                level().addFreshEntity(next);
                scream(p);
                scare(p);
                discard();
                return true;
            }
        }
        return false;
    }

    @Override
    protected void act() {
        Player p = victim();
        if (p == null) return;
        if (spot == null) {
            if (searching++ % 20 == 0 && !find(p) && searching > 100) vanish();
            return;
        }
        setPos(stand.x, stand.y, stand.z);
        setDeltaMovement(Vec3.ZERO);
        turnTo(out.getOpposite().toYRot());
        haunting(p);
    }
}
