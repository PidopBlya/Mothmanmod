package com.mothman;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Звуки вокруг игрока: шаги, крыша, скрип, далёкие крики. Зависят от того, где он. */
@Mod.EventBusSubscriber(modid = MothmanMod.ID)
public class Ambience {
    private static final Map<UUID, Integer> WAIT = new HashMap<>();

    private static final String[] CAVE = {"chitter", "moan", "steps", "breath", "hiss", "hum", "flap"};
    private static final String[] INDOOR = {"creak", "roof", "tap", "steps_wood", "whisper", "breath", "hum", "scratch"};
    private static final String[] NIGHT = {"far_scream", "rustle", "flap", "steps", "moan", "chitter", "whisper", "ambient", "hiss"};
    private static final String[] DAY = {"far_scream", "rustle", "flap", "moan"};

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        ServerLevel level = p.serverLevel();
        if (p.isSpectator() || level.getDifficulty() == Difficulty.PEACEFUL || level.dimension() != Level.OVERWORLD) return;
        int wait = WAIT.getOrDefault(p.getUUID(), 600) - 1;
        if (wait <= 0) {
            play(p);
            // с каждым днём чуть чаще: от 30-70 секунд до 12-28
            double k = Math.max(0.4, 1.0 - 0.07 * (Director.day(level) - 1));
            if (level.isNight()) k *= 0.75;
            wait = (int) ((600 + p.getRandom().nextInt(800)) * k);
        }
        WAIT.put(p.getUUID(), wait);
    }

    private static void play(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        BlockPos pos = p.blockPosition();
        boolean sky = level.canSeeSky(pos.above());
        boolean cave = !sky && p.getY() < level.getSeaLevel() - 6 && level.getBrightness(LightLayer.SKY, pos) == 0;
        String[] set = cave ? CAVE : !sky ? INDOOR : level.isNight() ? NIGHT : DAY;
        String name = set[p.getRandom().nextInt(set.length)];
        double a = p.getRandom().nextDouble() * Math.PI * 2;
        double r = name.equals("far_scream") ? 14 : 5 + p.getRandom().nextDouble() * 5;
        double height = name.equals("roof") ? 4 : 1;
        if (name.equals("roof")) r = 1.5;
        Vec3 at = p.position().add(Math.cos(a) * r, height, Math.sin(a) * r);
        level.playSound(null, at.x, at.y, at.z, MothmanMod.SOUND.get(name).get(), SoundSource.HOSTILE,
                1.3F, 0.85F + p.getRandom().nextFloat() * 0.25F);
    }
}
