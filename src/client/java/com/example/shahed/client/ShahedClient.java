package com.example.shahed.client;

import com.example.shahed.ShahedMod;
import com.example.shahed.TabletItem;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;

public class ShahedClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // Дрон малюється його предметною 3D-моделлю (поки що завжди повернутою до камери).
        EntityRendererRegistry.register(ShahedMod.DRONE, ctx -> new ThrownItemRenderer<>(ctx, 3.0f, true));
        TabletItem.screenOpener = hand -> Minecraft.getInstance().setScreen(new TabletScreen());
    }
}
