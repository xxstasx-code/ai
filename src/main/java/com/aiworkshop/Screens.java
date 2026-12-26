package com.aiworkshop;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

final class Screens {

    private static String aiStatus(int status) {
        return switch (status) {
            case GridMenu.THINKING -> "ИИ думает...";
            case GridMenu.FAILED -> "ИИ: ошибка";
            case GridMenu.DONE -> "ИИ: готово";
            default -> "ИИ: жду";
        };
    }

    /** Серая панель в стиле ванильных окон, без своих картинок. */
    abstract static class Base<T extends MachineMenu> extends AbstractContainerScreen<T> {
        Base(T menu, Inventory inv, Component title, int width, int invX) {
            super(menu, inv, title);
            imageWidth = width;
            imageHeight = 166;
            inventoryLabelX = invX;
            inventoryLabelY = 73;
            Net.note = "";
        }

        static void panel(GuiGraphics g, int x, int y, int w, int h) {
            g.fill(x, y, x + w, y + h, 0xFF000000);
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFFFFFFFF);
            g.fill(x + 3, y + 3, x + w - 1, y + h - 1, 0xFF555555);
            g.fill(x + 3, y + 3, x + w - 3, y + h - 3, 0xFFC6C6C6);
        }

        /** Углубление: ячейка или поле. */
        static void well(GuiGraphics g, int x, int y, int w, int h) {
            g.fill(x, y, x + w, y + h, 0xFF373737);
            g.fill(x + 1, y + 1, x + w, y + h, 0xFFFFFFFF);
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF8B8B8B);
        }

        protected void button(String text, int x, int y, int w, int h, Runnable press) {
            addRenderableWidget(Button.builder(Component.literal(text), b -> press.run())
                    .bounds(leftPos + x, topPos + y, w, h).build());
        }

        protected void press(int id) {
            Net.note = "";
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }

        protected void extra(GuiGraphics g, int mouseX, int mouseY) { }

        @Override
        protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
            panel(g, leftPos, topPos, imageWidth, imageHeight);
            for (Slot s : menu.slots)
                if (s.isActive()) well(g, leftPos + s.x - 1, topPos + s.y - 1, 18, 18);
            extra(g, mouseX, mouseY);
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            renderBackground(g);
            super.render(g, mouseX, mouseY, partialTick);
            if (!Net.note.isEmpty()) {
                var lines = font.split(Component.literal(Net.note), Math.min(width - 20, 360));
                int y = Math.max(2, topPos - 2 - lines.size() * 10);
                for (var line : lines) {
                    g.drawCenteredString(font, line, width / 2, y, 0xFFFF55);
                    y += 10;
                }
            }
            renderTooltip(g, mouseX, mouseY);
        }
    }

    static class Workbench extends Base<WorkbenchMenu> {
        Workbench(WorkbenchMenu menu, Inventory inv, Component title) { super(menu, inv, title, 270, 55); }

        @Override
        protected void init() {
            super.init();
            button("→", 68, 36, 24, 18, () -> press(WorkbenchMenu.ASK));
        }

        private int row(double mouseX, double mouseY) {
            for (int i = 0; i < 3; i++)
                if (isHovering(98, 18 + i * 18, 164, 18, mouseX, mouseY)) return i;
            return -1;
        }

        @Override
        protected void extra(GuiGraphics g, int mouseX, int mouseY) {
            for (int i = 0; i < 3; i++) {
                int x = leftPos + 98, y = topPos + 18 + i * 18;
                ItemStack option = menu.option(i);
                well(g, x, y, 164, 18);
                if (option.isEmpty()) continue;
                if (row(mouseX, mouseY) == i) g.fill(x + 1, y + 1, x + 163, y + 17, 0xFF7A7AB8);
                g.renderItem(option, x + 1, y + 1);
                g.renderItemDecorations(font, option, x + 1, y + 1);
                g.drawString(font, font.plainSubstrByWidth(option.getHoverName().getString(), 141),
                        x + 20, y + 5, 0xFFFFFF);
            }
            if (menu.option(0).isEmpty())
                g.drawString(font, aiStatus(menu.status()), leftPos + 102, topPos + 23, 0xFFFFFF);
        }

        @Override
        protected void renderTooltip(GuiGraphics g, int mouseX, int mouseY) {
            super.renderTooltip(g, mouseX, mouseY);
            int i = row(mouseX, mouseY);
            if (i >= 0 && !menu.option(i).isEmpty()) g.renderTooltip(font, menu.option(i), mouseX, mouseY);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            int i = row(mouseX, mouseY);
            if (button == 0 && i >= 0 && !menu.option(i).isEmpty()) {
                press(i);
                return true;
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }
    }

    static class Engineer extends Base<Compiler> {
        private MultiLineEditBox text;

        Engineer(Compiler menu, Inventory inv, Component title) { super(menu, inv, title, 316, 8); }

        @Override
        protected void init() {
            String old = text == null ? "" : text.getValue();
            super.init();
            text = new MultiLineEditBox(font, leftPos + 180, topPos + 30, 128, 96,
                    Component.literal("Что должен делать предмет и почему?"), Component.literal("Пожелания"));
            text.setCharacterLimit(4000);
            text.setValue(old);
            addRenderableWidget(text);
            button("→", 68, 36, 24, 18, this::submit);
            button("Отправить", 180, 141, 128, 20, this::submit);
        }

        private void submit() {
            Net.note = "";
            if (text.getValue().isBlank()) Net.note = "Напишите пожелание";
            else Net.CHANNEL.sendToServer(new Net.Wish(menu.containerId, text.getValue()));
        }

        private boolean overResult(double mouseX, double mouseY) {
            return isHovering(98, 18, 70, 54, mouseX, mouseY);
        }

        @Override
        protected void extra(GuiGraphics g, int mouseX, int mouseY) {
            int x = leftPos + 98, y = topPos + 18;
            well(g, x, y, 70, 54);
            ItemStack result = menu.option(0);
            if (!result.isEmpty()) {
                g.pose().pushPose();
                g.pose().translate(x + 19, y + 4, 0);
                g.pose().scale(2, 2, 2);
                g.renderItem(result, 0, 0);
                g.pose().popPose();
                g.drawCenteredString(font, font.plainSubstrByWidth(result.getHoverName().getString(), 66),
                        x + 35, y + 42, 0xFFFFFF);
            }
            g.fill(leftPos + 175, topPos + 4, leftPos + 176, topPos + 162, 0xFF555555);
            g.drawString(font, "Пожелания", leftPos + 180, topPos + 6, 0x404040, false);
            g.drawString(font, aiStatus(menu.status()), leftPos + 180, topPos + 18, 0x206020, false);
        }

        @Override
        protected void renderTooltip(GuiGraphics g, int mouseX, int mouseY) {
            super.renderTooltip(g, mouseX, mouseY);
            if (overResult(mouseX, mouseY) && !menu.option(0).isEmpty())
                g.renderTooltip(font, menu.option(0), mouseX, mouseY);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (!text.isMouseOver(mouseX, mouseY)) setFocused(null);
            if (button == 0 && overResult(mouseX, mouseY) && !menu.option(0).isEmpty()) {
                press(0);
                return true;
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }

        /** Пока печатаем, клавиша E не должна закрывать окно. */
        @Override
        public boolean keyPressed(int key, int scan, int modifiers) {
            if (text.isFocused() && key != GLFW.GLFW_KEY_ESCAPE) {
                text.keyPressed(key, scan, modifiers);
                return true;
            }
            return super.keyPressed(key, scan, modifiers);
        }
    }

    static class Decon extends Base<Decompiler> {
        Decon(Decompiler menu, Inventory inv, Component title) { super(menu, inv, title, 176, 8); }

        @Override
        protected void init() {
            super.init();
            button("Разбор", 49, 25, 60, 18, () -> press(Decompiler.APART));
            button("Сборка", 49, 47, 60, 18, () -> press(Decompiler.TOGETHER));
        }
    }
}
