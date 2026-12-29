package com.mothman;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Ходит по земле: пригибается в проходах высотой 2 блока и ползёт в лазах высотой 1. */
public abstract class GroundMothman extends BaseMothman {
    private static final float[] HEIGHTS = {2.9F, 1.9F, 0.9F};
    private static final EntityDataAccessor<Integer> POSTURE = SynchedEntityData.defineId(GroundMothman.class, EntityDataSerializers.INT);
    private static final int GLASS_HITS = 6, HIT_TICKS = 9;
    private int standDelay, breaking;
    private BlockPos glass;

    protected GroundMothman(EntityType<? extends GroundMothman> type, Level level) {
        super(type, level);
        setMaxUpStep(1.0F);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new GroundPathNavigation(this, level) {
            @Override
            protected PathFinder createPathFinder(int nodes) {
                nodeEvaluator = new WalkNodeEvaluator() {
                    @Override
                    public void prepare(PathNavigationRegion region, Mob mob) {
                        super.prepare(region, mob);
                        entityHeight = 1;               // путь строится и через лазы в 1 блок
                    }
                };
                nodeEvaluator.setCanPassDoors(true);
                return new PathFinder(nodeEvaluator, nodes);
            }
        };
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(POSTURE, 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (POSTURE.equals(key)) refreshDimensions();
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return EntityDimensions.scalable(0.6F, HEIGHTS[entityData.get(POSTURE)]);
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions size) {
        return size.height * 0.85F;
    }

    @Override
    protected int posture() {
        return entityData.get(POSTURE);
    }

    /** Самая высокая поза, помещающаяся в точке (x, y, z); -1 если никакая. */
    private int fit(double x, double y, double z) {
        for (int i = 0; i < 3; i++) {
            AABB box = new AABB(x - 0.29, y + 0.05, z - 0.29, x + 0.29, y + HEIGHTS[i], z + 0.29);
            if (level().noCollision(this, box)) return i;
        }
        return -1;
    }

    /** Смотрим на центры блоков впереди: так лаз виден до того, как в него упрёшься. */
    protected void updatePosture() {
        int want = 0;
        if (!isInWater()) {
            want = Math.max(0, fit(getX(), getY(), getZ()));
            Path path = getNavigation().getPath();
            if (path != null && !path.isDone()) {
                for (int i = path.getNextNodeIndex(); i < Math.min(path.getNodeCount(), path.getNextNodeIndex() + 2); i++) {
                    BlockPos node = path.getNodePos(i);
                    if (node.distToCenterSqr(getX(), getY() + 0.5, getZ()) < 5)
                        want = Math.max(want, fit(node.getX() + 0.5, node.getY(), node.getZ() + 0.5));
                }
            } else {
                Vec3 f = Vec3.directionFromRotation(0, yBodyRot);
                BlockPos ahead = BlockPos.containing(getX() + f.x * 0.8, getY() + 0.1, getZ() + f.z * 0.8);
                if (getMoveControl().hasWanted()) want = Math.max(want, fit(ahead.getX() + 0.5, getY(), ahead.getZ() + 0.5));
            }
        }
        int now = entityData.get(POSTURE);
        if (want >= now) {
            standDelay = 0;
            if (want != now) entityData.set(POSTURE, want);
        } else if (++standDelay > 8 && fit(getX(), getY(), getZ()) <= want) {
            entityData.set(POSTURE, want);
            standDelay = 0;
        }
        if (posture() == 2 && tickCount % 9 == 0 && getDeltaMovement().horizontalDistanceSqr() > 0.002) play("crawl", 1F);
    }

    /** Идёт к цели; если пути нет (узкая щель), ползёт напрямик. */
    protected void chase(LivingEntity target, double speed) {
        if (tickCount % 5 == 0) {
            getNavigation().getNodeEvaluator().setCanOpenDoors(raged());
            getNavigation().moveTo(target, speed);
        }
        if (getNavigation().isDone() && distanceTo(target) < 10)
            getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), speed);
    }

    /** Злой открывает деревянные двери. */
    protected void openDoors(LivingEntity target) {
        if (!raged() || tickCount % 5 != 0) return;
        Vec3 to = target.position().subtract(position()).multiply(1, 0, 1).normalize();
        for (double reach = 0; reach <= 1.4; reach += 0.7) {
            BlockPos pos = BlockPos.containing(getX() + to.x * reach, getY() + 0.2, getZ() + to.z * reach);
            BlockState state = level().getBlockState(pos);
            if (state.is(BlockTags.WOODEN_DOORS) && state.getBlock() instanceof DoorBlock door && !state.getValue(DoorBlock.OPEN)) {
                door.setOpen(this, level(), state, pos, true);
                play("creak", 2F);
                triggerAnim("action", "attack");
                return;
            }
        }
    }

    /** Если между ним и целью стекло: стучит, оно трещит и разлетается. true = занят стеклом. */
    protected boolean smashGlass(LivingEntity target) {
        if (!level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return false;
        if (glass == null) {
            if (tickCount % 10 != 0) return false;
            for (double height : new double[]{0.5, 1.5, 2.4}) {
                if (height > getBbHeight()) continue;
                Vec3 from = position().add(0, height, 0), to = target.getEyePosition();
                if (from.distanceTo(to) > 3) to = from.add(to.subtract(from).normalize().scale(3));
                BlockHitResult hit = level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
                if (hit.getType() == HitResult.Type.BLOCK && Places.glass(level().getBlockState(hit.getBlockPos()))
                        && hit.getLocation().distanceTo(from) < 2.2) {
                    glass = hit.getBlockPos().immutable();
                    breaking = 0;
                    break;
                }
            }
            if (glass == null) return false;
        }
        BlockState state = level().getBlockState(glass);
        if (!Places.glass(state)) {
            stopSmashing();
            return false;
        }
        getNavigation().stop();
        turnTo(Vec3.atCenterOf(glass));
        setAnim("knock");
        breaking++;
        if (breaking % HIT_TICKS == 0) {
            SoundType sound = state.getSoundType();
            level().playSound(null, glass, sound.getHitSound(), getSoundSource(), 2F, 0.8F);
            play("knock_hard", 2F);
            level().destroyBlockProgress(getId(), glass, Math.min(9, breaking / HIT_TICKS * 9 / GLASS_HITS));
        }
        if (breaking >= GLASS_HITS * HIT_TICKS) {
            level().destroyBlock(glass, false, this);
            stopSmashing();
        }
        return true;
    }

    private void stopSmashing() {
        if (glass != null) level().destroyBlockProgress(getId(), glass, -1);
        glass = null;
        breaking = 0;
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide) stopSmashing();
        super.remove(reason);
    }
}
