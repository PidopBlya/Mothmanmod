package com.mothman.fabric;

import com.mothman.MothmanMod;
import com.mothman.client.ClientMothman;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;

public class MothmanFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        MothmanMod.MOBS.forEach(m -> EntityRendererRegistry.register(m.type(),
                ctx -> new ClientMothman.Renderer<>(ctx, ClientMothman.scale(m.type()))));
        ClientPlayNetworking.registerGlobalReceiver(MothmanFabric.SCARE, (client, handler, buf, sender) -> {
            int variant = buf.readByte();
            client.execute(() -> ClientMothman.scare(variant));
        });
        ClientPlayNetworking.registerGlobalReceiver(MothmanFabric.ANGER, (client, handler, buf, sender) -> {
            int anger = buf.readByte();
            boolean raged = buf.readBoolean();
            client.execute(() -> ClientMothman.anger(anger, raged));
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> ClientMothman.tick());
        HudRenderCallback.EVENT.register((g, partial) ->
                ClientMothman.hud(g, g.guiWidth(), g.guiHeight()));
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) ->
                ScreenEvents.afterRender(screen).register((s, g, mouseX, mouseY, delta) -> ClientMothman.screamer(g, s.width, s.height)));
    }
}
