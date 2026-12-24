package com.aiworkshop;

import com.google.gson.JsonObject;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Инженерный стол: предметы в сетке + пожелание текстом = новый предмет. */
class Compiler extends GridMenu {
    private static final String SYSTEM = "Ты ИИ-инженер в Minecraft. Игрок кладёт предметы в сетку и пишет пожелание. "
            + "Сделай один предмет, который выполняет пожелание. Если предмет в сетке один, улучши именно его. "
            + ItemFactory.RULES + " Ответ только JSON одного предмета.";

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
        ask(player, SYSTEM, "Сетка 3x3:\n" + grid + "Пожелание игрока: " + wish, ItemFactory.schema(false), json -> {
            Offline.require(json, only, gridStacks(), wish);
            return List.of(build(only, json, wish));
        }, () -> Offline.engineer(only, gridStacks(), wish));
    }

    private ItemStack build(ItemStack only, JsonObject spec, String wish) {
        if (only != null && ItemFactory.keepsBase(only) && !ItemFactory.isBlock(spec)) return ItemFactory.decorate(only, spec);
        ItemStack result = ItemFactory.create(spec);
        // вид уже созданного ИИ-предмета меняется, только если об этом просили
        if (only != null && only.getItem() == AiWorkshop.AI_ITEM.get()
                && Offline.shapeWord(wish) == null && Offline.colorWord(wish) == null) {
            int[] old = Abilities.data(only).getIntArray("pix");
            if (old.length == 256) result.getOrCreateTagElement(Abilities.TAG).putIntArray("pix", old);
        }
        return result;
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
