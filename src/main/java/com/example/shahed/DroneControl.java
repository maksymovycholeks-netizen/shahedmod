package com.example.shahed;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Серверна логіка планшета: запуск, камера, відновлення гравця після камери. */
public final class DroneControl {
    private DroneControl() {}

    public static final double RANGE_SIMPLE = 1000.0;
    public static final double RANGE_JET = 3000.0;

    private record Session(UUID drone, ResourceKey<Level> level, double x, double y, double z,
                            float yaw, float pitch, boolean wasInvulnerable) {}

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    private static void msg(ServerPlayer p, String text) {
        p.displayClientMessage(Component.literal(text), true);
    }

    public static void handle(ServerPlayer player, TabletActionPayload payload) {
        ItemStack tablet = TabletData.find(player);
        if (tablet.isEmpty()) return;
        if (payload.action() == 0) {
            launch(player, tablet, payload);
        } else if (payload.action() == 1) {
            camera(player, tablet);
        }
    }

    // ---------------- Програма 1: координати ----------------
    private static void launch(ServerPlayer player, ItemStack tablet, TabletActionPayload p) {
        CompoundTag tag = TabletData.read(tablet);
        if (!tag.contains("launcher")) {
            msg(player, "Планшет не прив'язано. ПКМ планшетом по поставленому шахеду.");
            return;
        }
        if (tag.contains("drone")) {
            msg(player, "Дрон уже запущено. Для нового запуску прив'яжіть планшет до іншого шахеда.");
            return;
        }
        if (!Double.isFinite(p.x()) || !Double.isFinite(p.z()) || Double.isInfinite(p.y())) {
            msg(player, "Невірні координати.");
            return;
        }
        ServerLevel level = (ServerLevel) player.level();
        if (!tag.getStringOr("dim", "").equals(level.dimension().toString())) {
            msg(player, "Шахед знаходиться в іншому вимірі.");
            return;
        }
        BlockPos pos = BlockPos.of(tag.getLongOr("launcher", 0L));
        if (!level.hasChunkAt(pos)) {
            msg(player, "Пускова установка занадто далеко (чанк не завантажено).");
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof LauncherBlock lb) || !state.getValue(LauncherBlock.LOADED)) {
            msg(player, "Шахеда на установці немає.");
            return;
        }
        boolean jet = lb.jet;
        double range = jet ? RANGE_JET : RANGE_SIMPLE;
        double ox = pos.getX() + 0.5, oz = pos.getZ() + 0.5;
        double dist = Math.hypot(p.x() - ox, p.z() - oz);
        if (dist > range) {
            msg(player, "Ціль поза радіусом дрона (" + (int) range + " блоків).");
            return;
        }
        if (dist < 5) {
            msg(player, "Ціль занадто близько.");
            return;
        }

        DroneEntity drone = new DroneEntity(ShahedMod.DRONE, level);
        drone.setPos(ox, pos.getY() + 1.3, oz);
        drone.configure(jet, p.x(), p.y(), p.z());
        level.addFreshEntity(drone);

        // Рампа стає порожньою і зникає через 5 секунд.
        level.setBlock(pos, state.setValue(LauncherBlock.LOADED, false), 3);
        level.scheduleTick(pos, state.getBlock(), LauncherBlock.DISAPPEAR_TICKS);

        if (jet) {
            level.playSound(null, pos, SoundEvents.BLAZE_SHOOT, SoundSource.NEUTRAL, 6.0f, 0.5f);
        } else {
            level.playSound(null, pos, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.NEUTRAL, 5.0f, 0.7f);
        }

        tag.putString("drone", drone.getUUID().toString());
        TabletData.write(tablet, tag);
        msg(player, "Дрон запущено. Програма 2 - камера.");
    }

    // ---------------- Програма 2: камера ----------------
    private static void camera(ServerPlayer player, ItemStack tablet) {
        CompoundTag tag = TabletData.read(tablet);
        String s = tag.getStringOr("drone", "");
        if (s.isEmpty()) {
            msg(player, "Спочатку запустіть дрон (програма 1).");
            return;
        }
        ServerLevel level = (ServerLevel) player.level();
        Entity e = null;
        try {
            e = level.getEntity(UUID.fromString(s));
        } catch (IllegalArgumentException ignored) {
        }
        if (!(e instanceof DroneEntity drone) || !drone.isAlive()) {
            tag.remove("drone");
            TabletData.write(tablet, tag);
            msg(player, "Зв'язок із дроном втрачено.");
            return;
        }
        endFor(player); // якщо вже була камера
        SESSIONS.put(player.getUUID(), new Session(drone.getUUID(), level.dimension(),
                player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot(),
                player.isInvulnerable()));
        player.setInvulnerable(true); // щоб не померти від падіння/задухи, поки камера на дроні
        player.setCamera(drone);
        msg(player, "Камера дрона підключена. Shift - вийти.");
    }

    // ---------------- Сесії камери ----------------
    public static void tick(MinecraftServer server) {
        if (SESSIONS.isEmpty()) return;
        Iterator<Map.Entry<UUID, Session>> it = SESSIONS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Session> entry = it.next();
            Session s = entry.getValue();
            ServerPlayer pl = server.getPlayerList().getPlayer(entry.getKey());
            if (pl == null) {
                it.remove();
                continue;
            }
            ServerLevel lvl = server.getLevel(s.level());
            Entity e = lvl == null ? null : lvl.getEntity(s.drone());
            if (e == null || !e.isAlive() || pl.getCamera() == pl) {
                it.remove();
                finish(pl, s, e == null || !e.isAlive() ? "Зв'язок втрачено. Камеру вимкнено." : "Камеру вимкнено.");
                continue;
            }
            pl.resetFallDistance();
            if (pl.tickCount % 5 == 0 && e instanceof DroneEntity d) {
                pl.displayClientMessage(Component.literal(String.format(
                        "КАМЕРА ДРОНА | висота %d | до цілі %d м | Shift - вийти",
                        (int) d.getY(), (int) d.distanceToTarget())), true);
            }
        }
    }

    private static void finish(ServerPlayer pl, Session s, String text) {
        pl.setInvulnerable(s.wasInvulnerable());
        if (pl.getCamera() != pl) pl.setCamera(pl);
        pl.connection.teleport(s.x(), s.y(), s.z(), s.yaw(), s.pitch());
        pl.resetFallDistance();
        if (text != null) msg(pl, text);
    }

    /** Викликається, коли дрон вибухає: усім глядачам камера вимикається, гравців повертає назад. */
    public static void endSessionsFor(DroneEntity drone) {
        if (!(drone.level() instanceof ServerLevel sl)) return;
        MinecraftServer server = sl.getServer();
        Iterator<Map.Entry<UUID, Session>> it = SESSIONS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Session> entry = it.next();
            if (!entry.getValue().drone().equals(drone.getUUID())) continue;
            it.remove();
            ServerPlayer pl = server.getPlayerList().getPlayer(entry.getKey());
            if (pl != null) finish(pl, entry.getValue(), "Зв'язок втрачено. Камеру вимкнено.");
        }
    }

    public static void endFor(ServerPlayer player) {
        Session s = SESSIONS.remove(player.getUUID());
        if (s != null) finish(player, s, null);
    }

    public static void endAll(MinecraftServer server) {
        for (Map.Entry<UUID, Session> entry : SESSIONS.entrySet()) {
            ServerPlayer pl = server.getPlayerList().getPlayer(entry.getKey());
            if (pl != null) finish(pl, entry.getValue(), null);
        }
        SESSIONS.clear();
    }
}
