package com.mothman;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** 1. Охота: гонится по земле, бьёт, не отстаёт. */
public class HunterMothman extends GroundMothman {
    private int cooldown, far, hunted;

    public HunterMothman(EntityType<? extends HunterMothman> type, Level level) {
        super(type, level);
    }

    @Override
    protected int lifetime() {
        return 20 * 120;
    }

    @Override
    protected void act() {
        updatePosture();
        if (cooldown > 0) cooldown--;
        Player p = victim();
        if (!mortal(p)) {
            setAnim("auto");
            if (lived > 200) vanish();
            return;
        }
        if (hunted++ == 0) scream(p);
        setAnim("auto_run");
        getLookControl().setLookAt(p, 60F, 60F);
        if (hunted % 5 == 0 && !isInWater()) getNavigation().moveTo(p, 1.4);
        if (isInWater()) {
            Vec3 dir = p.position().subtract(position()).normalize();
            setDeltaMovement(getDeltaMovement().scale(0.6).add(dir.scale(0.14)));
        }
        if (hunted % 50 == 0) play("chase", 2F);
        if (hunted % 25 == 0) whisperTo(p, "heartbeat", 1F);
        double d = distanceTo(p);
        if (cooldown == 0 && d < 2.4 && hasLineOfSight(p)) {
            cooldown = 30;
            triggerAnim("action", "attack");
            if (doHurtTarget(p) && random.nextInt(3) == 0) scare(p);
        }
        far = d > 30 ? far + 1 : 0;
        if (far > 200) vanish();
    }

    @Override
    protected void onAttacked(Player p) {
        victim = p;
    }
}
