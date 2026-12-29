package com.mothman;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import org.joml.Vector3f;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

/** Общая основа всех обличий: анимации, звуки, исчезновение. */
public abstract class BaseMothman extends Monster implements GeoEntity {
    private static final EntityDataAccessor<String> ANIM = SynchedEntityData.defineId(BaseMothman.class, EntityDataSerializers.STRING);
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    /** сколько тиков существует и сколько тиков в текущей фазе */
    protected int lived, time;
    protected Player victim;
    /** пришло само (а не яйцом или командой): тогда действуют ограничения по дням */
    boolean natural;
    private Player prisoner;
    private int execution, rescue, lastPress = -10, escapes;
    /** кого и когда в последний раз видел или слышал */
    private Player noticed;
    private long noticedUntil;
    protected Vec3 lastKnown;
    /** когда началась охота и сколько она длится; переходит от обличья к обличью */
    private long huntStart = -1;
    private int huntTicks;

    protected BaseMothman(EntityType<? extends BaseMothman> type, Level level) {
        super(type, level);
        xpReward = 20;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 120)
                .add(Attributes.MOVEMENT_SPEED, 0.31)
                .add(Attributes.ATTACK_DAMAGE, 7)
                .add(Attributes.FOLLOW_RANGE, 64)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ANIM, "auto");
    }

    public String anim() {
        return entityData.get(ANIM);
    }

    protected void setAnim(String name) {
        entityData.set(ANIM, name);
    }

    public void haunt(Player player) {
        victim = player;
    }

    /** Игрок, которого можно атаковать (не креатив и не наблюдатель). */
    protected static boolean mortal(Player p) {
        return p != null && p.isAlive() && !p.isCreative() && !p.isSpectator();
    }

    /** Всегда ближайший смертный игрок; цель меняется, только если другой заметно ближе. */
    protected Player victim() {
        boolean valid = victim != null && victim.isAlive() && !victim.isSpectator() && !victim.isRemoved()
                && victim.level() == level() && distanceToSqr(victim) <= 96 * 96;
        if (!valid || tickCount % 10 == 0) {
            Player best = null;
            double bestDistance = Double.MAX_VALUE;
            for (Player p : level().players()) {
                double d = distanceTo(p);
                if (mortal(p) && d < 64 && d < bestDistance) {
                    best = p;
                    bestDistance = d;
                }
            }
            if (best != null && (!valid || !mortal(victim) || bestDistance + 3 < distanceTo(victim))) victim = best;
            else if (!valid)
                victim = level().getNearestPlayer(getX(), getY(), getZ(), 64, p -> !p.isSpectator() && p.isAlive());
        }
        return victim;
    }

    boolean raged() {
        return Anger.raged(level());
    }

    /* ── зрение и слух: кто затаился, того он не замечает ── */

    private boolean hears(Player p) {
        Noise.Sound s = Noise.of(p);
        return s != null && distanceTo(p) <= s.radius();
    }

    /** Стоящих и идущих замечает как раньше, крадущегося (Shift) только вблизи и на виду. */
    protected boolean senses(Player p) {
        if (!mortal(p) || p.level() != level()) return false;
        if (hears(p)) return true;
        double d = distanceTo(p);
        if (d >= 64) return false;
        if (!p.isCrouching() || d < 2.5) return true;
        return d < Config.sneakSightRange && hasLineOfSight(p);
    }

    /**
     * Цель для нападения: тот, кто рядом, иначе самый недавний крикун, иначе ближайший замеченный.
     * null, если никого не видно и не слышно; тогда lastKnown хранит, где искать.
     */
    protected Player target() {
        Player close = null, shouter = null, seen = null;
        double closeDistance = 4, seenDistance = Double.MAX_VALUE;
        long latest = Long.MIN_VALUE;
        for (Player p : level().players()) {
            if (!senses(p)) continue;
            double d = distanceTo(p);
            if (d < closeDistance) {
                close = p;
                closeDistance = d;
            }
            Noise.Sound s = Noise.of(p);
            if (s != null && s.loud() && s.at() > latest) {
                shouter = p;
                latest = s.at();
            }
            if (d < seenDistance) {
                seen = p;
                seenDistance = d;
            }
        }
        Player best = close != null ? close : shouter != null ? shouter : seen;
        long now = level().getGameTime();
        // не мечется между двумя игроками на почти равном расстоянии
        if (best != null && best == seen && close == null && noticed != null && noticed != best
                && senses(noticed) && distanceTo(noticed) <= seenDistance + 3) best = noticed;
        if (best != null) {
            noticed = best;
            noticedUntil = now + 20;
            victim = best;
            lastKnown = best.position();
            return best;
        }
        // секунду после потери ещё помнит, где цель
        if (noticed != null && now < noticedUntil && mortal(noticed) && noticed.level() == level()) return noticed;
        noticed = null;
        return null;
    }

    /** Громкий голос или крик в голосовом чате рядом. */
    void hear(Player p) {
        if (!mortal(p) || executing()) return;
        victim = p;
        lastKnown = p.position();
        getLookControl().setLookAt(p, 60F, 60F);
    }

    /** Можно ли уже перейти в охоту (по дням, ярости или призван вручную). */
    protected boolean canTurnHunter() {
        return !natural || raged() || Director.mayHunt(level());
    }

    /* ── казнь: хватает игрока, поднимает и рвёт. Видят все вокруг. ── */

    boolean executing() {
        return prisoner != null;
    }

    /** true, если следующий удар-два убьют: тогда вместо обычного удара идёт казнь. */
    static boolean finishable(Player p) {
        return p.getHealth() + p.getAbsorptionAmount() <= 10F;
    }

    void execute(Player p) {
        if (executing() || !mortal(p)) return;
        ejectPassengers();
        p.stopRiding();
        turnTo(p.position());
        if (!p.startRiding(this, true)) {
            doHurtTarget(p);
            return;
        }
        prisoner = p;
        execution = 0;
        rescue = 0;
        getNavigation().stop();
        setAnim("kill");
        play("grab", 2F);
    }

    private void blood(Vec3 at, int count) {
        if (!(level() instanceof ServerLevel s)) return;
        s.sendParticles(new DustParticleOptions(new Vector3f(0.45F, 0F, 0F), 1.6F), at.x, at.y, at.z, count, 0.35, 0.4, 0.35, 0.05);
        s.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.defaultBlockState()),
                at.x, at.y, at.z, count, 0.3, 0.3, 0.3, 0.15);
    }

    private void runExecution() {
        execution++;
        setDeltaMovement(getDeltaMovement().multiply(0, 1, 0));
        Player p = prisoner;
        if (execution < 56) {
            if (!p.isAlive() || p.getVehicle() != this || !mortal(p)) {
                endExecution();
                return;
            }
            if (execution == 3 && p instanceof ServerPlayer sp)             // жертва смотрит ему в лицо
                sp.lookAt(EntityAnchorArgument.Anchor.EYES, position().add(0, 2.4, 0));
            if (execution == 37 || execution == 41 || execution == 45 || execution == 49) {
                play("kill", 2F);
                blood(p.position().add(0, 1.2, 0), 30);
                ((ServerLevel) level()).broadcastDamageEvent(p, damageSources().mobAttack(this));
            }
        } else if (execution == 56) {
            Vec3 at = p.position().add(0, 1, 0);
            ejectPassengers();
            p.invulnerableTime = 0;
            p.hurt(damageSources().mobAttack(this), 10000F);
            blood(at, 90);
            setAnim("eat");
        } else {
            if (execution % 12 == 0 && execution < 100) play("kill", 1F);
            if (execution > 110) afterKill();
        }
    }

    private void endExecution() {
        prisoner = null;
        ejectPassengers();
        setAnim("auto");
    }

    /** Игрок жмёт Shift. true = не отпускать. */
    boolean tryEscape(Player p) {
        return prisoner == p && execution < 56;
    }

    /** Считает нажатия, а не тики удержания. */
    protected boolean press() {
        boolean fresh = tickCount - lastPress > 2;
        lastPress = tickCount;
        return fresh;
    }

    @Override
    protected void positionRider(Entity rider, Entity.MoveFunction move) {
        if (!executing()) {
            super.positionRider(rider, move);
            return;
        }
        Vec3 f = Vec3.directionFromRotation(0, yBodyRot).scale(1.15);
        double lift = 0.1 + 0.9 * Math.min(1, Math.max(0, (execution - 12) / 16.0));
        move.accept(rider, getX() + f.x, getY() + lift, getZ() + f.z);
    }

    // методы Forge (на Fabric просто не вызываются)
    public boolean shouldRiderSit() {
        return false;
    }

    public boolean canRiderInteract() {
        return true;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        lived++;
        time++;
        if (executing()) {
            runExecution();
            return;
        }
        if (raged()) {
            if (tickCount % 6 == 0 && level() instanceof ServerLevel s)
                s.sendParticles(new DustParticleOptions(new Vector3f(1F, 0.05F, 0F), 1F), getX(), getY() + getBbHeight() * 0.85, getZ(), 4, 0.3, 0.2, 0.3, 0);
            if (tickCount > 20 && !(this instanceof HunterMothman) && !(this instanceof SkyHunterMothman)) {
                Player p = target();
                if (p != null && distanceTo(p) < 40) {
                    onRage(p);
                    return;
                }
            }
        }
        if (lived > lifetime() && getPassengers().isEmpty()) vanish();
        else act();
    }

    protected abstract void act();

    protected int lifetime() {
        return 20 * 60;
    }

    protected void play(String name, float volume) {
        level().playSound(null, getX(), getY() + 1.5, getZ(), MothmanMod.SOUND.get(name), SoundSource.HOSTILE,
                volume, 0.9F + random.nextFloat() * 0.2F);
    }

    protected static void whisperTo(Player p, String name, float volume) {
        p.playNotifySound(MothmanMod.SOUND.get(name), SoundSource.HOSTILE, volume, 1F);
    }

    protected void scream(Player p) {
        play("screech", 3F);
        triggerAnim("action", "scream");
        if (p != null) p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0, false, false));
    }

    /** Смотрит ли игрок в нашу сторону. */
    protected boolean watchedBy(Player p, double cone, double range) {
        if (p == null || distanceTo(p) > range) return false;
        Vec3 to = position().add(0, 1.6, 0).subtract(p.getEyePosition()).normalize();
        return p.getViewVector(1F).dot(to) > cone;
    }

    protected void turnTo(float yaw) {
        setYRot(yaw);
        yRotO = yaw;
        yBodyRot = yaw;
        yBodyRotO = yaw;
        yHeadRot = yaw;
        yHeadRotO = yaw;
    }

    protected void turnTo(Vec3 point) {
        turnTo((float) (Math.atan2(point.z - getZ(), point.x - getX()) * 180 / Math.PI) - 90F);
    }

    protected void smoke() {
        if (level() instanceof ServerLevel s)
            s.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1.5, getZ(), 60, 0.5, 1.0, 0.5, 0.02);
    }

    protected void vanish() {
        ejectPassengers();
        smoke();
        play("flap", 1.5F);
        discard();
    }

    /** Заменяет это обличье на другое на том же месте. */
    protected void become(BaseMothman next, Player target) {
        next.moveTo(getX(), getY(), getZ(), getYRot(), 0);
        next.haunt(target);
        next.natural = natural;
        next.huntStart = huntStart;
        next.huntTicks = huntTicks;
        next.setHealth(getHealth());
        level().addFreshEntity(next);
        discard();
    }

    /** Сколько тиков охоты осталось. Выросшая злость продлевает её, остывшая не укорачивает. */
    protected int huntLeft() {
        long now = level().getGameTime();
        if (huntStart < 0) huntStart = now;
        huntTicks = Math.max(huntTicks, Anger.huntTicks(level()));
        return (int) (huntStart + huntTicks - now);
    }

    /** После убийства: если рядом есть другие игроки и время не вышло, охота продолжается. */
    private void afterKill() {
        Player killed = prisoner;
        Player next = level().players().stream()
                .filter(o -> o != killed && mortal(o) && distanceTo(o) < 48)
                .min(java.util.Comparator.comparingDouble(this::distanceTo)).orElse(null);
        if (next == null || huntLeft() <= 0) {
            vanish();
            return;
        }
        endExecution();
        victim = next;
        lastKnown = next.position();
        noticed = null;
        if (!(this instanceof HunterMothman)) {
            HunterMothman hunter = MothmanMod.HUNTER.create(level());
            if (hunter != null) become(hunter, next);
        }
    }

    protected void becomeHunter(Player target) {
        if (!canTurnHunter()) {             // ещё слишком рано: только пугает и уходит
            vanish();
            return;
        }
        HunterMothman hunter = MothmanMod.HUNTER.create(level());
        if (hunter != null) become(hunter, target);
    }

    protected void onRage(Player p) {
        scream(p);
        becomeHunter(p);
    }

    protected void onAttacked(Player p) {
        if (raged()) becomeHunter(p);
        else vanish();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypes.IN_WALL)) return false;
        boolean result = super.hurt(source, amount);
        if (result && !level().isClientSide && source.getEntity() instanceof Player p && !p.isCreative()) {
            Anger.add(level().getServer(), 4F + amount * 1.5F);
            Noise.make(p, 64, 100, false);               // кто бьёт, тот себя выдал
            if (!isAlive()) return true;
            if (executing()) {                                   // друзья могут отбить жертву
                rescue += (int) amount;
                if (p != prisoner && rescue >= 20) endExecution();
                return true;
            }
            onAttacked(p);
        }
        return result;
    }

    @Override
    public boolean shouldBeSaved() { return false; }
    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override
    public boolean canBreatheUnderwater() { return true; }
    @Override
    public boolean isPushedByFluid() { return false; }
    @Override
    public boolean removeWhenFarAway(double distance) { return distance > 128 * 128; }
    @Override
    public int getAmbientSoundInterval() { return 180; }
    @Override
    protected SoundEvent getAmbientSound() { return MothmanMod.SOUND.get("ambient"); }
    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return MothmanMod.SOUND.get("hurt"); }
    @Override
    protected SoundEvent getDeathSound() { return MothmanMod.SOUND.get("death"); }

    private static RawAnimation loop(String name) {
        return RawAnimation.begin().thenLoop("animation.mothman." + name);
    }

    private static RawAnimation once(String name) {
        return RawAnimation.begin().thenPlay("animation.mothman." + name);
    }

    protected int posture() {
        return 0;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar reg) {
        reg.add(new AnimationController<>(this, "move", 4, state -> {
            String name = anim();
            boolean moving = state.isMoving();
            if (name.startsWith("auto")) {
                if (isInWater()) name = "swim";
                else if (posture() == 2) name = "crawl";
                else if (posture() == 1) name = "duck";
                else if (name.equals("auto_stalk")) name = moving ? "stalk" : "stalk_idle";
                else if (moving) name = name.equals("auto_run") ? "run" : "walk";
                else name = "idle";
            }
            if (name.equals("kill") || name.equals("drop"))
                return state.setAndContinue(RawAnimation.begin().thenPlayAndHold("animation.mothman." + name));
            return state.setAndContinue(loop(name));
        }));
        reg.add(new AnimationController<>(this, "action", 2, state -> PlayState.STOP)
                .triggerableAnim("attack", once("attack"))
                .triggerableAnim("scream", once("scream")));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
