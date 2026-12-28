package com.mothman;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** 4. Охота в воздухе: кружит, пикирует, хватает и уносит. Вырваться: 8 раз Shift. */
public class SkyHunterMothman extends BaseMothman {
    private enum Phase { CIRCLE, DIVE, CARRY, LEAVE }
    private Phase phase = Phase.CIRCLE;
    private int struggle;
    private double carryHeight;

    public SkyHunterMothman(EntityType<? extends SkyHunterMothman> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    private void next(Phase p) {
        phase = p;
        time = 0;
    }

    public boolean carrying() {
        return phase == Phase.CARRY;
    }

    public void struggle(int amount) {
        struggle += amount;
        play("hurt", 1F);
    }

    private void steer(Vec3 goal, double speed) {
        Vec3 dir = goal.subtract(position());
        if (dir.lengthSqr() < 0.04) return;
        Vec3 v = getDeltaMovement().scale(0.6).add(dir.normalize().scale(speed * 0.45));
        setDeltaMovement(Vec3.ZERO);
        move(MoverType.SELF, v);
        setDeltaMovement(v);
        turnTo((float) (Math.atan2(v.z, v.x) * 180 / Math.PI) - 90F);
    }

    @Override
    protected void act() {
        Player p = victim();
        if (p == null) { vanish(); return; }
        if (time % 14 == 1 && phase != Phase.DIVE) play("flap", 2F);
        noPhysics = phase == Phase.CIRCLE || phase == Phase.LEAVE;
        switch (phase) {
            case CIRCLE -> {
                setAnim("fly");
                double a = lived * 0.07;
                steer(p.position().add(Math.cos(a) * 11, 12, Math.sin(a) * 11), 0.75);
                if (time > 110) {
                    scream(p);
                    next(Phase.DIVE);
                }
            }
            case DIVE -> {
                setAnim("dive");
                steer(p.position().add(0, 0.3, 0), 1.1);
                if (distanceTo(p) < 2.4) {
                    if (mortal(p) && !p.isPassenger() && p.startRiding(this, true)) {
                        carryHeight = getY() + 14;
                        struggle = 0;
                        play("grab", 2F);
                        scare(p);
                        next(Phase.CARRY);
                    } else next(Phase.LEAVE);
                } else if (time > 80) next(Phase.LEAVE);
            }
            case CARRY -> {
                setAnim("grab");
                if (getFirstPassenger() == null || time > 140 || struggle >= 8) {
                    drop(p);
                    return;
                }
                double a = time * 0.05;
                steer(new Vec3(getX() + Math.cos(a) * 6, carryHeight, getZ() + Math.sin(a) * 6), 0.45);
                if (time % 30 == 0) getFirstPassenger().hurt(damageSources().mobAttack(this), 2F);
            }
            case LEAVE -> {
                setAnim("fly");
                steer(position().add(getForward().x * 6, 4, getForward().z * 6), 0.9);
                if (time > 80) vanish();
            }
        }
    }

    private void drop(Player p) {
        next(Phase.LEAVE);
        ejectPassengers();
        p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 100));
    }

    @Override
    protected void onAttacked(Player p) {
        if (carrying() && p.getVehicle() == this) struggle(2);
        else if (!carrying()) next(Phase.LEAVE);
    }

    @Override
    protected void positionRider(Entity rider, Entity.MoveFunction move) {
        Vec3 f = Vec3.directionFromRotation(0, yBodyRot).scale(0.75);
        move.accept(rider, getX() + f.x, getY() - 0.2, getZ() + f.z);
    }

    @Override
    public LivingEntity getControllingPassenger() { return null; }
    @Override
    public boolean shouldRiderSit() { return false; }
    @Override
    public boolean canRiderInteract() { return true; }
}
