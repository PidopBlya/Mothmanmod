package com.mothman;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public class Net {
    public record Scare() {}
    static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(new ResourceLocation(MothmanMod.ID, "main"), () -> "1", "1"::equals, "1"::equals);

    static void init() {
        CHANNEL.registerMessage(0, Scare.class, (m, buf) -> {}, buf -> new Scare(), (m, ctx) -> {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Client.scare()));
            ctx.get().setPacketHandled(true);
        });
    }

    static void scare(ServerPlayer p) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Scare());
        p.playNotifySound(MothmanMod.SOUND.get("jumpscare").get(), SoundSource.HOSTILE, 1.5F, 1F);
    }
}
