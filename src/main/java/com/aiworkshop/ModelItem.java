package com.aiworkshop;

import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import java.util.function.Consumer;

public class ModelItem extends Item {
    ModelItem(Properties p) { super(p); }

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
        public void initializeClient(Consumer<IClientItemExtensions> consumer) { consumer.accept(extensions()); }
    }
}
