package com.example.shahed;

import java.util.function.Function;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

public class ShahedMod implements ModInitializer {
    public static final String MOD_ID = "shahedmod";

    public static Block LAUNCHER_STANDARD;
    public static Block LAUNCHER_JET;
    public static Item PROPELLER_SHAHED;
    public static Item JET_SHAHED;
    public static Item TABLET;
    public static EntityType<DroneEntity> DRONE;

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    private static Block registerBlock(String name, boolean jet) {
        Identifier id = id(name);
        BlockBehaviour.Properties props = BlockBehaviour.Properties.of()
                .setId(ResourceKey.create(Registries.BLOCK, id))
                .strength(2.0f)
                .sound(SoundType.METAL)
                .noOcclusion();
        return Registry.register(BuiltInRegistries.BLOCK, id, new LauncherBlock(props, jet));
    }

    private static Item registerItem(String name, Function<Item.Properties, Item> factory) {
        Identifier id = id(name);
        Item.Properties props = new Item.Properties()
                .setId(ResourceKey.create(Registries.ITEM, id))
                .stacksTo(1); // не стакаються
        return Registry.register(BuiltInRegistries.ITEM, id, factory.apply(props));
    }

    @Override
    public void onInitialize() {
        LAUNCHER_STANDARD = registerBlock("launcher_standard", false);
        LAUNCHER_JET = registerBlock("launcher_jet", true);

        // Шахед = предмет, який ставить пускову установку вже із шахедом на ній.
        PROPELLER_SHAHED = registerItem("propeller_shahed", p -> new BlockItem(LAUNCHER_STANDARD, p));
        JET_SHAHED = registerItem("jet_shahed", p -> new BlockItem(LAUNCHER_JET, p));
        TABLET = registerItem("shahed_tablet", TabletItem::new);

        Identifier droneId = id("drone");
        DRONE = Registry.register(BuiltInRegistries.ENTITY_TYPE, droneId,
                EntityType.Builder.<DroneEntity>of(DroneEntity::new, MobCategory.MISC)
                        .sized(0.9f, 0.4f)
                        .fireImmune()
                        .clientTrackingRange(16)
                        .updateInterval(1)
                        .build(ResourceKey.create(Registries.ENTITY_TYPE, droneId)));

        PayloadTypeRegistry.playC2S().register(TabletActionPayload.TYPE, TabletActionPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(TabletActionPayload.TYPE,
                (payload, context) -> DroneControl.handle(context.player(), payload));

        ServerTickEvents.END_SERVER_TICK.register(DroneControl::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> DroneControl.endFor(handler.getPlayer()));
        ServerLifecycleEvents.SERVER_STOPPING.register(DroneControl::endAll);

        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.COMBAT).register(entries -> {
            entries.accept(TABLET);
            entries.accept(PROPELLER_SHAHED);
            entries.accept(JET_SHAHED);
        });

        System.out.println("[ShahedMod] Loaded.");
    }
}
