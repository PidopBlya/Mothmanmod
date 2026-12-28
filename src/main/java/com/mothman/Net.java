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
    public record Scare(int variant) {}

    static final int VARIANTS = 5;
    static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(new ResourceLocation(MothmanMod.ID, "main"), () -> "2", "2"::equals, "2"::equals);

    static void init() {
        CHANNEL.registerMessage(0, Scare.class, (m, buf) -> buf.writeByte(m.variant()), buf -> new Scare(buf.readByte()), (m, ctx) -> {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Client.scare(m.variant())));
            ctx.get().setPacketHandled(true);
        });
    }

    static void scare(ServerPlayer p) {
        // один и тот же скример два раза подряд не показываем
        int last = p.getPersistentData().getInt("mothmanScare");
        int v = (last + 1 + p.getRandom().nextInt(VARIANTS - 1)) % VARIANTS;
        p.getPersistentData().putInt("mothmanScare", v);
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Scare(v));
        p.playNotifySound(MothmanMod.SOUND.get("scare" + v).get(), SoundSource.HOSTILE, 1.5F, 1F);
    }
}
