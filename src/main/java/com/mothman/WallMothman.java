package com.mothman;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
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
