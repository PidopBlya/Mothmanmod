package com.mothman;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.model.data.EntityModelData;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public class Client {
    static int scare;
    /** насколько близко существо: 0..1 */
    static float dread;
    private static int heart, drone;

    private static final int SCARE_TICKS = 30;
    private static int variant;

    static void scare(int which) {
        scare = SCARE_TICKS;
        variant = Math.floorMod(which, Net.VARIANTS);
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

    static class Renderer<T extends BaseMothman> extends GeoEntityRenderer<T> {
        Renderer(EntityRendererProvider.Context ctx, float scale) {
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

    @Mod.EventBusSubscriber(modid = MothmanMod.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class ModBus {
        private static <T extends BaseMothman> void add(EntityRenderersEvent.RegisterRenderers e, RegistryObject<EntityType<T>> type, float scale) {
            e.registerEntityRenderer(type.get(), ctx -> new Renderer<T>(ctx, scale));
        }

        @SubscribeEvent
        public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
            add(e, MothmanMod.HUNTER, 0.95F);
            add(e, MothmanMod.STALKER, 0.95F);
            add(e, MothmanMod.FLYER, 1.3F);
            add(e, MothmanMod.SKY_HUNTER, 1.05F);
            add(e, MothmanMod.WINDOW, 0.8F);
            add(e, MothmanMod.BUTCHER, 0.95F);
            add(e, MothmanMod.KNOCKER, 0.85F);
            add(e, MothmanMod.SCRATCHER, 0.8F);
            add(e, MothmanMod.CAVE, 0.9F);
        }

        @SubscribeEvent
        public static void overlays(RegisterGuiOverlaysEvent e) {
            e.registerAboveAll("dread", (gui, g, partial, w, h) -> {
                if (dread > 0.05F) {                                 // темнота по краям экрана
                    int edge = (int) (dread * 190) << 24;
                    g.fillGradient(0, 0, w, h / 3, edge, 0);
                    g.fillGradient(0, h - h / 3, w, h, 0, edge);
                }
                if (scare <= 0) return;
                // 16 кадров на листе 4x4, по кадру за тик; в конце дёргается на последних четырёх
                int age = SCARE_TICKS - scare;
                int frame = age < 16 ? age : 12 + age % 4;
                int size = (int) (Math.max(w, h) * (0.95 + age * 0.008));
                int shake = age > 9 ? 9 : 2;
                int sx = (int) ((Math.random() - 0.5) * shake * 2), sy = (int) ((Math.random() - 0.5) * shake * 2);
                g.fill(0, 0, w, h, 0xF4000000);
                g.blit(new ResourceLocation(MothmanMod.ID, "textures/gui/screamer" + variant + ".png"),
                        (w - size) / 2 + sx, (h - size) / 2 + sy, size, size,
                        (frame % 4) * 256F, (frame / 4) * 256F, 256, 256, 1024, 1024);
                if (age > 9 && scare % 4 < 2) g.fill(0, 0, w, h, 0x30FF0000);
            });
        }
    }

    @Mod.EventBusSubscriber(modid = MothmanMod.ID, value = Dist.CLIENT)
    public static class ForgeBus {
        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent e) {
            if (e.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || mc.player == null) {
                dread = 0;
                scare = 0;
                return;
            }
            if (mc.isPaused()) return;
            if (scare > 0) scare--;
            float target = 0;
            for (Entity entity : mc.level.entitiesForRendering())
                if (entity instanceof BaseMothman m) target = Math.max(target, Mth.clamp(1F - (mc.player.distanceTo(m) - 6F) / 34F, 0F, 1F));
            dread += (target - dread) * 0.04F;
            if (heart > 0) heart--;
            if (drone > 0) drone--;
            if (dread > 0.35F && heart == 0) {
                mc.player.playSound(MothmanMod.SOUND.get("heartbeat").get(), dread, 1F);
                heart = (int) (34 - 22 * dread);
            }
            if (dread > 0.15F && drone == 0) {
                mc.player.playSound(MothmanMod.SOUND.get("drone").get(), 0.6F, 1F);
                drone = 170;
            }
        }

        @SubscribeEvent
        public static void fog(ViewportEvent.RenderFog e) {
            if (dread < 0.03F) return;
            e.setNearPlaneDistance(Mth.lerp(dread, e.getNearPlaneDistance(), 3F));
            e.setFarPlaneDistance(Mth.lerp(dread, e.getFarPlaneDistance(), 34F));
            e.setCanceled(true);
        }

        @SubscribeEvent
        public static void fogColour(ViewportEvent.ComputeFogColor e) {
            if (dread < 0.03F) return;
            float k = 1F - 0.8F * dread;
            e.setRed(e.getRed() * k + 0.03F * dread);
            e.setGreen(e.getGreen() * k);
            e.setBlue(e.getBlue() * k);
        }
    }
}
