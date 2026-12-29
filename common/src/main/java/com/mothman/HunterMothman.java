package com.mothman;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** 1. Охота: гонится, открывает двери, бьёт стёкла, взлетает, чтобы схватить. */
public class HunterMothman extends GroundMothman {
    private int cooldown, far, hunted, lost, flightWait = 100;

    public HunterMothman(EntityType<? extends HunterMothman> type, Level level) {
        super(type, level);
    }

    @Override
    protected int lifetime() {
        return lived + huntLeft();                  // зависит от шкалы злости
    }

    /** Передышка после того, как выпустил из когтей: не хватает и не взлетает сразу. */
    void rest() {
        cooldown = 60;
        flightWait = 300;
    }

    @Override
    protected boolean hunting() {
        return true;
    }

    @Override
    protected void onEscaped() {
        setAnim("auto");
        rest();
    }

    boolean canFly() {
        return true;
    }

    @Override
    protected void act() {
        updatePosture();
        if (cooldown > 0) cooldown--;
        if (flightWait > 0) flightWait--;
        Player p = target();
        if (p == null) {
            search();
            return;
        }
        lost = 0;
        if (hunted++ == 0) scream(p);
        getLookControl().setLookAt(p, 60F, 60F);
        double d = distanceTo(p);
        if (hunted % 50 == 0) play("chase", 2F);
        if (hunted % 25 == 0 && d < 24) whisperTo(p, "heartbeat", 1F);
        smashGlass(p);
        setAnim("auto_run");
        breakDoors(p.position());
        chase(p, raged() ? 1.6 : 1.4);
        if (isInWater()) {
            Vec3 dir = p.position().subtract(position()).normalize();
            setDeltaMovement(getDeltaMovement().scale(0.6).add(dir.scale(0.14)));
        }
        if (cooldown == 0 && d < 2.4 && hasLineOfSight(p)) {
            cooldown = raged() ? 20 : 30;
            if (finishable(p)) {
                execute(p);
                return;
            }
            triggerAnim("action", "attack");
            if (doHurtTarget(p) && raged()) {
                p.invulnerableTime = 0;
                p.hurt(damageSources().mobAttack(this), 3F);
            }
        }
        // взлетает под открытым небом, когда цель убегает, и иногда просто так
        if (canFly() && flightWait == 0 && tickCount % 20 == 0 && level().canSeeSky(blockPosition().above(2))
                && level().canSeeSky(p.blockPosition().above()) && (d > 9 || unreachable(p) || random.nextInt(6) == 0)) {
            SkyHunterMothman flying = MothmanMod.SKY_HUNTER.create(level());
            if (flying != null) {
                flying.takeOff();
                play("flap", 3F);
                become(flying, p);
                return;
            }
        }
        far = d > 40 ? far + 1 : 0;
        if (far > 200) vanish();
    }

    /** Потерял: идёт туда, где слышал или видел в последний раз, рыщет вокруг и уходит. */
    private void search() {
        if (victim == null && level().getNearestPlayer(this, 64) == null) {
            if (lived > 200) vanish();
            return;
        }
        if (lastKnown == null) {                 // только пришёл: знает место лишь примерно
            Vec3 near = victim != null ? victim.position() : position();
            lastKnown = near.add(random.nextInt(17) - 8, 0, random.nextInt(17) - 8);
        }
        if (++lost > (raged() ? 20 * 40 : 20 * 20)) {
            vanish();
            return;
        }
        setAnim("auto");
        if (position().distanceToSqr(lastKnown) > 6 && getNavigation().isDone() && lost % 10 == 1)
            getNavigation().moveTo(lastKnown.x, lastKnown.y, lastKnown.z, 1.0);
        else if (getNavigation().isDone() && lost % 50 == 0) {
            getNavigation().moveTo(lastKnown.x + random.nextInt(13) - 6, lastKnown.y,
                    lastKnown.z + random.nextInt(13) - 6, 0.8);
            play("breath", 1.5F);
        }
        breakDoors(lastKnown);
    }

    private boolean unreachable(Player p) {
        var path = getNavigation().getPath();
        return p.getY() > getY() + 3 || path != null && !path.canReach() && distanceTo(p) > 4;
    }

    @Override
    protected void onAttacked(Player p) {
        if (distanceTo(p) < distanceTo(victim == null ? p : victim) + 1) victim = p;
    }
}
