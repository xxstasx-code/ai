package com.aiworkshop;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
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
                boolean angled = context == ItemDisplayContext.GUI && stack.getItem() == AiWorkshop.AI_ITEM.get();
                draw(stack, pose, buffers, light, overlay, angled);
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
                (be, tick, pose, buffers, light, overlay) -> draw(be.stack(), pose, buffers, light, overlay, false));
    }

    private static final int BOTTOM = 1, TOP = 2, BACK = 4, FRONT = 8, LEFT = 16, RIGHT = 32, ALL_SIDES = 63;

    private static void draw(ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                             boolean angled) {
        CompoundTag tag = Abilities.data(stack);
        ListTag boxes = tag.getList("model", Tag.TAG_INT_ARRAY);
        int[] pix = tag.getIntArray("pix");
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
        if (!boxes.isEmpty()) {
            pose.pushPose();
            if (angled) { // объёмную модель в инвентаре показываем под углом
                pose.translate(0.5, 0.5, 0.5);
                pose.mulPose(Axis.XP.rotationDegrees(30));
                pose.mulPose(Axis.YP.rotationDegrees(225));
                pose.scale(0.625f, 0.625f, 0.625f);
                pose.translate(-0.5, -0.5, -0.5);
            }
            for (int i = 0; i < boxes.size(); i++) {
                int[] v = boxes.getIntArray(i);
                if (v.length == 7)
                    box(out, pose, v[0] / 16f, v[1] / 16f, v[2] / 16f, v[3] / 16f, v[4] / 16f, v[5] / 16f,
                            v[6], ALL_SIDES, light, overlay);
            }
            pose.popPose();
        } else if (pix.length == 256 && stack.getItem() == AiWorkshop.AI_BLOCK_ITEM.get()) {
            cube(out, pose, pix, light, overlay);
        } else if (pix.length == 256) {
            sprite(out, pose, pix, light, overlay);
        } else {
            box(out, pose, .25f, .25f, .25f, .75f, .75f, .75f, 0xAA00FF, ALL_SIDES, light, overlay);
        }
    }

    /** Блок: та же картинка на всех шести гранях. */
    private static void cube(VertexConsumer out, PoseStack pose, int[] pix, int light, int overlay) {
        int fill = 0x808080;
        for (int p : pix) if (p != 0) { fill = p & 0xFFFFFF; break; }
        for (int row = 0; row < 16; row++)
            for (int col = 0; col < 16; col++) {
                int color = pix[row * 16 + col] == 0 ? fill : pix[row * 16 + col] & 0xFFFFFF;
                float a = col / 16f, b = a + 1 / 16f, c = (15 - row) / 16f, d = c + 1 / 16f;
                quad(out, pose, color, light, overlay, 0, 0, 1, new float[] {a,c,1, b,c,1, b,d,1, a,d,1});
                quad(out, pose, color, light, overlay, 0, 0, -1, new float[] {1-a,c,0, 1-b,c,0, 1-b,d,0, 1-a,d,0});
                quad(out, pose, color, light, overlay, 1, 0, 0, new float[] {1,c,1-a, 1,c,1-b, 1,d,1-b, 1,d,1-a});
                quad(out, pose, color, light, overlay, -1, 0, 0, new float[] {0,c,a, 0,c,b, 0,d,b, 0,d,a});
                quad(out, pose, color, light, overlay, 0, 1, 0, new float[] {a,1,1-c, b,1,1-c, b,1,1-d, a,1,1-d});
                quad(out, pose, color, light, overlay, 0, -1, 0, new float[] {a,0,c, b,0,c, b,0,d, a,0,d});
            }
    }

    /** Картинка 16x16 толщиной в один пиксель, как у обычных предметов. */
    private static void sprite(VertexConsumer out, PoseStack pose, int[] pix, int light, int overlay) {
        for (int row = 0; row < 16; row++)
            for (int col = 0; col < 16; col++) {
                int color = pix[row * 16 + col];
                if (color == 0) continue;
                int sides = FRONT | BACK;
                if (row == 0 || pix[(row - 1) * 16 + col] == 0) sides |= TOP;
                if (row == 15 || pix[(row + 1) * 16 + col] == 0) sides |= BOTTOM;
                if (col == 0 || pix[row * 16 + col - 1] == 0) sides |= LEFT;
                if (col == 15 || pix[row * 16 + col + 1] == 0) sides |= RIGHT;
                float x = col / 16f, y = (15 - row) / 16f;
                box(out, pose, x, y, 7.5f / 16, x + 1 / 16f, y + 1 / 16f, 8.5f / 16,
                        color & 0xFFFFFF, sides, light, overlay);
            }
    }

    private static void box(VertexConsumer out, PoseStack pose, float a, float b, float c, float d, float e, float f,
                            int col, int sides, int light, int overlay) {
        if ((sides & BOTTOM) != 0) quad(out, pose, col, light, overlay, 0, -1, 0, new float[] {a,b,c, d,b,c, d,b,f, a,b,f});
        if ((sides & TOP) != 0) quad(out, pose, col, light, overlay, 0, 1, 0, new float[] {a,e,c, a,e,f, d,e,f, d,e,c});
        if ((sides & BACK) != 0) quad(out, pose, col, light, overlay, 0, 0, -1, new float[] {a,b,c, a,e,c, d,e,c, d,b,c});
        if ((sides & FRONT) != 0) quad(out, pose, col, light, overlay, 0, 0, 1, new float[] {a,b,f, d,b,f, d,e,f, a,e,f});
        if ((sides & LEFT) != 0) quad(out, pose, col, light, overlay, -1, 0, 0, new float[] {a,b,c, a,b,f, a,e,f, a,e,c});
        if ((sides & RIGHT) != 0) quad(out, pose, col, light, overlay, 1, 0, 0, new float[] {d,b,c, d,e,c, d,e,f, d,b,f});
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
