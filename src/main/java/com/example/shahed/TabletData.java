package com.example.shahed;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Дані планшета (прив'язка) зберігаються в самому предметі, тому кожен планшет окремий. */
public final class TabletData {
    private TabletData() {}

    public static CompoundTag read(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? new CompoundTag() : data.copyTag();
    }

    public static void write(ItemStack stack, CompoundTag tag) {
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static ItemStack find(Player player) {
        ItemStack main = player.getMainHandItem();
        if (main.is(ShahedMod.TABLET)) return main;
        ItemStack off = player.getOffhandItem();
        if (off.is(ShahedMod.TABLET)) return off;
        return ItemStack.EMPTY;
    }
}
