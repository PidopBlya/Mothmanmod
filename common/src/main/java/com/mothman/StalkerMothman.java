package com.mothman;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** 2. Сталкинг: стоит поодаль, смотрит и исчезает. Не нападает. */
public class StalkerMothman extends GroundMothman {
    private int stare;

    public StalkerMothman(EntityType<? extends StalkerMothman> type, Level level) {
        super(type, level);
    }

    @Override
    protected boolean stalking() {
        return true;
    }

    @Override
    protected void act() {
        updatePosture();
        setAnim("auto_stalk");
        getNavigation().stop();
        Player p = victim();
        if (p == null) {
            vanish();
            return;
        }
        getLookControl().setLookAt(p, 30F, 30F);
        turnTo(p.position());
        if (level().players().stream().anyMatch(o -> !o.isSpectator() && watchedBy(o, 0.95, 48) && hasLineOfSight(o))
                && ++stare == 10) whisperTo(p, "whisper", 0.8F);
        if (time % 100 == 40) whisperTo(p, "breath", 0.6F);
        if (stare > 45 || distanceTo(p) < 8 || time > 400) vanish();
    }

    @Override
    protected void onAttacked(Player p) {
        vanish();
    }
}
