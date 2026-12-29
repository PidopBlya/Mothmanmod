package com.mothman.forge;

import com.mothman.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegisterEvent;
import java.util.ArrayList;
import java.util.List;

@Mod(MothmanMod.ID)
public class MothmanForge implements Platform {
    private record Scare(int variant) {}
    private record AngerMsg(int anger, boolean raged) {}

    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(MothmanMod.ID, "main"), () -> "3", "3"::equals, "3"::equals);
    private final List<Item> eggs = new ArrayList<>();

    public MothmanForge() {
        Platform.Holder.INSTANCE = this;
        Config.load(FMLPaths.CONFIGDIR.get());
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        bus.addListener(this::register);
        bus.addListener(this::attributes);

        CHANNEL.registerMessage(0, Scare.class, (m, buf) -> buf.writeByte(m.variant()), buf -> new Scare(buf.readByte()), (m, ctx) -> {
            ctx.get().enqueueWork(() -> ForgeClient.scare(m.variant()));
            ctx.get().setPacketHandled(true);
        });
        CHANNEL.registerMessage(1, AngerMsg.class, (m, buf) -> {
            buf.writeByte(m.anger());
            buf.writeBoolean(m.raged());
        }, buf -> new AngerMsg(buf.readByte(), buf.readBoolean()), (m, ctx) -> {
            ctx.get().enqueueWork(() -> ForgeClient.anger(m.anger(), m.raged()));
            ctx.get().setPacketHandled(true);
        });

        var events = MinecraftForge.EVENT_BUS;
        events.addListener((TickEvent.ServerTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END) Hooks.serverTick(e.getServer());
        });
        events.addListener((TickEvent.PlayerTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END && e.player instanceof ServerPlayer p) Hooks.playerTick(p);
        });
        events.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) Hooks.login(p);
        });
        events.addListener(EventPriority.LOWEST, (LivingDeathEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) Hooks.death(p, e.getSource());
        });
        events.addListener(EventPriority.LOWEST, (BlockEvent.BreakEvent e) -> {
            if (e.getPlayer() instanceof ServerPlayer p) Hooks.blockBroken(p, e.getPos(), e.getState());
        });
        events.addListener((EntityMountEvent e) -> {
            if (e.isDismounting() && e.getEntityMounting() instanceof net.minecraft.world.entity.player.Player p
                    && Hooks.blockDismount(p, e.getEntityBeingMounted())) e.setCanceled(true);
        });
        events.addListener((RegisterCommandsEvent e) -> Hooks.commands(e.getDispatcher()));
    }

    /** Forge регистрирует предметы раньше существ, поэтому яйца берут тип «лениво». */
    private void register(RegisterEvent event) {
        event.register(ForgeRegistries.Keys.SOUND_EVENTS, h ->
                MothmanMod.SOUND.forEach((n, s) -> h.register(new ResourceLocation(MothmanMod.ID, n), s)));
        event.register(ForgeRegistries.Keys.ENTITY_TYPES, h ->
                MothmanMod.createEntities((n, t) -> h.register(new ResourceLocation(MothmanMod.ID, n), t)));
        event.register(ForgeRegistries.Keys.ITEMS, h -> {
            String[] names = {"hunter", "stalker", "flyer", "sky_hunter", "window", "butcher", "knocker", "scratcher", "cave"};
            int[] colors = {0xE61200, 0x5A5A66, 0x4A6A9A, 0x9A2A6A, 0x8ACCE0, 0x6A0000, 0x7A5030, 0xC0B8A0, 0x2A3A2A};
            for (int i = 0; i < names.length; i++) {
                String name = names[i];
                Item egg = new ForgeSpawnEggItem(() -> MothmanMod.MOBS.stream().filter(m -> m.name().equals(name)).findFirst().orElseThrow().type(),
                        0x151318, colors[i], new Item.Properties());
                eggs.add(egg);
                h.register(new ResourceLocation(MothmanMod.ID, name + "_spawn_egg"), egg);
            }
        });
        event.register(Registries.CREATIVE_MODE_TAB, h -> h.register(new ResourceLocation(MothmanMod.ID, "tab"),
                CreativeModeTab.builder()
                        .title(Component.translatable("itemGroup.mothman"))
                        .icon(() -> new ItemStack(eggs.get(0)))
                        .displayItems((params, out) -> eggs.forEach(out::accept)).build()));
    }

    private void attributes(EntityAttributeCreationEvent e) {
        MothmanMod.MOBS.forEach(m -> e.put(m.type(), BaseMothman.attributes().build()));
    }

    @Override
    public void sendScare(ServerPlayer player, int variant) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Scare(variant));
    }

    @Override
    public void sendAnger(ServerPlayer player, int anger, boolean raged) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new AngerMsg(anger, raged));
    }
}
