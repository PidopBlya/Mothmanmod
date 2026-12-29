package com.mothman.client;

import com.mothman.BaseMothman;
import com.mothman.MothmanMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.model.data.EntityModelData;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** Клиентская часть: модель, туман, шкала злости и скример после смерти. */
public final class ClientMothman {
    private static final int SCARE_TICKS = 40;
    private static int scare, variant, heart, drone, anger;
    private static boolean raged;
    /** насколько близко существо: 0..1 */
    public static float dread;

    public static void scare(int which) {
        scare = SCARE_TICKS;
        variant = Math.floorMod(which, MothmanMod.SCARE_VARIANTS);
    }

    public static void anger(int value, boolean rage) {
        anger = value;
        raged = rage;
    }

    public static float scale(EntityType<?> type) {
        if (type == MothmanMod.FLYER) return 1.3F;
        if (type == MothmanMod.SKY_HUNTER) return 1.05F;
        if (type == MothmanMod.WINDOW || type == MothmanMod.SCRATCHER) return 0.8F;
        if (type == MothmanMod.KNOCKER) return 0.85F;
        if (type == MothmanMod.CAVE) return 0.9F;
        return 0.95F;
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            dread = 0;
            scare = 0;
            anger = 0;
            raged = false;
            return;
        }
        if (mc.isPaused()) return;
        if (scare > 0) scare--;
        float target = 0;
        if (mc.player.isAlive())
            for (Entity entity : mc.level.entitiesForRendering())
                if (entity instanceof BaseMothman m) target = Math.max(target, Mth.clamp(1F - (mc.player.distanceTo(m) - 6F) / 34F, 0F, 1F));
        dread += (target - dread) * 0.04F;
        if (heart > 0) heart--;
        if (drone > 0) drone--;
        if (dread > 0.35F && heart == 0) {
            mc.player.playSound(MothmanMod.SOUND.get("heartbeat"), dread, 1F);
            heart = (int) (34 - 22 * dread);
        }
        if (dread > 0.15F && drone == 0) {
            mc.player.playSound(MothmanMod.SOUND.get("drone"), 0.6F, 1F);
            drone = 170;
        }
    }

    /** Темнота по краям и шкала злости. */
    public static void hud(GuiGraphics g, int w, int h) {
        if (dread > 0.05F) {
            int edge = (int) (dread * 190) << 24;
            g.fillGradient(0, 0, w, h / 3, edge, 0);
            g.fillGradient(0, h - h / 3, w, h, 0, edge);
        }
        Minecraft mc = Minecraft.getInstance();
        if ((anger > 0 || raged) && !mc.options.hideGui) {
            int width = 100, x = w / 2 - width / 2, y = 14;
            g.fill(x - 1, y - 1, x + width + 1, y + 6, 0xC0000000);
            int colour = raged && (System.currentTimeMillis() / 200) % 2 == 0 ? 0xFFFF3030 : 0xFFA00000;
            g.fill(x, y, x + (raged ? width : anger), y + 5, colour);
            Component label = Component.translatable(raged ? "hud.mothman.raged" : "hud.mothman.anger");
            g.drawCenteredString(mc.font, label, w / 2, y - 11, raged ? 0xFF5050 : 0xC0C0C0);
        }
        if (mc.screen == null) screamer(g, w, h);
    }

    /** Рисуется и поверх экрана смерти. */
    public static void screamer(GuiGraphics g, int w, int h) {
        if (scare <= 0) return;
        // 16 кадров на листе 4x4; в конце дёргается на последних четырёх
        int age = SCARE_TICKS - scare;
        int frame = age < 16 ? age : 12 + age % 4;
        int size = (int) (Math.max(w, h) * (0.95 + age * 0.006));
        int shake = age > 9 ? 9 : 2;
        int sx = (int) ((Math.random() - 0.5) * shake * 2), sy = (int) ((Math.random() - 0.5) * shake * 2);
        g.pose().pushPose();
        g.pose().translate(0, 0, 500);
        g.fill(0, 0, w, h, 0xF4000000);
        g.blit(new ResourceLocation(MothmanMod.ID, "textures/gui/screamer" + variant + ".png"),
                (w - size) / 2 + sx, (h - size) / 2 + sy, size, size,
                (frame % 4) * 256F, (frame / 4) * 256F, 256, 256, 1024, 1024);
        if (age > 9 && scare % 4 < 2) g.fill(0, 0, w, h, 0x30FF0000);
        g.pose().popPose();
    }

    static class Model<T extends BaseMothman> extends DefaultedEntityGeoModel<T> {
        Model() {
            super(new ResourceLocation(MothmanMod.ID, "mothman"));
        }

        @Override
        public void setCustomAnimations(T entity, long id, AnimationState<T> state) {
            CoreGeoBone neck = getAnimationProcessor().getBone("neck");
            EntityModelData data = state.getData(DataTickets.ENTITY_MODEL_DATA);
            if (neck == null || data == null) return;
            boolean free = entity.anim().startsWith("auto");
            neck.setRotX(free ? Mth.clamp(data.headPitch(), -35F, 35F) * Mth.DEG_TO_RAD : 0);
            neck.setRotY(free ? Mth.clamp(data.netHeadYaw(), -70F, 70F) * Mth.DEG_TO_RAD : 0);
        }
    }

    public static class Renderer<T extends BaseMothman> extends GeoEntityRenderer<T> {
        public Renderer(EntityRendererProvider.Context ctx, float scale) {
            super(ctx, new Model<T>());
            addRenderLayer(new AutoGlowingGeoLayer<>(this));
            withScale(scale);
            shadowRadius = 0.6F;
        }

        @Override
        public RenderType getRenderType(T e, ResourceLocation texture, MultiBufferSource buffers, float partial) {
            return RenderType.entityCutoutNoCull(texture);
        }
    }
}
