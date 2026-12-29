package com.mothman;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/** Общий список того, что регистрирует мод. */
public final class MothmanMod {
    public static final String ID = "mothman";
    public static final int SCARE_VARIANTS = 5;

    public static final Map<String, SoundEvent> SOUND = new LinkedHashMap<>();
    static {
        for (String n : new String[]{"ambient", "whisper", "screech", "chase", "flap", "hurt", "death", "grab", "kill", "scare0", "scare1", "scare2", "scare3", "scare4",
                "steps", "steps_wood", "roof", "creak", "moan", "far_scream", "chitter", "rustle", "tap", "hiss", "hum",
                "knock", "knock_hard", "scratch", "heartbeat", "breath", "drone", "crawl", "swim"})
            SOUND.put(n, SoundEvent.createVariableRangeEvent(new ResourceLocation(ID, n)));
    }

    public record Mob(String name, EntityType<? extends BaseMothman> type, int color) {}

    public static final List<Mob> MOBS = new ArrayList<>();

    public static EntityType<HunterMothman> HUNTER;
    public static EntityType<StalkerMothman> STALKER;
    public static EntityType<FlyerMothman> FLYER;
    public static EntityType<SkyHunterMothman> SKY_HUNTER;
    public static EntityType<WindowMothman> WINDOW;
    public static EntityType<ButcherMothman> BUTCHER;
    public static EntityType<KnockerMothman> KNOCKER;
    public static EntityType<ScratcherMothman> SCRATCHER;
    public static EntityType<CaveMothman> CAVE;

    public static void createEntities(BiConsumer<String, EntityType<?>> register) {
        HUNTER = mob(register, "hunter", HunterMothman::new, 0xE61200);
        STALKER = mob(register, "stalker", StalkerMothman::new, 0x5A5A66);
        FLYER = mob(register, "flyer", FlyerMothman::new, 0x4A6A9A);
        SKY_HUNTER = mob(register, "sky_hunter", SkyHunterMothman::new, 0x9A2A6A);
        WINDOW = mob(register, "window", WindowMothman::new, 0x8ACCE0);
        BUTCHER = mob(register, "butcher", ButcherMothman::new, 0x6A0000);
        KNOCKER = mob(register, "knocker", KnockerMothman::new, 0x7A5030);
        SCRATCHER = mob(register, "scratcher", ScratcherMothman::new, 0xC0B8A0);
        CAVE = mob(register, "cave", CaveMothman::new, 0x2A3A2A);
    }

    private static <T extends BaseMothman> EntityType<T> mob(BiConsumer<String, EntityType<?>> register, String name,
                                                            EntityType.EntityFactory<T> factory, int color) {
        EntityType<T> type = EntityType.Builder.of(factory, MobCategory.MONSTER)
                .sized(0.6F, 2.9F).clientTrackingRange(10).updateInterval(1).build(name);
        register.accept(name, type);
        MOBS.add(new Mob(name, type, color));
        return type;
    }
}
