package com.aiworkshop;

import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import java.util.function.Consumer;

/** Предмет, созданный ИИ: имя, текстура, инструмент берутся из его данных. */
public class ModelItem extends Item {
    ModelItem(Properties p) { super(p); }

    @Override
    public Component getName(ItemStack stack) {
        String name = Abilities.data(stack).getString("name");
        return name.isEmpty() ? super.getName(stack) : Component.literal(name);
    }

    @Override
    public int getMaxStackSize(ItemStack stack) { return Abilities.data(stack).getBoolean("single") ? 1 : 16; }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        return Abilities.toolFits(stack, state) ? 8.0f : 1.0f;
    }

    @Override
    public boolean isCorrectToolForDrops(ItemStack stack, BlockState state) { return Abilities.toolFits(stack, state); }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) { consumer.accept(extensions()); }

    private static IClientItemExtensions extensions() {
        return new IClientItemExtensions() {
            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() { return ClientRender.itemRenderer(); }
        };
    }

    static class Placeable extends BlockItem {
        Placeable(Block block, Properties p) { super(block, p); }

        @Override
        public Component getName(ItemStack stack) {
            String name = Abilities.data(stack).getString("name");
            return name.isEmpty() ? super.getName(stack) : Component.literal(name);
        }

        @Override
        public void initializeClient(Consumer<IClientItemExtensions> consumer) { consumer.accept(extensions()); }
    }
}
