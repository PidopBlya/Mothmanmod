package com.mothman;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** 5. Появление в окне: молча смотрит, склоняет голову. */
public class WindowMothman extends WallMothman {
    private int stare, gone;

    public WindowMothman(EntityType<? extends WindowMothman> type, Level level) {
        super(type, level);
    }

    @Override
    protected int lifetime() {
        return 20 * 30;
    }

    @Override
    protected Vec3 standAt(BlockPos pos, Direction outward) {
        return new Vec3(pos.getX() + 0.5, pos.getY() - 1.0, pos.getZ() + 0.5).add(Vec3.atLowerCornerOf(outward.getNormal()).scale(1.36));
    }

    @Override
    protected boolean find(Player p) {
        Places.Spot s = Places.window(level(), p, random);
        if (s != null) anchor(s.pos(), s.out());
        return s != null;
    }

    @Override
    protected void haunting(Player p) {
        setAnim("peek");
        if (time % 120 == 5) play("breath", 1.2F);
        if (time == 60) play("scratch", 0.5F);
        if (gone > 0) {
            if (--gone == 0) vanish();
            return;
        }
        boolean looked = watchedBy(p, 0.93, 14);
        if (looked && ++stare == 8) whisperTo(p, "heartbeat", 1F);
        if (stare > 50) {
            scream(p);
            scare(p);
            gone = 14;
        }
    }
}
