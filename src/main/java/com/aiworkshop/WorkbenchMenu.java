package com.aiworkshop;

import com.google.gson.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Set;

/** Окно из 27 ячеек: сетка 3x3 слева, кнопка в центре, три варианта справа. */
class WorkbenchMenu extends ChestMenu {
    private static final int[] GRID = {0, 1, 2, 9, 10, 11, 18, 19, 20};
    private static final Set<Integer> GRID_SET = Set.of(0, 1, 2, 9, 10, 11, 18, 19, 20);
    private static final int BUTTON = 13;
    private static final int[] RESULTS = {6, 15, 24};

    private final SimpleContainer box;
    private String recipe = null; // сетка, для которой получены варианты
    private boolean waiting = false;

    WorkbenchMenu(int id, Inventory inv) { this(id, inv, new SimpleContainer(27)); }

    private WorkbenchMenu(int id, Inventory inv, SimpleContainer box) {
        super(MenuType.GENERIC_9x3, id, inv, box, 3);
        this.box = box;
        for (int i = 0; i < 27; i++) if (!GRID_SET.contains(i)) box.setItem(i, filler());
        box.setItem(BUTTON, new ItemStack(Items.NETHER_STAR).setHoverName(Component.literal("Спросить ИИ")));
    }

    private static ItemStack filler() {
        return new ItemStack(Items.GRAY_STAINED_GLASS_PANE).setHoverName(Component.literal(" "));
    }

    private String describe() {
        StringBuilder s = new StringBuilder();
        boolean any = false;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = box.getItem(GRID[i]);
            if (!stack.isEmpty()) any = true;
            s.append(stack.isEmpty() ? "-" : String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getItem())))
             .append(i % 3 == 2 ? "\n" : " | ");
        }
        return any ? s.toString() : null;
    }

    @Override
    public void clicked(int slot, int button, ClickType type, Player player) {
        if (slot >= 0 && slot < 27 && !GRID_SET.contains(slot)) {
            if (type == ClickType.PICKUP && player instanceof ServerPlayer sp) {
                if (slot == BUTTON) request(sp);
                for (int r : RESULTS) if (slot == r) take(sp, r);
            }
            return;
        }
        super.clicked(slot, button, type, player);
    }

    private void request(ServerPlayer player) {
        String grid = describe();
        if (grid == null || waiting) return;
        waiting = true;
        clearResults();
        player.sendSystemMessage(Component.literal("ИИ думает..."));
        String system = "Ты рецептурный ИИ в Minecraft 1.20.1. По сетке крафта 3x3 придумай ровно 3 разных предмета. "
                + "Учитывай форму расположения и соблюдай баланс: из дешёвого не делай дорогое. "
                + "Ответ только JSON: {\"results\":[{\"item\":\"minecraft:ид существующего предмета, похожего внешне\","
                + "\"count\":1,\"name\":\"название по-русски\",\"description\":\"что это\",\"reason\":\"почему так работает\","
                + "\"abilities\":[{\"type\":\"...\",\"power\":1}]}]}. Доступные type: " + Abilities.LIST
                + ". Свойства могут быть пустыми. Для новых предметов, которых нет в игре, обязательно нарисуй model."
                + Abilities.MODEL_HINT;
        AiClient.ask(player.server, system, grid, json -> {
            waiting = false;
            if (player.containerMenu != this || !grid.equals(describe())) return;
            JsonArray list = json.getAsJsonArray("results");
            for (int i = 0; list != null && i < Math.min(3, list.size()); i++) {
                ItemStack made = Abilities.create(list.get(i).getAsJsonObject());
                if (!made.isEmpty()) box.setItem(RESULTS[i], made);
            }
            recipe = grid;
            broadcastChanges();
        }, error -> {
            waiting = false;
            player.sendSystemMessage(Component.literal(error));
        });
    }

    private void take(ServerPlayer player, int slot) {
        ItemStack result = box.getItem(slot);
        if (recipe == null || !recipe.equals(describe()) || result.is(Items.GRAY_STAINED_GLASS_PANE)) return;
        ItemStack made = result.copy();
        for (int i : GRID) box.removeItem(i, 1);
        clearResults();
        player.getInventory().placeItemBackInInventory(made);
        broadcastChanges();
    }

    private void clearResults() {
        recipe = null;
        for (int r : RESULTS) box.setItem(r, filler());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.index >= 27 || GRID_SET.contains(slot.index);
    }

    @Override
    public boolean canDragTo(Slot slot) { return slot.index >= 27 || GRID_SET.contains(slot.index); }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (!(player instanceof ServerPlayer sp)) return;
        for (int i : GRID) {
            ItemStack s = box.removeItemNoUpdate(i);
            if (s.isEmpty()) continue;
            if (sp.isAlive() && !sp.hasDisconnected()) sp.getInventory().placeItemBackInInventory(s);
            else sp.drop(s, false);
        }
    }
}
