package com.mothman;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** 8. Скрежет окна: тянет когти по стеклу и иногда выбивает его. */
public class ScratcherMothman extends WallMothman {
    public ScratcherMothman(EntityType<? extends ScratcherMothman> type, Level level) {
        super(type, level);
    }

    @Override
    protected Vec3 standAt(BlockPos pos, Direction outward) {
        return new Vec3(pos.getX() + 0.5, pos.getY() - 1.15, pos.getZ() + 0.5).add(Vec3.atLowerCornerOf(outward.getNormal()).scale(1.2));
    }

    @Override
    protected boolean find(Player p) {
        Places.Spot s = Places.window(level(), p, random);
        if (s != null) anchor(s.pos(), s.out());
        return s != null;
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide && spot != null) level().destroyBlockProgress(getId(), spot, -1);
        super.remove(reason);
    }

    @Override
    protected void haunting(Player p) {
        setAnim("scratch");
        BlockState glass = level().getBlockState(spot);
        if (glass.isAir()) {
            scream(p);
            vanish();
            return;
        }
        if (time % 40 == 6) {
            play("scratch", 2F);
            if (level() instanceof ServerLevel s)
                s.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, glass),
                        spot.getX() + 0.5, spot.getY() + 0.7, spot.getZ() + 0.5, 8, 0.15, 0.25, 0.15, 0.01);
        }
        if (distanceTo(p) < 2.2) {
            scream(p);
            vanish();
        } else if (time > 140) {
            // стучит по стеклу: трещины растут, потом оно разлетается
            if (time == 141 && !(wantsIn() && level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING))) {
                whisperTo(p, "whisper", 1F);
                vanish();
                return;
            }
            setAnim("knock");
            if (time % 10 == 0) {
                level().playSound(null, spot, glass.getSoundType().getHitSound(), getSoundSource(), 2F, 0.8F);
                play("knock_hard", 2F);
                level().destroyBlockProgress(getId(), spot, Math.min(9, (time - 140) / 8));
            }
            if (time >= 210) {
                level().destroyBlockProgress(getId(), spot, -1);
                level().destroyBlock(spot, false, this);
                if (enter(p)) return;
                scream(p);
                vanish();
            }
        }
    }
}
