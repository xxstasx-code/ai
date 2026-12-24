package com.aiworkshop;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraft.client.renderer.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Рисует модель из цветных параллелепипедов, придуманную ИИ. */
@Mod.EventBusSubscriber(modid = AiWorkshop.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientRender {
    private static final ResourceLocation WHITE = new ResourceLocation(AiWorkshop.ID, "textures/white.png");
    private static BlockEntityWithoutLevelRenderer item;

    static BlockEntityWithoutLevelRenderer itemRenderer() {
        if (item == null) item = new BlockEntityWithoutLevelRenderer(
                Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels()) {
            @Override
            public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose,
                                     MultiBufferSource buffers, int light, int overlay) {
                draw(stack, pose, buffers, light, overlay);
            }
        };
        return item;
    }

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent e) {
        e.enqueueWork(() -> {
            MenuScreens.register(AiWorkshop.WORKBENCH_MENU.get(), Screens.Workbench::new);
            MenuScreens.register(AiWorkshop.COMPILER_MENU.get(), Screens.Engineer::new);
            MenuScreens.register(AiWorkshop.DECOMPILER_MENU.get(), Screens.Decon::new);
        });
    }

    @SubscribeEvent
    public static void colors(RegisterColorHandlersEvent.Item e) {
        e.register((stack, layer) -> PartItem.color(stack), AiWorkshop.SHARD.get(), AiWorkshop.ATOM.get());
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(AiWorkshop.AI_BLOCK_ENTITY.get(), context ->
                (be, tick, pose, buffers, light, overlay) -> draw(be.stack(), pose, buffers, light, overlay));
    }

    private static void draw(ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        CompoundTag tag = stack.getTagElement(Abilities.TAG);
        ListTag boxes = tag == null ? new ListTag() : tag.getList("model", Tag.TAG_INT_ARRAY);
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
        if (boxes.isEmpty()) box(out, pose, new int[] {4, 4, 4, 12, 12, 12, 0xAA00FF}, light, overlay);
        for (int i = 0; i < boxes.size(); i++) {
            int[] v = boxes.getIntArray(i);
            if (v.length == 7) box(out, pose, v, light, overlay);
        }
    }

    private static void box(VertexConsumer out, PoseStack pose, int[] v, int light, int overlay) {
        float a = v[0] / 16f, b = v[1] / 16f, c = v[2] / 16f, d = v[3] / 16f, e = v[4] / 16f, f = v[5] / 16f;
        int col = v[6];
        quad(out, pose, col, light, overlay, 0, -1, 0, new float[] {a,b,c, d,b,c, d,b,f, a,b,f});
        quad(out, pose, col, light, overlay, 0, 1, 0, new float[] {a,e,c, a,e,f, d,e,f, d,e,c});
        quad(out, pose, col, light, overlay, 0, 0, -1, new float[] {a,b,c, a,e,c, d,e,c, d,b,c});
        quad(out, pose, col, light, overlay, 0, 0, 1, new float[] {a,b,f, d,b,f, d,e,f, a,e,f});
        quad(out, pose, col, light, overlay, -1, 0, 0, new float[] {a,b,c, a,b,f, a,e,f, a,e,c});
        quad(out, pose, col, light, overlay, 1, 0, 0, new float[] {d,b,c, d,e,c, d,e,f, d,b,f});
    }

    private static void quad(VertexConsumer out, PoseStack pose, int col, int light, int overlay,
                             int nx, int ny, int nz, float[] p) {
        for (int i = 0; i < 12; i += 3)
            out.vertex(pose.last().pose(), p[i], p[i + 1], p[i + 2])
               .color((col >> 16) & 255, (col >> 8) & 255, col & 255, 255)
               .uv(0, 0).overlayCoords(overlay).uv2(light)
               .normal(pose.last().normal(), nx, ny, nz).endVertex();
    }
}
