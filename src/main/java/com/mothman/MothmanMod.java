package com.mothman;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Mod(MothmanMod.ID)
public class MothmanMod {
    public static final String ID = "mothman";
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, ID);
    static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    static final Map<String, RegistryObject<SoundEvent>> SOUND = new HashMap<>();
    static {
        for (String n : new String[]{"ambient", "whisper", "screech", "chase", "flap", "hurt", "death", "grab", "kill", "scare0", "scare1", "scare2", "scare3", "scare4",
                "steps", "steps_wood", "roof", "creak", "moan", "far_scream", "chitter", "rustle", "tap", "hiss", "hum",
                "knock", "knock_hard", "scratch", "heartbeat", "breath", "drone", "crawl", "swim"})
            SOUND.put(n, SOUNDS.register(n, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(ID, n))));
    }

    static final List<RegistryObject<Item>> EGGS = new ArrayList<>();
    static final List<RegistryObject<? extends EntityType<? extends BaseMothman>>> MOBS = new ArrayList<>();

    static final RegistryObject<EntityType<HunterMothman>> HUNTER = mob("hunter", HunterMothman::new, 0xE61200);
    static final RegistryObject<EntityType<StalkerMothman>> STALKER = mob("stalker", StalkerMothman::new, 0x5A5A66);
    static final RegistryObject<EntityType<FlyerMothman>> FLYER = mob("flyer", FlyerMothman::new, 0x4A6A9A);
    static final RegistryObject<EntityType<SkyHunterMothman>> SKY_HUNTER = mob("sky_hunter", SkyHunterMothman::new, 0x9A2A6A);
    static final RegistryObject<EntityType<WindowMothman>> WINDOW = mob("window", WindowMothman::new, 0x8ACCE0);
    static final RegistryObject<EntityType<ButcherMothman>> BUTCHER = mob("butcher", ButcherMothman::new, 0x6A0000);
    static final RegistryObject<EntityType<KnockerMothman>> KNOCKER = mob("knocker", KnockerMothman::new, 0x7A5030);
    static final RegistryObject<EntityType<ScratcherMothman>> SCRATCHER = mob("scratcher", ScratcherMothman::new, 0xC0B8A0);
    static final RegistryObject<EntityType<CaveMothman>> CAVE = mob("cave", CaveMothman::new, 0x2A3A2A);

    static final RegistryObject<CreativeModeTab> TAB = TABS.register("tab", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.mothman"))
            .icon(() -> new ItemStack(EGGS.get(0).get()))
            .displayItems((params, out) -> EGGS.forEach(egg -> out.accept(egg.get()))).build());

    private static <T extends BaseMothman> RegistryObject<EntityType<T>> mob(String name, EntityType.EntityFactory<T> factory, int color) {
        RegistryObject<EntityType<T>> type = ENTITIES.register(name, () -> EntityType.Builder.of(factory, MobCategory.MONSTER)
                .sized(0.8F, 2.9F).clientTrackingRange(10).updateInterval(1).build(name));
        MOBS.add(type);
        EGGS.add(ITEMS.register(name + "_spawn_egg", () -> new ForgeSpawnEggItem(type, 0x151318, color, new Item.Properties())));
        return type;
    }

    public MothmanMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITIES.register(bus);
        ITEMS.register(bus);
        SOUNDS.register(bus);
        TABS.register(bus);
        bus.addListener(this::attributes);
        Net.init();
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }

    private void attributes(EntityAttributeCreationEvent e) {
        MOBS.forEach(type -> e.put(type.get(), BaseMothman.attributes().build()));
    }
}
