package com.mothman;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** 2. Сталкинг: держится поодаль, замирает под взглядом, оказывается за спиной. */
public class StalkerMothman extends GroundMothman {
    private int stare;
    private boolean moved;

    public StalkerMothman(EntityType<? extends StalkerMothman> type, Level level) {
        super(type, level);
    }

    @Override
    protected void act() {
        updatePosture();
        setAnim("auto_stalk");
        Player p = target();
        if (p == null) {                       // никого не видно и не слышно
            if (lastKnown != null && position().distanceToSqr(lastKnown) > 100) {
                if (time % 20 == 0) getNavigation().moveTo(lastKnown.x, lastKnown.y, lastKnown.z, 0.7);
            } else getNavigation().stop();
            if (time > 700) vanish();
            return;
        }
        getLookControl().setLookAt(p, 30F, 30F);
        double d = distanceTo(p);
        if (level().players().stream().anyMatch(o -> !o.isSpectator() && watchedBy(o, 0.95, 48) && hasLineOfSight(o))) {
            getNavigation().stop();
            turnTo(p.position());
            if (++stare == 10) whisperTo(p, "whisper", 0.8F);
            if (stare > 45) {
                if (!moved && random.nextBoolean()) appearBehind(p);
                else vanish();
            }
            return;
        }
        if (d > 18) {
            if (time % 10 == 0) getNavigation().moveTo(p, 0.85);
        } else getNavigation().stop();
        if (time % 100 == 40) whisperTo(p, "breath", (float) Math.max(0.2, 1 - d / 30));
        if (lived > 100 && (d < 6 || time > 700)) becomeHunter(p);
    }

    private void appearBehind(Player p) {
        Vec3 look = p.getViewVector(1F).multiply(1, 0, 1).normalize();
        for (int dist = 7; dist >= 3; dist--) {
            Vec3 at = p.position().subtract(look.scale(dist));
            if (level().noCollision(this, getDimensions(getPose()).makeBoundingBox(at))) {
                smoke();
                teleportTo(at.x, at.y, at.z);
                turnTo(p.position());
                whisperTo(p, "breath", 1F);
                stare = 0;
                moved = true;
                return;
            }
        }
        vanish();
    }

    @Override
    void hear(Player p) {
        super.hear(p);
        if (mortal(p) && canTurnHunter()) becomeHunter(p);      // раньше времени только подходит на звук
    }

    @Override
    protected void onAttacked(Player p) {
        becomeHunter(p);
    }
}
