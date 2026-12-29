package com.mothman;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** 9. Пещерная охота: висит под потолком, как летучая мышь, потом падает и гонится. */
public class CaveMothman extends HunterMothman {
    private enum Phase { HANG, DROP, HUNT }
    private Phase phase = Phase.HANG;
    private BlockPos ceiling;

    public CaveMothman(EntityType<? extends CaveMothman> type, Level level) {
        super(type, level);
    }

    public void hangFrom(BlockPos block) {
        ceiling = block;
        setNoGravity(true);
        moveTo(block.getX() + 0.5, block.getY() - 2.9, block.getZ() + 0.5, getYRot(), 0);
    }

    @Override
    protected int lifetime() {
        return switch (phase) {
            case HANG -> 20 * 300;
            case DROP -> Integer.MAX_VALUE;
            case HUNT -> super.lifetime();
        };
    }

    @Override
    protected boolean hunting() {
        return phase == Phase.HUNT;
    }

    @Override
    protected void act() {
        if (phase == Phase.HUNT) {
            super.act();
            return;
        }
        Player p = victim();
        if (phase == Phase.DROP) {
            if (time > 18) startHunt();
            return;
        }
        if (ceiling == null) {                                   // призван яйцом: ищем потолок над собой
            BlockPos.MutableBlockPos up = blockPosition().mutable().move(0, 3, 0);
            for (int i = 0; i < 12 && level().getBlockState(up).isAir(); i++) up.move(0, 1, 0);
            if (!level().getBlockState(up).isAir()) hangFrom(up.immutable());
            else startHunt();
            return;
        }
        setPos(ceiling.getX() + 0.5, ceiling.getY() - 2.9, ceiling.getZ() + 0.5);
        setDeltaMovement(Vec3.ZERO);
        if (p != null) turnTo(p.position());
        boolean near = p != null && distanceTo(p) < 13;
        setAnim(near ? "hang_look" : "hang");
        if (near && time % 70 == 1) play("ambient", 1.2F);
        // мимо крадущегося не срывается, пока тот не окажется прямо под ним
        boolean noticed = mortal(p) && hasLineOfSight(p) && distanceTo(p) < (p.isCrouching() ? 3 : 6.5);
        if (level().getBlockState(ceiling).isAir() || noticed) release(p);
    }

    private void startHunt() {
        phase = Phase.HUNT;
    }

    private void release(Player p) {
        if (phase != Phase.HANG) return;
        phase = Phase.DROP;
        time = 0;
        setNoGravity(false);
        setAnim("drop");
        scream(p);
    }

    @Override
    protected void onRage(Player p) {}

    @Override
    boolean canFly() {
        return false;
    }

    @Override
    void hear(Player p) {
        super.hear(p);
        if (mortal(p)) release(p);
    }

    @Override
    protected void onAttacked(Player p) {
        victim = p;
        release(p);
    }
}
