package com.mothman;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** 4. Охота в воздухе: кружит, пикирует, хватает и уносит. Вырваться: 8 раз Shift. */
public class SkyHunterMothman extends BaseMothman {
    private enum Phase { CIRCLE, RISE, DIVE, CARRY, LEAVE }
    private Phase phase = Phase.CIRCLE;
    private int struggle;
    private double carryHeight;

    public SkyHunterMothman(EntityType<? extends SkyHunterMothman> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    @Override
    protected int lifetime() {
        return lived + huntLeft();
    }

    @Override
    protected boolean hunting() {
        return true;
    }

    @Override
    protected void onEscaped() {
        next(Phase.LEAVE);
    }

    private void next(Phase p) {
        phase = p;
        time = 0;
    }

    /** Взлёт с земли во время погони. */
    void takeOff() {
        next(Phase.RISE);
    }

    @Override
    boolean tryEscape(Player p) {
        if (super.tryEscape(p)) return true;
        if (phase != Phase.CARRY || getFirstPassenger() != p) return false;
        if (press()) {
            struggle++;
            play("hurt", 1F);
        }
        return struggle < 8;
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
        Player p = target();
        boolean aware = p != null;
        if (phase == Phase.CARRY && getFirstPassenger() instanceof Player held) p = held;
        else if (p == null) p = victim;
        if (p == null || p.level() != level() || p.isRemoved()) { vanish(); return; }
        if (time % 14 == 1 && phase != Phase.DIVE) play("flap", 2F);
        noPhysics = phase == Phase.CIRCLE || phase == Phase.LEAVE;
        switch (phase) {
            case CIRCLE -> {
                setAnim("fly");
                double a = lived * 0.07;
                Vec3 centre = aware || lastKnown == null ? p.position() : lastKnown;
                steer(centre.add(Math.cos(a) * 11, 12, Math.sin(a) * 11), 0.8);
                if (!aware) {                        // цель затаилась: кружит и улетает
                    if (time > 240) next(Phase.LEAVE);
                } else if (time > 80) {
                    scream(p);
                    next(Phase.DIVE);
                }
            }
            case RISE -> {
                setAnim("fly");
                steer(position().add(0, 6, 0), 0.8);
                if (time > 18) {
                    scream(p);
                    next(Phase.DIVE);
                }
            }
            case DIVE -> {
                setAnim("dive");
                steer(p.position().add(0, 0.3, 0), 1.2);
                if (distanceTo(p) < 2.4) {
                    if (mortal(p) && finishable(p)) execute(p);
                    else if (mortal(p) && !p.isPassenger() && p.startRiding(this, true)) {
                        carryHeight = getY() + 14;
                        struggle = 0;
                        play("grab", 2F);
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
                if (time > 30) {                       // охота не кончена: садится и гонится дальше
                    HunterMothman ground = huntLeft() > 0 ? MothmanMod.HUNTER.create(level()) : null;
                    if (ground != null) {
                        ground.rest();
                        become(ground, p);
                    } else vanish();
                }
            }
        }
    }

    private void drop(Player p) {
        next(Phase.LEAVE);
        ejectPassengers();
    }

    @Override
    protected void onAttacked(Player p) {
        if (phase == Phase.CARRY && p.getVehicle() == this) struggle += 2;
        else if (phase != Phase.CARRY && !raged()) next(Phase.LEAVE);
    }

    @Override
    protected void positionRider(Entity rider, Entity.MoveFunction move) {
        if (holding()) {
            super.positionRider(rider, move);
            return;
        }
        Vec3 f = Vec3.directionFromRotation(0, yBodyRot).scale(0.75);
        move.accept(rider, getX() + f.x, getY() - 0.2, getZ() + f.z);
    }

    @Override
    public LivingEntity getControllingPassenger() { return null; }
}
