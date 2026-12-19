package com.example.shahed;

import java.util.function.Consumer;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public class TabletItem extends Item {
    /** Виставляється клієнтським кодом: відкриває екран планшета. */
    public static Consumer<InteractionHand> screenOpener = hand -> {};

    public TabletItem(Properties properties) {
        super(properties);
    }

    /** ПКМ планшетом по встановленому шахеду - прив'язка. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof LauncherBlock launcher && state.getValue(LauncherBlock.LOADED)) {
            Player player = context.getPlayer();
            if (!level.isClientSide() && player != null) {
                ItemStack stack = context.getItemInHand();
                CompoundTag tag = TabletData.read(stack);
                tag.putLong("launcher", pos.asLong());
                tag.putString("dim", level.dimension().toString());
                tag.putBoolean("jet", launcher.jet);
                tag.remove("drone");
                TabletData.write(stack, tag);
                player.displayClientMessage(Component.literal(
                        "Планшет прив'язано до " + (launcher.jet ? "реактивного" : "простого")
                                + " шахеда. ПКМ у повітря - відкрити програми."), true);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    /** ПКМ у повітря - відкрити програми планшета. */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            screenOpener.accept(hand);
        }
        return InteractionResult.SUCCESS;
    }
}
