package com.mothman.forge;

import com.mothman.MothmanMod;
import com.mothman.client.ClientMothman;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

public class ForgeClient {
    static void scare(int variant) {
        ClientMothman.scare(variant);
    }

    static void anger(int anger, boolean raged) {
        ClientMothman.anger(anger, raged);
    }

    @Mod.EventBusSubscriber(modid = MothmanMod.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class ModBus {
        @SubscribeEvent
        public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
            MothmanMod.MOBS.forEach(m -> e.registerEntityRenderer(m.type(),
                    ctx -> new ClientMothman.Renderer<>(ctx, ClientMothman.scale(m.type()))));
        }

        @SubscribeEvent
        public static void overlays(RegisterGuiOverlaysEvent e) {
            e.registerAboveAll("dread", (gui, g, partial, w, h) -> ClientMothman.hud(g, w, h));
        }
    }

    @Mod.EventBusSubscriber(modid = MothmanMod.ID, value = Dist.CLIENT)
    public static class GameBus {
        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent e) {
            if (e.phase == TickEvent.Phase.END) ClientMothman.tick();
        }

        @SubscribeEvent
        public static void screen(ScreenEvent.Render.Post e) {
            ClientMothman.screamer(e.getGuiGraphics(), e.getScreen().width, e.getScreen().height);
        }

        @SubscribeEvent
        public static void fog(ViewportEvent.RenderFog e) {
            float dread = ClientMothman.dread;
            if (dread < 0.03F) return;
            e.setNearPlaneDistance(Mth.lerp(dread, e.getNearPlaneDistance(), 3F));
            e.setFarPlaneDistance(Mth.lerp(dread, e.getFarPlaneDistance(), 34F));
            e.setCanceled(true);
        }

        @SubscribeEvent
        public static void fogColour(ViewportEvent.ComputeFogColor e) {
            float dread = ClientMothman.dread;
            if (dread < 0.03F) return;
            float k = 1F - 0.8F * dread;
            e.setRed(e.getRed() * k + 0.03F * dread);
            e.setGreen(e.getGreen() * k);
            e.setBlue(e.getBlue() * k);
        }
    }
}
