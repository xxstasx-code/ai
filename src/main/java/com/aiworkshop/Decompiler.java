package com.aiworkshop;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

/** Деконструктор: предмет в детали; материал в 4 осколка, осколок в 4 атома, и обратно. */
class Decompiler extends MachineMenu {
    static final int APART = 0, TOGETHER = 1;

    Decompiler(int id, Inventory inv) {
        super(AiWorkshop.DECOMPILER_MENU.get(), id, 10);
        input(0, 26, 36);
        for (int i = 0; i < 9; i++) output(1 + i, 116 + i % 3 * 18, 18 + i / 3 * 18);
        playerSlots(inv, 8, 84);
    }

    @Override protected int inputs() { return 1; }
    @Override protected int returned() { return 10; }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof ServerPlayer p)) return false;
        ItemStack in = box.getItem(0);
        if (in.isEmpty()) { Net.say(p, "Положите предмет в левую ячейку"); return false; }
        for (int i = 1; i <= 9; i++)
            if (!box.getItem(i).isEmpty()) { Net.say(p, "Сначала заберите то, что лежит справа"); return false; }
        if (id == APART) apart(p, in);
        else if (id == TOGETHER) together(p, in);
        return true;
    }

    private void apart(ServerPlayer p, ItemStack in) {
        if (in.getItem() == AiWorkshop.ATOM.get()) { Net.say(p, "Атом дальше не разбирается"); return; }
        if (in.getItem() == AiWorkshop.SHARD.get()) {
            ItemStack atoms = PartItem.of(AiWorkshop.ATOM.get(), PartItem.source(in), 4);
            box.removeItem(0, 1);
            box.setItem(1, atoms);
            return;
        }
        // зачарования, название, свойства ИИ и содержимое пропали бы
        if (in.hasTag() && in.getTag().getAllKeys().stream().anyMatch(k -> !k.equals("Damage"))) {
            Net.say(p, "Зачарованные, переименованные и ИИ-предметы не разбираются");
            return;
        }
        CraftingRecipe best = null;
        double bestCost = Double.MAX_VALUE;
        int bestCount = 1;
        for (CraftingRecipe r : p.server.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            ItemStack out = r.getResultItem(p.level().registryAccess());
            if (r.isSpecial() || !out.is(in.getItem())) continue;
            int parts = countParts(r);
            // 1 предмет -> много штук (блок алмаза -> 9 алмазов) это распаковка: обратно не разбираем
            if (parts == 0 || (parts == 1 && out.getCount() > 1) || recolor(r, out)) continue;
            double cost = (double) parts / out.getCount();
            if (cost < bestCost) { best = r; bestCost = cost; bestCount = out.getCount(); }
        }
        if (best == null) {
            if (in.isDamaged()) { Net.say(p, "Сначала почините предмет"); return; }
            ItemStack shards = PartItem.of(AiWorkshop.SHARD.get(), key(in.getItem()), 4);
            box.removeItem(0, 1);
            box.setItem(1, shards);
            return;
        }
        if (in.getCount() < bestCount) { Net.say(p, "Нужно штук для разбора: " + bestCount); return; }
        int keep = countParts(best);
        if (in.isDamaged()) keep = keep * (in.getMaxDamage() - in.getDamageValue()) / in.getMaxDamage();
        if (keep == 0) { Net.say(p, "Предмет слишком изношен"); return; }
        box.removeItem(0, bestCount);
        // раскладываем так же, как в рецепте крафта
        int width = best instanceof ShapedRecipe shaped ? shaped.getWidth() : 3;
        List<Ingredient> ingredients = best.getIngredients();
        for (int i = 0; i < ingredients.size() && keep > 0; i++) {
            ItemStack[] options = ingredients.get(i).getItems();
            int slot = i / width * 3 + i % width;
            if (options.length == 0 || slot > 8) continue;
            box.setItem(1 + slot, options[0].copyWithCount(1));
            keep--;
        }
    }

    private void together(ServerPlayer p, ItemStack in) {
        boolean atom = in.getItem() == AiWorkshop.ATOM.get();
        if (!atom && in.getItem() != AiWorkshop.SHARD.get()) { Net.say(p, "Собираются только осколки и атомы"); return; }
        if (in.getCount() < 4) { Net.say(p, "Для сборки нужно 4 штуки"); return; }
        String source = PartItem.source(in);
        ItemStack result = atom ? PartItem.of(AiWorkshop.SHARD.get(), source, 1) : new ItemStack(PartItem.item(source));
        box.removeItem(0, 4);
        box.setItem(1, result);
    }

    /** Число деталей рецепта; 0, если разбирать по нему нельзя (например, там ведро). */
    private static int countParts(CraftingRecipe r) {
        int count = 0;
        for (Ingredient ing : r.getIngredients()) {
            ItemStack[] options = ing.getItems();
            if (options.length == 0) continue;
            if (options[0].hasCraftingRemainingItem()) return 0;
            count++;
        }
        return count;
    }

    /** Перекраска (шерсть + краситель и т. п.) по кругу давала бы бесконечные красители. */
    private static boolean recolor(CraftingRecipe r, ItemStack out) {
        String name = key(out.getItem());
        String kind = name.substring(Math.max(name.lastIndexOf('_'), name.indexOf(':')) + 1);
        boolean dye = false, same = false;
        for (Ingredient ing : r.getIngredients())
            for (ItemStack s : ing.getItems()) {
                if (s.getItem() instanceof DyeItem) dye = true;
                else if (key(s.getItem()).endsWith(kind)) same = true;
            }
        return dye && same;
    }

    private static String key(Item item) { return String.valueOf(ForgeRegistries.ITEMS.getKey(item)); }
}
