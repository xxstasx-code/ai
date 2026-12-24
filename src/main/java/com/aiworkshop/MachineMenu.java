package com.aiworkshop;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

/** Общая часть окон: ячейки машины, инвентарь игрока, Shift-клик и возврат вещей. */
abstract class MachineMenu extends AbstractContainerMenu {
    protected final SimpleContainer box;

    protected MachineMenu(MenuType<?> type, int id, int size) {
        super(type, id);
        box = new SimpleContainer(size);
    }

    /** Сколько первых ячеек принимают предметы. */
    protected abstract int inputs();

    /** Сколько первых ячеек вернуть игроку при закрытии. */
    protected abstract int returned();

    protected void input(int index, int x, int y) { addSlot(new Slot(box, index, x, y)); }

    protected void output(int index, int x, int y) {
        addSlot(new Slot(box, index, x, y) {
            @Override public boolean mayPlace(ItemStack s) { return false; }
        });
    }

    /** Невидимая ячейка: только передаёт вариант ИИ на экран. */
    protected void hidden(int index) {
        addSlot(new Slot(box, index, -2000, -2000) {
            @Override public boolean mayPlace(ItemStack s) { return false; }
            @Override public boolean mayPickup(Player p) { return false; }
            @Override public boolean isActive() { return false; }
        });
    }

    protected void playerSlots(Inventory inv, int x, int y) {
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++)
                addSlot(new Slot(inv, col + row * 9 + 9, x + col * 18, y + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inv, col, x + col * 18, y + 58));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        int size = box.getContainerSize();
        boolean moved = index < size
                ? moveItemStackTo(stack, size, slots.size(), true)
                : moveItemStackTo(stack, 0, inputs(), false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        return before;
    }

    @Override
    public boolean stillValid(Player player) { return true; }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (!(player instanceof ServerPlayer sp)) return;
        for (int i = 0; i < returned(); i++) give(sp, box.removeItemNoUpdate(i));
    }

    protected static void give(ServerPlayer p, ItemStack s) {
        if (s.isEmpty()) return;
        if (p.isAlive() && !p.hasDisconnected()) p.getInventory().placeItemBackInInventory(s);
        else p.drop(s, false);
    }
}
