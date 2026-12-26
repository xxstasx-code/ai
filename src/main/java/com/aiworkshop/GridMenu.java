package com.aiworkshop;

import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import org.slf4j.Logger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

/** Сетка 3x3 и до трёх готовых вариантов от ИИ. */
abstract class GridMenu extends MachineMenu {
    private static final Logger LOG = LogUtils.getLogger();
    static final int GRID = 9, OPTIONS = 3;
    static final int READY = 0, THINKING = 1, DONE = 2, FAILED = 3;

    private final DataSlot status = DataSlot.standalone();
    private String made; // содержимое сетки, для которого получены варианты

    protected GridMenu(MenuType<?> type, int id, Inventory inv, int invX) {
        super(type, id, GRID + OPTIONS);
        for (int i = 0; i < GRID; i++) input(i, 8 + i % 3 * 18, 18 + i / 3 * 18);
        for (int i = 0; i < OPTIONS; i++) hidden(GRID + i);
        playerSlots(inv, invX, 84);
        addDataSlot(status);
    }

    @Override protected int inputs() { return GRID; }
    @Override protected int returned() { return GRID; }

    int status() { return status.get(); }
    ItemStack option(int i) { return slots.get(GRID + i).getItem(); }

    protected String describe() {
        StringBuilder s = new StringBuilder();
        boolean any = false;
        for (int i = 0; i < GRID; i++) {
            ItemStack stack = box.getItem(i);
            if (!stack.isEmpty()) any = true;
            s.append(stack.isEmpty() ? "-"
                    : ForgeRegistries.ITEMS.getKey(stack.getItem()) + " «" + stack.getHoverName().getString() + "»")
             .append(i % 3 == 2 ? "\n" : " | ");
        }
        return any ? s.toString() : null;
    }

    protected List<ItemStack> gridStacks() {
        List<ItemStack> list = new ArrayList<>();
        for (int i = 0; i < GRID; i++) list.add(box.getItem(i));
        return list;
    }

    /** Спрашивает ИИ; если он недоступен или ответил криво, работает встроенный генератор. */
    protected void ask(ServerPlayer player, String system, String user, JsonObject schema,
                       Function<JsonObject, List<ItemStack>> build, Supplier<JsonObject> offline, String lostNote) {
        String grid = describe();
        if (grid == null || status.get() == THINKING) return;
        clearOptions();
        status.set(THINKING);
        send(player, grid, system, user, schema, build, offline, lostNote, true);
    }

    private void send(ServerPlayer player, String grid, String system, String user, JsonObject schema,
                      Function<JsonObject, List<ItemStack>> build, Supplier<JsonObject> offline, String lostNote,
                      boolean mayRetry) {
        AiClient.ask(player.server, system, user, schema, json -> {
            String original = json.toString();
            Scripts.Check check = Scripts.clean(player.server, json);
            if (mayRetry && check.lost() > 0 && player.containerMenu == this && grid.equals(describe())) {
                send(player, grid, system, user + "\nТвой прошлый ответ: " + original + "\nЭти команды не работают:\n"
                        + check.problems() + "Верни весь JSON заново, исправив команды.", schema, build, offline, lostNote, false);
                return;
            }
            List<ItemStack> list = make(build, json);
            if (list.isEmpty()) deliver(player, grid, make(build, offline.get()), "ИИ ответил непонятно, сделано без него");
            else deliver(player, grid, list, check.lost() > 0 ? lostNote : "");
        }, error -> deliver(player, grid, make(build, offline.get()), "ИИ недоступен, сделано без него. " + error));
    }

    private static List<ItemStack> make(Function<JsonObject, List<ItemStack>> build, JsonObject json) {
        try {
            return build.apply(json).stream().filter(s -> !s.isEmpty()).toList();
        } catch (Exception ex) {
            LOG.error("Не удалось собрать предмет из {}", json, ex);
            return List.of();
        }
    }

    private void deliver(ServerPlayer player, String grid, List<ItemStack> list, String note) {
        if (player.containerMenu != this) return;
        if (!grid.equals(describe())) { status.set(READY); return; }
        for (int i = 0; i < OPTIONS && i < list.size(); i++) box.setItem(GRID + i, list.get(i));
        made = grid;
        status.set(list.isEmpty() ? FAILED : DONE);
        if (!note.isEmpty()) Net.say(player, note);
    }

    /** Кнопки 0..2: забрать вариант. */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id < 0 || id >= OPTIONS || !(player instanceof ServerPlayer sp)) return false;
        ItemStack result = box.getItem(GRID + id).copy();
        if (result.isEmpty() || made == null || !made.equals(describe())) return false;
        for (int i = 0; i < GRID; i++) {
            ItemStack used = box.getItem(i);
            if (used.isEmpty()) continue;
            ItemStack left = used.hasCraftingRemainingItem() ? used.getCraftingRemainingItem() : ItemStack.EMPTY;
            box.removeItem(i, 1);
            give(sp, left);
        }
        clearOptions();
        status.set(READY);
        give(sp, result);
        return true;
    }

    private void clearOptions() {
        made = null;
        for (int i = 0; i < OPTIONS; i++) box.setItem(GRID + i, ItemStack.EMPTY);
    }

    @Override
    public void broadcastChanges() {
        if (made != null && !made.equals(describe())) {
            clearOptions();
            status.set(READY);
        }
        super.broadcastChanges();
    }
}
