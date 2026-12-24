package com.aiworkshop;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

/** Осколки и атомы: помнят, из какого предмета получены. */
public class PartItem extends Item {
    PartItem(Properties p) { super(p); }

    static ItemStack of(Item part, String source, int count) {
        ItemStack s = new ItemStack(part, count);
        s.getOrCreateTag().putString("source", source);
        return s;
    }

    static String source(ItemStack s) { return s.getTag() == null ? "" : s.getTag().getString("source"); }

    static Item item(String source) {
        ResourceLocation id = ResourceLocation.tryParse(source);
        Item found = id == null ? null : ForgeRegistries.ITEMS.getValue(id);
        return found == null ? Items.AIR : found;
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable(getDescriptionId(), new ItemStack(item(source(stack))).getHoverName());
    }

    static int color(ItemStack s) {
        String id = source(s);
        if (id.contains("diamond")) return 0x5DECF5;
        if (id.contains("emerald")) return 0x17DD62;
        if (id.contains("gold")) return 0xFDF55F;
        if (id.contains("iron")) return 0xD8D8D8;
        if (id.contains("copper")) return 0xE77C56;
        if (id.contains("redstone")) return 0xFF3A2F;
        if (id.contains("lapis")) return 0x3B6BD6;
        if (id.contains("coal")) return 0x555555;
        return 0x808080 | (id.hashCode() & 0x7F7F7F);
    }
}
