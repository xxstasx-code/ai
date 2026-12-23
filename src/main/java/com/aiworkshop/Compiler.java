package com.aiworkshop;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.ServerChatEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.*;

public class Compiler {
    private static final Map<UUID, ItemStack> PENDING = new HashMap<>();

    static void start(ServerPlayer p) {
        ItemStack held = p.getMainHandItem();
        if (held.isEmpty() || held.getCount() != 1) {
            say(p, "Возьмите в руку один предмет");
            return;
        }
        PENDING.put(p.getUUID(), held);
        say(p, "Напишите в чат, что делает предмет и почему. Для отмены напишите: отмена");
    }

    private static void say(ServerPlayer p, String text) { p.sendSystemMessage(Component.literal(text)); }

    @SubscribeEvent
    public void onChat(ServerChatEvent e) {
        ServerPlayer p = e.getPlayer();
        ItemStack target = PENDING.remove(p.getUUID());
        if (target == null) return;
        e.setCanceled(true);
        String text = e.getRawText();
        p.server.execute(() -> compile(p, target, text));
    }

    private void compile(ServerPlayer p, ItemStack target, String text) {
        if (text.equalsIgnoreCase("отмена")) { say(p, "Отменено"); return; }
        say(p, "Компилирую...");
        String system = "Ты компилятор предметов в Minecraft. Игрок описывает, что делает предмет и почему. "
                + "Подбери свойства только из списка: " + Abilities.LIST + ". power от 1 до 5. "
                + "Если желаемого нет в списке, возьми ближайшее и честно напиши это в description. "
                + "Ответ только JSON: {\"name\":\"\",\"description\":\"\",\"reason\":\"причина со слов игрока\","
                + "\"abilities\":[{\"type\":\"\",\"power\":1}]}. "
                + "Добавляй model только если игрок описал, как предмет выглядит." + Abilities.MODEL_HINT;
        String user = "Предмет: " + ForgeRegistries.ITEMS.getKey(target.getItem()) + "\nОписание: " + text;
        AiClient.ask(p.server, system, user, json -> {
            if (p.getMainHandItem() != target || target.getCount() != 1) {
                say(p, "Предмет убран из руки, компиляция отменена");
                return;
            }
            if (Abilities.hasModel(json)) {
                ItemStack made = Abilities.custom(json);
                Abilities.apply(made, json);
                p.getInventory().setItem(p.getInventory().selected, made);
            } else if (target.getItem() == AiWorkshop.AI_ITEM.get() || target.getItem() == AiWorkshop.AI_BLOCK_ITEM.get()) {
                var old = target.getTagElement(Abilities.TAG);
                var shape = old == null ? null : old.get("model");
                target.removeTagKey(Abilities.TAG);
                Abilities.apply(target, json);
                if (shape != null) target.getOrCreateTagElement(Abilities.TAG).put("model", shape);
            } else {
                target.removeTagKey(Abilities.TAG);
                Abilities.apply(target, json);
            }
            say(p, "Готово!");
        }, error -> say(p, error));
    }
}
