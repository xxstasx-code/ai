package com.aiworkshop;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.*;

@Mod(AiWorkshop.ID)
public class AiWorkshop {
    public static final String ID = "aiworkshop";
    static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ID);
    static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);

    static final RegistryObject<Block> WORKBENCH = block("ai_workbench", MachineBlock.Kind.WORKBENCH);
    static final RegistryObject<Block> COMPILER = block("compiler", MachineBlock.Kind.COMPILER);
    static final RegistryObject<Block> DECOMPILER = block("decompiler", MachineBlock.Kind.DECOMPILER);

    static final DeferredRegister<BlockEntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ID);
    static final RegistryObject<Item> AI_ITEM = ITEMS.register("ai_item",
            () -> new ModelItem(new Item.Properties().stacksTo(16)));
    static final RegistryObject<Block> AI_BLOCK = BLOCKS.register("ai_block",
            () -> new ModelBlock(BlockBehaviour.Properties.of().strength(1.5f).noOcclusion().noLootTable()));
    static final RegistryObject<Item> AI_BLOCK_ITEM = ITEMS.register("ai_block",
            () -> new ModelItem.Placeable(AI_BLOCK.get(), new Item.Properties().stacksTo(16)));
    static final RegistryObject<BlockEntityType<ModelBlockEntity>> AI_BLOCK_ENTITY = ENTITIES.register("ai_block",
            () -> BlockEntityType.Builder.of(ModelBlockEntity::new, AI_BLOCK.get()).build(null));

    private static RegistryObject<Block> block(String name, MachineBlock.Kind kind) {
        RegistryObject<Block> b = BLOCKS.register(name,
                () -> new MachineBlock(kind, BlockBehaviour.Properties.copy(Blocks.CRAFTING_TABLE)));
        ITEMS.register(name, () -> new BlockItem(b.get(), new Item.Properties()));
        return b;
    }

    public AiWorkshop() {
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        MinecraftForge.EVENT_BUS.addListener(this::unlockRecipes);
        bus.addListener(this::creativeTab);
        MinecraftForge.EVENT_BUS.register(new Abilities());
        MinecraftForge.EVENT_BUS.register(new Compiler());
    }

    private void unlockRecipes(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) p.awardRecipesByKey(new ResourceLocation[] {
                new ResourceLocation(ID, "ai_workbench"), new ResourceLocation(ID, "compiler"),
                new ResourceLocation(ID, "decompiler")});
    }

    private void creativeTab(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            e.accept(WORKBENCH.get());
            e.accept(COMPILER.get());
            e.accept(DECOMPILER.get());
        }
    }
}
