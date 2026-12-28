package com.mothman;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import java.util.Comparator;

/** 6. Убийство животных: подкрадывается, хватает, поднимает, рвёт и ест. */
public class ButcherMothman extends GroundMothman {
    private enum Phase { SEEK, KILL, EAT }
    private Phase phase = Phase.SEEK;
    private Animal prey;
    private Vec3 preyStart;

    public ButcherMothman(EntityType<? extends ButcherMothman> type, Level level) {
        super(type, level);
    }

    /** Приручённых и названных животных не трогает. */
    static boolean fair(Animal a) {
        return a.isAlive() && !a.hasCustomName() && !(a instanceof TamableAnimal t && t.isTame())
                && !(a instanceof AbstractHorse h && h.isTamed());
    }

    @Override
    protected void act() {
        Player p = victim();
        switch (phase) {
            case SEEK -> seek(p);
            case KILL -> slaughter();
            case EAT -> eat(p);
        }
    }

    private void seek(Player p) {
        updatePosture();
        setAnim("auto");
        if (prey == null || !fair(prey)) {
            prey = level().getEntitiesOfClass(Animal.class, getBoundingBox().inflate(24, 8, 24), ButcherMothman::fair).stream()
                    .min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
            if (prey == null) {
                if (lived > 200) vanish();
                return;
            }
        }
        getLookControl().setLookAt(prey, 60F, 60F);
        if (time % 10 == 1) getNavigation().moveTo(prey, 1.0);
        if (distanceTo(prey) < 2.6) {
            getNavigation().stop();
            turnTo(prey.position());
            preyStart = prey.position();
            prey.setNoAi(true);
            setAnim("kill");
            phase = Phase.KILL;
            time = 0;
        } else if (lived > 600) vanish();
    }

    private void blood(double x, double y, double z, int count) {
        if (level() instanceof ServerLevel s)
            s.sendParticles(new DustParticleOptions(new Vector3f(0.4F, 0F, 0F), 1.5F), x, y, z, count, 0.3, 0.3, 0.3, 0.05);
    }

    /** Время в тиках совпадает с анимацией kill (4 секунды). */
    private void slaughter() {
        if (prey == null || !prey.isAlive() && time < 56) {
            release();
            vanish();
            return;
        }
        Vec3 f = Vec3.directionFromRotation(0, yBodyRot);
        Vec3 mouth = position().add(f.scale(1.35)).add(0, 2.3 - prey.getBbHeight() * 0.5, 0);
        if (time < 56) {
            double k = Math.min(1, Math.max(0, (time - 12) / 16.0));
            Vec3 at = preyStart.lerp(mouth, k);
            if (time > 34) at = at.add((random.nextDouble() - 0.5) * 0.15, (random.nextDouble() - 0.5) * 0.1, (random.nextDouble() - 0.5) * 0.15);
            prey.setPos(at.x, at.y, at.z);
            prey.setDeltaMovement(Vec3.ZERO);
            prey.fallDistance = 0;
        }
        if (time == 12) play("grab", 1.5F);
        if (time == 37 || time == 41 || time == 45 || time == 49) {
            play("kill", 1.8F);
            blood(mouth.x, mouth.y + 0.4, mouth.z, 30);
            prey.hurtTime = 10;
        }
        if (time == 56) {
            Animal dead = prey;
            release();
            dead.hurt(damageSources().mobAttack(this), 10000F);
            prey = dead;
            blood(dead.getX(), dead.getY() + 0.3, dead.getZ(), 60);
        }
        if (time >= 82) {
            setAnim("eat");
            phase = Phase.EAT;
            time = 0;
        }
    }

    private void eat(Player p) {
        Vec3 f = Vec3.directionFromRotation(0, yBodyRot);
        if (time % 24 == 6) {
            play("kill", 1F);
            blood(getX() + f.x * 1.4, getY() + 0.5, getZ() + f.z * 1.4, 14);
        }
        if (p != null && distanceTo(p) < 7 && time > 20) {
            scream(p);
            if (mortal(p)) becomeHunter(p);
            else vanish();
        } else if (time > 140) vanish();
    }

    private void release() {
        if (prey != null) {
            prey.setNoAi(false);
            prey = null;
        }
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        if (!level().isClientSide) release();
        super.remove(reason);
    }

    @Override
    protected void onAttacked(Player p) {
        release();
        becomeHunter(p);
    }
}
