package com.aiworkshop;

import com.google.gson.JsonElement;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** ИИ Верстак: сетка, стрелка и три варианта на выбор. */
class WorkbenchMenu extends GridMenu {
    static final int ASK = 3;
    private static final String SYSTEM = "Ты ИИ-мастерская в Minecraft. По сетке крафта 3x3 придумай ровно 3 разных НОВЫХ предмета. "
            + "Учитывай ингредиенты и расположение: три палки столбиком дают, например, копьё, длинную палку и колья. "
            + ItemFactory.RULES + " Ответ только JSON: {\"results\":[предмет, предмет, предмет]}.";

    WorkbenchMenu(int id, Inventory inv) { super(AiWorkshop.WORKBENCH_MENU.get(), id, inv, 35); }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id != ASK) return super.clickMenuButton(player, id);
        String grid = describe();
        if (player instanceof ServerPlayer sp && grid != null)
            ask(sp, SYSTEM, grid, ItemFactory.schema(true, false), json -> {
                List<ItemStack> out = new ArrayList<>();
                for (JsonElement e : json.getAsJsonArray("results")) out.add(ItemFactory.create(e.getAsJsonObject()));
                return out;
            }, () -> Offline.workbench(gridStacks()));
        return true;
    }
}
