package com.aiworkshop;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.crafting.RecipeType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** ИИ Верстак: сначала разбор сетки, потом три логичных варианта на выбор. */
class WorkbenchMenu extends GridMenu {
    static final int ASK = 3;
    private static final String SYSTEM = "Ты опытный кузнец и игрок Minecraft и рассуждаешь логически. "
            + "Тебе дают разбор сетки крафта: из чего сложено, что рукоять и что рабочая часть. "
            + "Сначала в analysis в 1-3 предложениях рассуди, на какие настоящие вещи это похоже. "
            + "Потом дай 3 разных результата, которые следуют из формы и материалов. Материал решает силу "
            + "(дерево < камень < железо < алмаз < незерит). Без особых ингредиентов никакой магии, светильников "
            + "и драконов. name - короткое название по-русски (2-3 слова), description - что это и для чего, "
            + "reason - почему из такой сетки получилось именно это. shape и abilities бери только из разбора. "
            + "Ответ только JSON: {\"analysis\":\"\",\"results\":[{\"shape\":\"\",\"name\":\"\","
            + "\"description\":\"\",\"reason\":\"\",\"abilities\":[{\"type\":\"\",\"power\":1}]}]}.";

    WorkbenchMenu(int id, Inventory inv) { super(AiWorkshop.WORKBENCH_MENU.get(), id, inv, 55); }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id != ASK) return super.clickMenuButton(player, id);
        if (!(player instanceof ServerPlayer sp) || describe() == null) return true;
        List<ItemStack> grid = gridStacks();
        Logic.Analysis a = Logic.analyze(grid);
        ItemStack vanilla = vanillaResult(sp);
        // броню, еду, блоки и т. п. не заменяем ИИ-предметом, а даём им имя и свойства
        ItemStack base = vanilla.isEmpty() || vanilla.getItem() instanceof TieredItem
                || vanilla.getItem() instanceof TridentItem ? ItemStack.EMPTY : vanilla;
        String user = !base.isEmpty()
                ? "По обычному рецепту игры из этой сетки выходит " + Logic.path(base) + " (" + a.from() + "). "
                + "Все три результата - варианты именно этой вещи: придумай имя, описание, причину и свойства, shape не важен. "
                + "Разрешённые abilities: " + String.join(", ", a.abilities())
                : a.hint() + (vanilla.isEmpty() ? "" : "\nПо обычному рецепту игры из этого вышло бы: "
                + Logic.path(vanilla) + " x" + vanilla.getCount() + ". Учти это.");
        String system = a.magic() ? SYSTEM + " Особые действия можно задать в scripts: [{on, commands, cooldown, text}]. "
                + ItemFactory.EXAMPLES : SYSTEM;
        ask(sp, system, user, ItemFactory.craftSchema(a), json -> build(json, a, base),
                () -> Offline.workbench(a, grid, !base.isEmpty()), "");
        return true;
    }

    private List<ItemStack> build(JsonObject json, Logic.Analysis a, ItemStack base) {
        List<ItemStack> out = new ArrayList<>();
        Set<String> used = new HashSet<>();
        for (JsonElement e : json.getAsJsonArray("results")) {
            JsonObject spec = e.getAsJsonObject();
            ItemFactory.fit(spec, a, used);
            if (base.isEmpty()) {
                out.add(ItemFactory.create(spec));
            } else {
                ItemStack made = ItemFactory.decorate(base, spec);
                made.setCount(base.getCount());
                out.add(made);
            }
        }
        return out;
    }

    /** Что дала бы обычная игра из этой сетки (или пусто). */
    private ItemStack vanillaResult(ServerPlayer p) {
        TransientCraftingContainer table = new TransientCraftingContainer(this, 3, 3);
        for (int i = 0; i < GRID; i++) table.setItem(i, box.getItem(i).copy());
        return p.server.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, table, p.level())
                .map(r -> r.getResultItem(p.level().registryAccess()).copy()).orElse(ItemStack.EMPTY);
    }
}
