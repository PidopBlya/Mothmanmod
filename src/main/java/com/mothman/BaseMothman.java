package com.mothman;

import net.minecraft.core.particles.ParticleTypes;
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

    protected BaseMothman(EntityType<? extends BaseMothman> type, Level level) {
        super(type, level);
        xpReward = 20;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 120)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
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

    protected Player victim() {
        if (victim == null || !victim.isAlive() || victim.isSpectator() || victim.level() != level() || distanceToSqr(victim) > 96 * 96)
            victim = level().getNearestPlayer(getX(), getY(), getZ(), 64, p -> !p.isSpectator() && p.isAlive());
        return victim;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        lived++;
        time++;
        if (lived > lifetime() && getPassengers().isEmpty()) vanish();
        else act();
    }

    protected abstract void act();

    protected int lifetime() {
        return 20 * 60;
    }

    protected void play(String name, float volume) {
        level().playSound(null, getX(), getY() + 1.5, getZ(), MothmanMod.SOUND.get(name).get(), SoundSource.HOSTILE,
                volume, 0.9F + random.nextFloat() * 0.2F);
    }

    protected static void whisperTo(Player p, String name, float volume) {
        p.playNotifySound(MothmanMod.SOUND.get(name).get(), SoundSource.HOSTILE, volume, 1F);
    }

    protected void scream(Player p) {
        play("screech", 3F);
        triggerAnim("action", "scream");
        if (p != null) p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0, false, false));
    }

    protected static void scare(Player p) {
        if (p instanceof ServerPlayer sp) Net.scare(sp);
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
        level().addFreshEntity(next);
        discard();
    }

    protected void becomeHunter(Player target) {
        if (natural && !Director.mayHunt(level())) {             // ещё слишком рано: только пугает и уходит
            vanish();
            return;
        }
        HunterMothman hunter = MothmanMod.HUNTER.get().create(level());
        if (hunter != null) become(hunter, target);
    }

    protected void onAttacked(Player p) {
        vanish();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypes.IN_WALL)) return false;
        boolean result = super.hurt(source, amount);
        if (result && isAlive() && !level().isClientSide && source.getEntity() instanceof Player p) onAttacked(p);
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
    protected SoundEvent getAmbientSound() { return MothmanMod.SOUND.get("ambient").get(); }
    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return MothmanMod.SOUND.get("hurt").get(); }
    @Override
    protected SoundEvent getDeathSound() { return MothmanMod.SOUND.get("death").get(); }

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
