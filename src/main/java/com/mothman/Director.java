package com.mothman;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Режиссёр: сам приводит существо к игроку, без призыва. */
@Mod.EventBusSubscriber(modid = MothmanMod.ID)
public class Director {
    private static class State {
        int wait;

        State(int wait) {
            this.wait = wait;
        }
    }

    private static final Map<UUID, State> STATES = new HashMap<>();

    /** День мира, начиная с 1. */
    static int day(Level level) {
        return (int) (level.getDayTime() / 24000L) + 1;
    }

    static boolean mayHunt(Level level) {
        return day(level) >= Config.HUNT_FROM_DAY.get();
    }

    /** Случайная пауза в тиках. С каждым днём чуть короче, ночью короче ещё. */
    private static int delay(ServerLevel level, RandomSource random) {
        int min = Config.DELAY_MIN.get() * 20;
        int max = Math.max(min, Config.DELAY_MAX.get() * 20);
        double k = Math.max(0.35, 1.0 - 0.07 * Math.max(0, day(level) - 2));
        if (level.isNight()) k *= 0.65;
        return (int) ((min + random.nextInt(max - min + 1)) * k);
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p)
            STATES.put(p.getUUID(), new State(delay(p.serverLevel(), p.getRandom())));
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        ServerLevel level = p.serverLevel();
        if (p.isSpectator() || !p.isAlive() || level.getDifficulty() == Difficulty.PEACEFUL || level.dimension() != Level.OVERWORLD) return;
        State s = STATES.computeIfAbsent(p.getUUID(), id -> new State(delay(level, p.getRandom())));
        if (--s.wait > 0) return;
        if (!level.getEntitiesOfClass(BaseMothman.class, p.getBoundingBox().inflate(96)).isEmpty()) {
            s.wait = 200;
            return;
        }
        if (day(level) <= Config.QUIET_DAYS.get()) {             // тихие дни: только далёкие странные звуки
            omen(p);
            s.wait = delay(level, p.getRandom());
        } else if (appear(p)) {
            BaseMothman.whisperTo(p, "drone", 1F);
            s.wait = delay(level, p.getRandom());
            if (level.isNight() && Home.near(p, 32)) s.wait = s.wait * 3 / 4;   // ночью у дома чаще
        } else s.wait = 100;
    }

    /** Случайная точка в кольце вокруг игрока. */
    private static Vec3 around(ServerPlayer p, double height) {
        double a = p.getRandom().nextDouble() * Math.PI * 2;
        double min = Config.RADIUS_MIN.get(), max = Math.max(min, Config.RADIUS_MAX.get());
        double r = min + p.getRandom().nextDouble() * (max - min);
        return p.position().add(Math.cos(a) * r, height, Math.sin(a) * r);
    }

    private static void omen(ServerPlayer p) {
        String name = p.getRandom().nextBoolean() ? "screech" : "flap";
        Vec3 at = around(p, 8);
        p.serverLevel().playSound(null, at.x, at.y, at.z, MothmanMod.SOUND.get(name).get(), SoundSource.HOSTILE, 2.5F, 0.8F);
    }

    private record Option(EntityType<? extends BaseMothman> type, int weight) {}

    private static boolean appear(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        BlockPos pos = p.blockPosition();
        boolean sky = level.canSeeSky(pos.above());
        boolean under = !sky && p.getY() < level.getSeaLevel() - 6 && level.getBrightness(LightLayer.SKY, pos) == 0;
        int day = day(level);
        // stage растёт по одному: 1 издали, 2 у дома, 3 наглее
        int stage = day - Config.QUIET_DAYS.get();
        boolean hunting = mayHunt(level) && BaseMothman.mortal(p);
        int rage = hunting ? Math.min(4, 1 + (day - Config.HUNT_FROM_DAY.get()) / 2) + (level.isNight() ? 1 : 0) : 0;
        List<Option> options = new ArrayList<>();
        if (under) {
            if (stage >= 3) options.add(new Option(MothmanMod.CAVE.get(), 8));
            options.add(new Option(MothmanMod.STALKER.get(), 1));
        } else if (!sky) {
            if (stage >= 2) {
                options.add(new Option(MothmanMod.WINDOW.get(), 4));
                options.add(new Option(MothmanMod.KNOCKER.get(), 3));
            }
            if (stage >= 3) options.add(new Option(MothmanMod.SCRATCHER.get(), 3));
            options.add(new Option(MothmanMod.STALKER.get(), 1));
        } else {
            options.add(new Option(MothmanMod.STALKER.get(), 4));
            options.add(new Option(MothmanMod.FLYER.get(), 3));
            if (stage >= 2) {
                options.add(new Option(MothmanMod.BUTCHER.get(), 2));
                options.add(new Option(MothmanMod.WINDOW.get(), 1));
                options.add(new Option(MothmanMod.KNOCKER.get(), 1));
            }
            if (rage > 0) {
                options.add(new Option(MothmanMod.HUNTER.get(), rage));
                options.add(new Option(MothmanMod.SKY_HUNTER.get(), rage));
            }
        }
        if (!under && stage >= 2 && Home.near(p, 32)) {          // он знает, где ты живёшь
            options.add(new Option(MothmanMod.WINDOW.get(), 5));
            options.add(new Option(MothmanMod.KNOCKER.get(), 5));
            if (stage >= 3) options.add(new Option(MothmanMod.SCRATCHER.get(), 4));
        }
        while (!options.isEmpty()) {
            int roll = p.getRandom().nextInt(options.stream().mapToInt(Option::weight).sum());
            int i = 0;
            while (roll >= options.get(i).weight()) roll -= options.get(i++).weight();
            BaseMothman m = summon(options.remove(i).type(), p, false);
            if (m != null) {
                m.natural = true;
                return true;
            }
        }
        return false;
    }

    private static BaseMothman add(EntityType<? extends BaseMothman> type, ServerPlayer p, Vec3 at) {
        BaseMothman m = type.create(p.level());
        if (m == null) return null;
        m.moveTo(at.x, at.y, at.z, 0, 0);
        m.turnTo(p.position());
        m.haunt(p);
        p.level().addFreshEntity(m);
        return m;
    }

    /** Создаёт обличье там, где ему положено. forced: по команде, даже если места нет. */
    static BaseMothman summon(EntityType<? extends BaseMothman> type, ServerPlayer p, boolean forced) {
        ServerLevel level = p.serverLevel();
        Vec3 near = p.position().add(Vec3.directionFromRotation(0, p.getYRot()).scale(6));
        if (type == MothmanMod.WINDOW.get() || type == MothmanMod.SCRATCHER.get() || type == MothmanMod.KNOCKER.get()) {
            Places.Spot spot = type == MothmanMod.KNOCKER.get() ? Places.door(level, p, p.getRandom()) : Places.window(level, p, p.getRandom());
            if (spot == null) return forced ? add(type, p, near) : null;
            BaseMothman m = add(type, p, Vec3.atCenterOf(spot.pos()));
            if (m instanceof WallMothman wall) wall.anchor(spot.pos(), spot.out());
            return m;
        }
        if (type == MothmanMod.CAVE.get()) {
            BlockPos ceiling = Places.ceiling(level, p, p.getRandom());
            if (ceiling == null) return forced ? add(type, p, near) : null;
            BaseMothman m = add(type, p, Vec3.atBottomCenterOf(ceiling.below(3)));
            if (m instanceof CaveMothman cave) cave.hangFrom(ceiling);
            return m;
        }
        if (type == MothmanMod.FLYER.get()) return add(type, p, around(p, 18));
        if (type == MothmanMod.SKY_HUNTER.get()) return add(type, p, around(p, 13));
        if (type == MothmanMod.BUTCHER.get()) {
            List<Animal> animals = level.getEntitiesOfClass(Animal.class, p.getBoundingBox().inflate(Config.RADIUS_MAX.get(), 12, Config.RADIUS_MAX.get()), ButcherMothman::fair);
            if (animals.isEmpty()) return forced ? add(type, p, near) : null;
            Animal prey = animals.get(p.getRandom().nextInt(animals.size()));
            for (int i = 0; i < 12; i++) {
                double a = p.getRandom().nextDouble() * Math.PI * 2;
                Vec3 at = prey.position().add(Math.cos(a) * 6, 0, Math.sin(a) * 6);
                if (level.noCollision(type.getDimensions().makeBoundingBox(at))) return add(type, p, at);
            }
            return add(type, p, prey.position().add(3, 0, 0));
        }
        double min = Config.RADIUS_MIN.get(), max = Math.max(min, Config.RADIUS_MAX.get());
        // сталкера стараемся поставить на виду, охотника где угодно
        Vec3 at = type == MothmanMod.STALKER.get() ? Places.ground(level, p, p.getRandom(), min, max, true) : null;
        if (at == null) at = Places.ground(level, p, p.getRandom(), min, max, false);
        if (at == null) return forced ? add(type, p, near) : null;
        return add(type, p, at);
    }
}
