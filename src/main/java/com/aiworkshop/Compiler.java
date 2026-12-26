package com.aiworkshop;

import com.google.gson.JsonObject;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Инженерный стол: предметы в сетке + пожелание текстом = новый предмет. */
class Compiler extends GridMenu {
    private static final String SYSTEM = "Ты ИИ-инженер в Minecraft и рассуждаешь логически. Игрок кладёт предметы "
            + "в сетку и пишет пожелание. Сначала в analysis разберись: что это за вещь, как она должна выглядеть и что "
            + "делать, какими свойствами и командами этого добиться. Потом сделай один предмет строго по пожеланию, даже "
            + "самому необычному. Если предмет в сетке один, улучши именно его. " + ItemFactory.RULES
            + " Ответ только JSON одного предмета.";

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
        String request = "Сетка 3x3:\n" + grid + "Пожелание игрока: " + wish;
        if (only != null && Abilities.data(only).contains("scripts"))
            request += "\nСейчас предмет уже умеет: " + Scripts.toJson(Abilities.data(only));
        String low = wish.toLowerCase();
        boolean solid = low.contains("3д") || low.contains("3d") || low.contains("объемн") || low.contains("объёмн")
                || low.contains("модел");
        ask(player, SYSTEM, request, ItemFactory.schema(solid), json -> {
            Offline.require(json, only, gridStacks(), wish);
            return List.of(build(only, json, wish));
        }, () -> Offline.engineer(only, gridStacks(), wish),
                "Одно из действий не получилось, попробуйте описать его иначе");
    }

    private ItemStack build(ItemStack only, JsonObject spec, String wish) {
        if (only != null) { // при улучшении прежнее поведение и бонусы сохраняются
            Scripts.keep(spec, Abilities.data(only));
            if (!spec.has("attributes")) spec.add("attributes", ItemFactory.attributesToJson(Abilities.data(only)));
        }
        if (only != null && ItemFactory.keepsBase(only) && !ItemFactory.isBlock(spec))
            return ItemFactory.decorate(only, spec);
        ItemStack result = ItemFactory.create(spec);
        // вид уже созданного ИИ-предмета сохраняется, если переделать его не просили
        if (only != null && only.getItem() == AiWorkshop.AI_ITEM.get() && !restyle(wish)) {
            CompoundTag old = Abilities.data(only), now = result.getOrCreateTagElement(Abilities.TAG);
            if (old.contains("pix")) now.putIntArray("pix", old.getIntArray("pix"));
            if (old.contains("model")) now.put("model", old.get("model").copy());
        }
        return result;
    }

    private static boolean restyle(String wish) {
        String w = wish.toLowerCase();
        for (String word : new String[] {"выгляд", "внешн", "цвет", "текстур", "нарисуй", "форм", "модел", "похож", "преврати"})
            if (w.contains(word)) return true;
        return Offline.shapeWord(wish) != null || Offline.colorWord(wish) != null;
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
