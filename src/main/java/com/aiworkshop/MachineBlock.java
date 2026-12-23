package com.aiworkshop;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public class MachineBlock extends Block {
    enum Kind { WORKBENCH, COMPILER, DECOMPILER }
    private final Kind kind;

    MachineBlock(Kind kind, Properties p) { super(p); this.kind = kind; }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp) {
            switch (kind) {
                case WORKBENCH -> sp.openMenu(new SimpleMenuProvider(
                        (id, inv, p) -> new WorkbenchMenu(id, inv), Component.literal("ИИ-верстак")));
                case COMPILER -> Compiler.start(sp);
                case DECOMPILER -> Decompiler.run(sp);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
