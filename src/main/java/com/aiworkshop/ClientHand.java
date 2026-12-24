package com.aiworkshop;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Свойство "вибрация": при зажатой ПКМ предмет выдвигается вперёд и дрожит. */
@Mod.EventBusSubscriber(modid = AiWorkshop.ID, value = Dist.CLIENT)
public class ClientHand {
    @SubscribeEvent
    public static void hand(RenderHandEvent e) {
        if (!Abilities.data(e.getItemStack()).contains("vibrate")
                || !Minecraft.getInstance().options.keyUse.isDown()) return;
        double time = System.currentTimeMillis() / 20.0;
        e.getPoseStack().translate(Math.sin(time * 1.7) * 0.02, Math.cos(time * 2.3) * 0.02, -0.2);
    }
}
