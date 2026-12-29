package com.mothman;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** 3. Полёт: кружит высоко в небе и кричит издалека. */
public class FlyerMothman extends BaseMothman {
    private double angle;
    private Vec3 centre;

    public FlyerMothman(EntityType<? extends FlyerMothman> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
        angle = random.nextDouble() * Math.PI * 2;
    }

    @Override
    protected int lifetime() {
        return 20 * 45;
    }

    @Override
    protected void act() {
        setAnim("glide");
        Player p = victim();
        if (p == null) return;
        if (centre == null) centre = p.position();
        centre = centre.lerp(p.position(), 0.01);
        angle += 0.022;
        double leaving = Math.max(0, lived - (lifetime() - 120)) * 0.35;
        Vec3 goal = centre.add(Math.cos(angle) * (22 + leaving), 18 + Math.sin(angle * 2) * 3 + leaving * 0.5, Math.sin(angle) * (22 + leaving));
        Vec3 next = position().lerp(goal, 0.08);
        Vec3 step = next.subtract(position());
        setPos(next.x, next.y, next.z);
        setDeltaMovement(Vec3.ZERO);
        if (step.horizontalDistanceSqr() > 1.0E-4) turnTo((float) (Math.atan2(step.z, step.x) * 180 / Math.PI) - 90F);
        if (lived % 36 == 1) play("flap", 3F);
        if (lived == 30 || lived % 260 == 0) play("screech", 6F);
    }

    /** Услышал крик с неба: пикирует. */
    @Override
    void hear(Player p) {
        super.hear(p);
        if (!mortal(p) || !canTurnHunter() || !level().canSeeSky(p.blockPosition().above())) return;
        SkyHunterMothman hunter = MothmanMod.SKY_HUNTER.create(level());
        if (hunter == null) return;
        hunter.takeOff();
        become(hunter, p);
    }
}
