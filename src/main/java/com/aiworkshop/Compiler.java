package com.aiworkshop;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Инженерный стол: предметы в сетке + пожелание текстом = новый предмет. */
class Compiler extends GridMenu {
    private static final String SYSTEM = "Ты инженерный ИИ в Minecraft 1.20.1. Игрок кладёт предметы в сетку и пишет пожелание. "
            + "Если предмет один, улучшай его. Если их несколько, собери из них новый предмет. "
            + "Свойства только из списка: " + Abilities.LIST + ". power от 1 до 5. "
            + "Если желаемого нет в списке, возьми ближайшее и честно напиши это в description. "
            + "Ответ только JSON: {\"item\":\"minecraft:ид похожего предмета\",\"count\":1,\"name\":\"\",\"description\":\"\","
            + "\"reason\":\"\",\"abilities\":[{\"type\":\"\",\"power\":1}]}. "
            + "Добавляй model только если игрок описал внешний вид или такого предмета нет в игре."
            + Abilities.MODEL_HINT;

    Compiler(int id, Inventory inv) { super(AiWorkshop.COMPILER_MENU.get(), id, inv, 8); }

    void wish(ServerPlayer player, String wish) {
        String grid = describe();
        if (grid == null) { Net.say(player, "Положите предмет в сетку"); return; }
        if (wish.isBlank()) return;
        ItemStack only = single();
        if (only != null && only.getTagElement("BlockEntityTag") != null) {
            Net.say(player, "Сначала опустошите контейнер");
            return;
        }
        ask(player, SYSTEM, "Сетка 3x3:\n" + grid + "Пожелание игрока: " + wish, json -> {
            ItemStack result;
            if (only == null) {
                result = Abilities.create(json);
            } else if (Abilities.hasModel(json)) {
                result = Abilities.custom(json);
                Abilities.apply(result, json);
            } else {
                result = only.copyWithCount(1);
                CompoundTag old = result.getTagElement(Abilities.TAG);
                Tag shape = old == null ? null : old.get("model");
                result.removeTagKey(Abilities.TAG);
                Abilities.apply(result, json);
                if (shape != null) result.getOrCreateTagElement(Abilities.TAG).put("model", shape);
            }
            return List.of(result);
        });
    }

    /** Единственный предмет в сетке или null, если их несколько. */
    private ItemStack single() {
        ItemStack found = null;
        for (int i = 0; i < GRID; i++) {
            ItemStack s = box.getItem(i);
            if (s.isEmpty()) continue;
            if (found != null) return null;
            found = s;
        }
        return found;
    }
}
