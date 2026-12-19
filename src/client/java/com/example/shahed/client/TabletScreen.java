package com.example.shahed.client;

import com.example.shahed.TabletActionPayload;
import com.example.shahed.TabletData;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Екран планшета: головне меню з 2 програмами (координати / камера). */
public class TabletScreen extends Screen {
    private enum Mode { HOME, COORDS, CAMERA }

    private Mode mode = Mode.HOME;
    private EditBox xBox, yBox, zBox;
    private String error = "";

    public TabletScreen() {
        super(Component.literal("Тактичний планшет"));
    }

    private CompoundTag tag() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return new CompoundTag();
        ItemStack stack = TabletData.find(mc.player);
        return stack.isEmpty() ? new CompoundTag() : TabletData.read(stack);
    }

    @Override
    protected void init() {
        int cx = this.width / 2, cy = this.height / 2;
        switch (mode) {
            case HOME -> {
                addRenderableWidget(Button.builder(Component.literal("1. Координати (запуск)"), b -> {
                    mode = Mode.COORDS;
                    error = "";
                    rebuildWidgets();
                }).bounds(cx - 100, cy - 25, 200, 20).build());
                addRenderableWidget(Button.builder(Component.literal("2. Камера дрона"), b -> {
                    mode = Mode.CAMERA;
                    error = "";
                    rebuildWidgets();
                }).bounds(cx - 100, cy + 5, 200, 20).build());
            }
            case COORDS -> {
                xBox = new EditBox(this.font, cx - 100, cy - 30, 62, 20, Component.literal("X"));
                xBox.setHint(Component.literal("X"));
                yBox = new EditBox(this.font, cx - 31, cy - 30, 62, 20, Component.literal("Y"));
                yBox.setHint(Component.literal("Y (необов.)"));
                zBox = new EditBox(this.font, cx + 38, cy - 30, 62, 20, Component.literal("Z"));
                zBox.setHint(Component.literal("Z"));
                addRenderableWidget(xBox);
                addRenderableWidget(yBox);
                addRenderableWidget(zBox);
                addRenderableWidget(Button.builder(Component.literal("Запустити"), b -> launch())
                        .bounds(cx - 100, cy, 200, 20).build());
                addRenderableWidget(Button.builder(Component.literal("Назад"), b -> {
                    mode = Mode.HOME;
                    rebuildWidgets();
                }).bounds(cx - 100, cy + 25, 200, 20).build());
            }
            case CAMERA -> {
                addRenderableWidget(Button.builder(Component.literal("Підключитись до камери"), b -> {
                    ClientPlayNetworking.send(new TabletActionPayload(1, 0, 0, 0));
                    onClose();
                }).bounds(cx - 100, cy - 10, 200, 20).build());
                addRenderableWidget(Button.builder(Component.literal("Назад"), b -> {
                    mode = Mode.HOME;
                    rebuildWidgets();
                }).bounds(cx - 100, cy + 15, 200, 20).build());
            }
        }
    }

    private void launch() {
        try {
            double x = Double.parseDouble(xBox.getValue().trim().replace(',', '.'));
            double z = Double.parseDouble(zBox.getValue().trim().replace(',', '.'));
            String ys = yBox.getValue().trim();
            double y = ys.isEmpty() ? Double.NaN : Double.parseDouble(ys.replace(',', '.'));
            ClientPlayNetworking.send(new TabletActionPayload(0, x, y, z));
            onClose();
        } catch (NumberFormatException e) {
            error = "Невірні координати";
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        int cx = this.width / 2, cy = this.height / 2;
        g.fill(cx - 120, cy - 80, cx + 120, cy + 80, 0xE0101820);
        g.drawCenteredString(this.font, this.title, cx, cy - 72, 0xFFFFFFFF);

        CompoundTag t = tag();
        String link;
        if (t.contains("drone")) link = "Дрон у польоті";
        else if (t.contains("launcher")) link = "Прив'язано: шахед готовий";
        else link = "Не прив'язано (ПКМ по шахеду)";
        g.drawCenteredString(this.font, Component.literal(link), cx, cy - 58, 0xFF9FE870);

        if (mode == Mode.COORDS) {
            boolean jet = t.getBooleanOr("jet", false);
            g.drawCenteredString(this.font,
                    Component.literal("Радіус: " + (jet ? "3000" : "1000") + " блоків"), cx, cy - 45, 0xFFB0B0B0);
            if (!error.isEmpty()) {
                g.drawCenteredString(this.font, Component.literal(error), cx, cy + 55, 0xFFFF6060);
            }
        }
    }
}
