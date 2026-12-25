package com.aiworkshop;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.*;

@Mod(AiWorkshop.ID)
public class AiWorkshop {
    public static final String ID = "aiworkshop";
    static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ID);
    static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    static final DeferredRegister<BlockEntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ID);
    static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, ID);

    static final RegistryObject<Block> WORKBENCH = block("ai_workbench", MachineBlock.Kind.WORKBENCH);
    static final RegistryObject<Block> COMPILER = block("compiler", MachineBlock.Kind.COMPILER);
    static final RegistryObject<Block> DECOMPILER = block("decompiler", MachineBlock.Kind.DECOMPILER);

    static final RegistryObject<Item> AI_ITEM = ITEMS.register("ai_item",
            () -> new ModelItem(new Item.Properties().stacksTo(16)));
    static final RegistryObject<Block> AI_BLOCK = BLOCKS.register("ai_block",
            () -> new ModelBlock(BlockBehaviour.Properties.of().strength(1.5f).noOcclusion().noLootTable()));
    static final RegistryObject<Item> AI_BLOCK_ITEM = ITEMS.register("ai_block",
            () -> new ModelItem.Placeable(AI_BLOCK.get(), new Item.Properties().stacksTo(16)));
    static final RegistryObject<BlockEntityType<ModelBlockEntity>> AI_BLOCK_ENTITY = ENTITIES.register("ai_block",
            () -> BlockEntityType.Builder.of(ModelBlockEntity::new, AI_BLOCK.get()).build(null));

    static final RegistryObject<Item> SHARD = ITEMS.register("shard", () -> new PartItem(new Item.Properties()));
    static final RegistryObject<Item> ATOM = ITEMS.register("atom", () -> new PartItem(new Item.Properties()));

    static final RegistryObject<MenuType<WorkbenchMenu>> WORKBENCH_MENU = MENUS.register("ai_workbench",
            () -> IForgeMenuType.create((id, inv, data) -> new WorkbenchMenu(id, inv)));
    static final RegistryObject<MenuType<Compiler>> COMPILER_MENU = MENUS.register("compiler",
            () -> IForgeMenuType.create((id, inv, data) -> new Compiler(id, inv)));
    static final RegistryObject<MenuType<Decompiler>> DECOMPILER_MENU = MENUS.register("decompiler",
            () -> IForgeMenuType.create((id, inv, data) -> new Decompiler(id, inv)));

    static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
    static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.aiworkshop"))
            .icon(() -> new ItemStack(WORKBENCH.get()))
            .displayItems((params, out) -> {
                out.accept(WORKBENCH.get());
                out.accept(COMPILER.get());
                out.accept(DECOMPILER.get());
                for (ItemStack example : Offline.examples()) out.accept(example);
                out.accept(PartItem.of(SHARD.get(), "minecraft:diamond", 1));
                out.accept(PartItem.of(ATOM.get(), "minecraft:diamond", 1));
            })
            .build());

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
        MENUS.register(bus);
        TABS.register(bus);
        MinecraftForge.EVENT_BUS.register(new Abilities());
        MinecraftForge.EVENT_BUS.addListener(this::unlockRecipes);
        MinecraftForge.EVENT_BUS.addListener(this::registerCommands);
        Net.register();
        AiClient.ensureConfig();
    }

    private void registerCommands(RegisterCommandsEvent e) { Scripts.register(e.getDispatcher()); }

    private void unlockRecipes(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) p.awardRecipesByKey(new ResourceLocation[] {
                new ResourceLocation(ID, "ai_workbench"), new ResourceLocation(ID, "compiler"),
                new ResourceLocation(ID, "decompiler")});
    }
}
