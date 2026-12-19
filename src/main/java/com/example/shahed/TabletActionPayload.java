package com.example.shahed;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** action 0 = запуск на координати (y = NaN, якщо Y не вказано), action 1 = підключити камеру. */
public record TabletActionPayload(int action, double x, double y, double z) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<TabletActionPayload> TYPE =
            new CustomPacketPayload.Type<>(ShahedMod.id("tablet_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TabletActionPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TabletActionPayload::action,
            ByteBufCodecs.DOUBLE, TabletActionPayload::x,
            ByteBufCodecs.DOUBLE, TabletActionPayload::y,
            ByteBufCodecs.DOUBLE, TabletActionPayload::z,
            TabletActionPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
