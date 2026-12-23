package com.aiworkshop;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;

import java.util.*;

final class Decompiler {
    static void run(ServerPlayer p) {
        ItemStack held = p.getMainHandItem();
        if (held.isEmpty()) { say(p, "Возьмите предмет в руку"); return; }
        // защита от получения дорогих ресурсов из предметов, созданных ИИ, и потери зачарований
        if (held.getTagElement(Abilities.TAG) != null || held.isEnchanted()) {
            say(p, "Предметы от ИИ и зачарованные не разбираются");
            return;
        }
        for (CraftingRecipe recipe : p.server.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            ItemStack out = recipe.getResultItem(p.level().registryAccess());
            if (recipe.isSpecial() || !out.is(held.getItem()) || held.getCount() < out.getCount()) continue;
            List<ItemStack> parts = new ArrayList<>();
            boolean returnsContainer = false;
            for (Ingredient ing : recipe.getIngredients()) {
                ItemStack[] options = ing.getItems();
                if (options.length == 0) continue;
                if (options[0].hasCraftingRemainingItem()) returnsContainer = true;
                parts.add(options[0].copyWithCount(1));
            }
            if (returnsContainer || parts.isEmpty()) continue;
            int keep = parts.size();
            if (held.isDamaged()) keep = keep * (held.getMaxDamage() - held.getDamageValue()) / held.getMaxDamage();
            held.shrink(out.getCount());
            for (int i = 0; i < keep; i++) p.getInventory().placeItemBackInInventory(parts.get(i));
            say(p, "Разобрано, деталей: " + keep);
            return;
        }
        say(p, "Этот предмет нельзя разобрать (или не хватает количества)");
    }

    private static void say(ServerPlayer p, String text) { p.sendSystemMessage(Component.literal(text)); }
}
