package com.mothman;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Ходит по земле: пригибается в проходах высотой 2 блока и ползёт в лазах высотой 1. */
public abstract class GroundMothman extends BaseMothman {
    private static final float[] HEIGHTS = {2.9F, 1.9F, 0.9F};
    private static final EntityDataAccessor<Integer> POSTURE = SynchedEntityData.defineId(GroundMothman.class, EntityDataSerializers.INT);
    private int standDelay;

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
                        entityHeight = 1;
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
        return EntityDimensions.scalable(0.8F, HEIGHTS[entityData.get(POSTURE)]);
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions size) {
        return size.height * 0.85F;
    }

    @Override
    protected int posture() {
        return entityData.get(POSTURE);
    }

    private int fit(Vec3 offset) {
        for (int i = 0; i < 3; i++) {
            AABB box = new AABB(getX() - 0.39, getY() + 0.05, getZ() - 0.39, getX() + 0.39, getY() + HEIGHTS[i], getZ() + 0.39).move(offset);
            if (level().noCollision(this, box)) return i;
        }
        return -1;
    }

    protected void updatePosture() {
        int want = 0;
        if (!isInWater()) {
            want = Math.max(0, fit(Vec3.ZERO));
            Path path = getNavigation().getPath();
            if (path != null && !path.isDone()) {
                Vec3 dir = path.getNextEntityPos(this).subtract(position()).multiply(1, 0, 1);
                if (dir.lengthSqr() > 0.01) want = Math.max(want, fit(dir.normalize().scale(0.8)));
            }
        }
        int now = entityData.get(POSTURE);
        if (want >= now) {
            standDelay = 0;
            if (want != now) entityData.set(POSTURE, want);
        } else if (++standDelay > 8 && fit(Vec3.ZERO) <= want) {
            entityData.set(POSTURE, want);
            standDelay = 0;
        }
        if (posture() == 2 && tickCount % 9 == 0 && getDeltaMovement().horizontalDistanceSqr() > 0.002) play("crawl", 1F);
    }
}
