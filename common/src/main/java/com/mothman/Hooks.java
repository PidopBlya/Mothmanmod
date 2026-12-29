package com.mothman;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Общие обработчики событий: загрузчики только пересылают их сюда. */
public final class Hooks {
    public static void serverTick(MinecraftServer server) {
        Data.clock(server);
        Anger.tick(server);
    }

    public static void playerTick(ServerPlayer p) {
        Director.tick(p);
        Home.tick(p);
        Ambience.tick(p);
    }

    public static void login(ServerPlayer p) {
        Director.login(p);
    }

    /** Скример показывается только после смерти от существа. */
    public static void death(ServerPlayer p, DamageSource source) {
        Entity killer = source.getEntity() instanceof BaseMothman ? source.getEntity() : p.getKillCredit();
        if (!(killer instanceof BaseMothman)) return;
        BaseMothman.playerKilled(p, killer);
        int variant = p.getRandom().nextInt(MothmanMod.SCARE_VARIANTS);
        Platform.Holder.INSTANCE.sendScare(p, variant);
        p.playNotifySound(MothmanMod.SOUND.get("scare" + variant), net.minecraft.sounds.SoundSource.HOSTILE, 1.5F, 1F);
    }

    public static void blockBroken(ServerPlayer p, BlockPos pos, BlockState state) {
        Anger.broke(p, pos, state);
    }

    /** true: игрока держат, слезть нельзя. */
    public static boolean blockDismount(Player p, Entity vehicle) {
        return !p.level().isClientSide && p.isAlive() && vehicle instanceof BaseMothman m && m.isAlive() && m.tryEscape(p);
    }

    public static void commands(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("mothman").requires(s -> s.hasPermission(2));
        LiteralArgumentBuilder<CommandSourceStack> spawn = Commands.literal("spawn");
        for (MothmanMod.Mob mob : MothmanMod.MOBS) {
            spawn.then(Commands.literal(mob.name()).executes(ctx ->
                    Director.summon(mob.type(), ctx.getSource().getPlayerOrException(), true) != null ? 1 : 0));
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
        root.then(Commands.literal("anger").then(Commands.argument("value", IntegerArgumentType.integer(0, 100)).executes(ctx -> {
            MinecraftServer server = ctx.getSource().getServer();
            Anger.calm(server);
            int value = IntegerArgumentType.getInteger(ctx, "value");
            Anger.add(server, value);
            return value;
        })));
        root.then(Commands.literal("day").then(Commands.argument("value", IntegerArgumentType.integer(1, 1000)).executes(ctx -> {
            int value = IntegerArgumentType.getInteger(ctx, "value");
            Data.get(ctx.getSource().getServer()).setDay(value);
            Director.reset();
            return value;
        })));
        root.then(Commands.literal("status").executes(ctx -> {
            var level = ctx.getSource().getLevel();
            int day = Director.day(level);
            String state = Anger.raged(level) ? "hunting_raged" : Director.mayHunt(level) ? "охотится" : "пока не нападает сам";
            var player = ctx.getSource().getPlayer();
            String next = player == null ? "" : ", следующая попытка прийти через " + Director.secondsLeft(player) + " с";
            ctx.getSource().sendSuccess(() -> Component.literal("Mothman: день " + day + ", " + state
                    + ", злость " + Anger.value(ctx.getSource().getServer()) + "/100" + next), false);
            return day;
        }));
        dispatcher.register(root);
    }
}
