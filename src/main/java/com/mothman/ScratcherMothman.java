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
            scare(p);
            vanish();
        } else if (time > 200) {
            if (mortal(p) && random.nextInt(3) == 0 && level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
                level().destroyBlock(spot, false);
                scream(p);
                scare(p);
            } else whisperTo(p, "whisper", 1F);
            vanish();
        }
    }
}
