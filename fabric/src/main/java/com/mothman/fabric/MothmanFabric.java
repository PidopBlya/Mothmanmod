package com.mothman.fabric;

import com.mothman.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import java.util.ArrayList;
import java.util.List;

public class MothmanFabric implements ModInitializer, Platform {
    public static final ResourceLocation SCARE = new ResourceLocation(MothmanMod.ID, "scare");
    public static final ResourceLocation ANGER = new ResourceLocation(MothmanMod.ID, "anger");

    @Override
    @SuppressWarnings("unchecked")
    public void onInitialize() {
        Platform.Holder.INSTANCE = this;
        Config.load(FabricLoader.getInstance().getConfigDir());
        MothmanMod.SOUND.forEach((n, s) -> Registry.register(BuiltInRegistries.SOUND_EVENT, new ResourceLocation(MothmanMod.ID, n), s));
        MothmanMod.createEntities((n, t) -> Registry.register(BuiltInRegistries.ENTITY_TYPE, new ResourceLocation(MothmanMod.ID, n), t));
        List<Item> eggs = new ArrayList<>();
        for (MothmanMod.Mob mob : MothmanMod.MOBS) {
            FabricDefaultAttributeRegistry.register(mob.type(), BaseMothman.attributes());
            eggs.add(Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(MothmanMod.ID, mob.name() + "_spawn_egg"),
                    new SpawnEggItem((net.minecraft.world.entity.EntityType<? extends Mob>) mob.type(), 0x151318, mob.color(), new Item.Properties())));
        }
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, new ResourceLocation(MothmanMod.ID, "tab"), FabricItemGroup.builder()
                .title(Component.translatable("itemGroup.mothman"))
                .icon(() -> new ItemStack(eggs.get(0)))
                .displayItems((params, out) -> eggs.forEach(out::accept)).build());

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            Hooks.serverTick(server);
            server.getPlayerList().getPlayers().forEach(Hooks::playerTick);
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> Hooks.login(handler.getPlayer()));
        // вызывается перед смертью, когда урон уже смертельный
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayer p) Hooks.death(p, source);
            return true;
        });
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
            if (player instanceof ServerPlayer p) Hooks.blockBroken(p, pos, state);
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> Hooks.commands(dispatcher));
    }

    @Override
    public void sendScare(ServerPlayer player, int variant) {
        FriendlyByteBuf buf = PacketByteBufs.create();
        buf.writeByte(variant);
        ServerPlayNetworking.send(player, SCARE, buf);
    }

    @Override
    public void sendAnger(ServerPlayer player, int anger, boolean raged) {
        FriendlyByteBuf buf = PacketByteBufs.create();
        buf.writeByte(anger);
        buf.writeBoolean(raged);
        ServerPlayNetworking.send(player, ANGER, buf);
    }
}
