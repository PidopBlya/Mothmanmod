package com.mothman;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = MothmanMod.ID)
public class Events {
    /** Shift во время полёта не отпускает сразу, а считается попыткой вырваться. */
    @SubscribeEvent
    public static void mount(EntityMountEvent e) {
        if (!e.getLevel().isClientSide && e.isDismounting() && e.getEntityBeingMounted() instanceof SkyHunterMothman m
                && e.getEntityMounting() instanceof Player p && p.isAlive() && m.isAlive() && m.carrying()) {
            m.struggle(1);
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent e) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("mothman").requires(s -> s.hasPermission(2));
        LiteralArgumentBuilder<CommandSourceStack> spawn = Commands.literal("spawn");
        for (RegistryObject<? extends EntityType<? extends BaseMothman>> type : MothmanMod.MOBS) {
            spawn.then(Commands.literal(type.getId().getPath()).executes(ctx -> {
                ServerPlayer p = ctx.getSource().getPlayerOrException();
                return Director.summon(type.get(), p, true) != null ? 1 : 0;
            }));
        }
        root.then(spawn);
        root.then(Commands.literal("clear").executes(ctx -> {
            ServerPlayer p = ctx.getSource().getPlayerOrException();
            var all = p.serverLevel().getEntitiesOfClass(BaseMothman.class, new AABB(p.blockPosition()).inflate(256));
            all.forEach(m -> {
                m.ejectPassengers();
                m.discard();
            });
            return all.size();
        }));
        root.then(Commands.literal("status").executes(ctx -> {
            var level = ctx.getSource().getLevel();
            int day = Director.day(level);
            ctx.getSource().sendSuccess(() -> Component.literal("Mothman: день " + day
                    + (Director.mayHunt(level) ? ", охотится" : ", пока не нападает сам")), false);
            var player = ctx.getSource().getPlayer();
            if (player != null) {
                var homes = Home.known(player);
                ctx.getSource().sendSuccess(() -> Component.literal(homes.isEmpty() ? "Дом пока не найден"
                        : "Знает твой дом: " + homes.stream().map(h -> h.toShortString()).toList()), false);
            }
            return day;
        }));
        e.getDispatcher().register(root);
    }
}
