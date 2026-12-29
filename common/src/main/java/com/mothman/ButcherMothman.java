package com.mothman;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.block.Blocks;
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
    private Mob prey;
    private Vec3 preyStart;

    public ButcherMothman(EntityType<? extends ButcherMothman> type, Level level) {
        super(type, level);
    }

    /** Убивает мобов, но не трогает приручённых, названных, жителей, големов и боссов. */
    static boolean fair(Mob m) {
        return m.isAlive() && !m.hasCustomName() && !m.isPassenger() && !(m instanceof BaseMothman)
                && !(m instanceof TamableAnimal t && t.isTame()) && !(m instanceof AbstractHorse h && h.isTamed())
                && !(m instanceof AbstractVillager) && !(m instanceof AbstractGolem) && !(m instanceof WitherBoss)
                && !(m instanceof Warden) && !(m instanceof EnderDragon)
                && m.getBbHeight() <= 2.5F && m.getBbWidth() <= 1.5F;
    }

    @Override
    protected void onRage(Player p) {
        release();
        super.onRage(p);
    }

    @Override
    protected void act() {
        Player p = victim();
        if (p == null) {
            release();
            vanish();
            return;
        }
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
            prey = level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(24, 8, 24), ButcherMothman::fair).stream()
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
        if (level() instanceof ServerLevel s)
            s.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.defaultBlockState()), x, y, z, count, 0.25, 0.25, 0.25, 0.1);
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
            Mob dead = prey;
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
        if (senses(p) && distanceTo(p) < 7 && time > 20) {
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
    void hear(Player p) {
        super.hear(p);
        if (mortal(p) && canTurnHunter()) {
            release();
            becomeHunter(p);
        }
    }

    @Override
    protected void onAttacked(Player p) {
        release();
        becomeHunter(p);
    }
}
