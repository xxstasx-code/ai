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
    private static final String SYSTEM = "Ты рецептурный ИИ в Minecraft 1.20.1. По сетке крафта 3x3 придумай ровно 3 разных предмета. "
            + "Учитывай форму расположения и соблюдай баланс: из дешёвого не делай дорогое. "
            + "Ответ только JSON: {\"results\":[{\"item\":\"minecraft:ид существующего предмета, похожего внешне\","
            + "\"count\":1,\"name\":\"название по-русски\",\"description\":\"что это\",\"reason\":\"почему так работает\","
            + "\"abilities\":[{\"type\":\"...\",\"power\":1}]}]}. Доступные type: " + Abilities.LIST
            + ". Свойства могут быть пустыми. Для новых предметов, которых нет в игре, обязательно нарисуй model."
            + Abilities.MODEL_HINT;

    WorkbenchMenu(int id, Inventory inv) { super(AiWorkshop.WORKBENCH_MENU.get(), id, inv, 35); }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id != ASK) return super.clickMenuButton(player, id);
        String grid = describe();
        if (player instanceof ServerPlayer sp && grid != null) ask(sp, SYSTEM, grid, json -> {
            List<ItemStack> out = new ArrayList<>();
            for (JsonElement e : json.getAsJsonArray("results")) out.add(Abilities.create(e.getAsJsonObject()));
            return out;
        });
        return true;
    }
}
