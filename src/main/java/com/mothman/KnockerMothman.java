package com.mothman;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** 7. Стук в дверь: тихо стучит, ждёт, потом колотит. Открывать не стоит. */
public class KnockerMothman extends WallMothman {
    private int gone;

    public KnockerMothman(EntityType<? extends KnockerMothman> type, Level level) {
        super(type, level);
    }

    @Override
    protected Vec3 standAt(BlockPos pos, Direction outward) {
        BlockState state = level().getBlockState(pos);
        Vec3 centre = new Vec3(pos.getX() + 0.5, pos.getY() - 0.15, pos.getZ() + 0.5);
        double surface = 0.1;
        if (state.getBlock() instanceof DoorBlock) {
            Direction facing = state.getValue(DoorBlock.FACING);
            centre = centre.subtract(Vec3.atLowerCornerOf(facing.getNormal()).scale(0.406));
        }
        return centre.add(Vec3.atLowerCornerOf(outward.getNormal()).scale(surface + 1.45));
    }

    @Override
    protected boolean find(Player p) {
        Places.Spot s = Places.door(level(), p, random);
        if (s != null) anchor(s.pos(), s.out());
        return s != null;
    }

    @Override
    protected void haunting(Player p) {
        if (gone > 0) {
            if (--gone == 0) {
                if (mortal(p) && random.nextBoolean()) becomeHunter(p);
                else vanish();
            }
            return;
        }
        BlockState state = level().getBlockState(spot);
        if (!(state.getBlock() instanceof DoorBlock) || state.getValue(DoorBlock.OPEN)) {
            setAnim("auto");
            scream(p);
            scare(p);
            gone = 16;
            return;
        }
        // 0-59 тихий стук, 60-159 тишина, 160-231 удары, 232-319 тишина
        boolean soft = time < 60, hard = time >= 160 && time < 232;
        setAnim(soft || hard ? "knock" : "wait_door");
        if (soft || hard) {
            int beat = ((hard ? time - 160 : time) - 4) % 24;
            if (beat == 5 || beat == 10 || beat == 15) play(hard ? "knock_hard" : "knock", hard ? 3F : 1.6F);
        }
        if (time == 110 || time == 260) play("breath", 1.5F);
        if (time == 285 && wantsIn()) {                             // затихло... и дверь открывается
            ((DoorBlock) state.getBlock()).setOpen(this, level(), state, spot, true);
            if (enter(p)) return;
        }
        if (time > 320) {
            whisperTo(p, "whisper", 1F);
            vanish();
        }
    }
}
