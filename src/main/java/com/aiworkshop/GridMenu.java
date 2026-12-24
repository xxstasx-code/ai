package com.aiworkshop;

import com.google.gson.JsonObject;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;
import java.util.function.Function;

/** Сетка 3x3 и до трёх готовых вариантов от ИИ. */
abstract class GridMenu extends MachineMenu {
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

    protected void ask(ServerPlayer player, String system, String user, Function<JsonObject, List<ItemStack>> build) {
        String grid = describe();
        if (grid == null || status.get() == THINKING) return;
        clearOptions();
        status.set(THINKING);
        AiClient.ask(player.server, system, user, json -> {
            if (player.containerMenu != this) return;
            if (!grid.equals(describe())) { status.set(READY); return; }
            try {
                int n = 0;
                for (ItemStack s : build.apply(json))
                    if (!s.isEmpty() && n < OPTIONS) box.setItem(GRID + n++, s);
                if (n == 0) { fail(player, "ИИ не предложил подходящий предмет, попробуйте ещё раз"); return; }
                made = grid;
                status.set(DONE);
            } catch (Exception ex) {
                fail(player, "ИИ ответил непонятно, попробуйте ещё раз");
            }
        }, error -> {
            if (player.containerMenu == this) fail(player, error);
        });
    }

    private void fail(ServerPlayer p, String text) {
        status.set(FAILED);
        Net.say(p, text);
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
