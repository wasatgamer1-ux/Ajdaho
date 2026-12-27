package uz.ajdaho;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;
import software.bernie.geckolib.GeckoLib;

public class AjdahoMod implements ModInitializer {
    public static final Identifier ROAR_PACKET = new Identifier("ajdaho", "roar");

    public static final EntityType<AjdahoEntity> AJDAHO = Registry.register(
            Registries.ENTITY_TYPE, new Identifier("ajdaho", "ajdaho"),
            FabricEntityTypeBuilder.create(SpawnGroup.CREATURE, AjdahoEntity::new)
                    .dimensions(EntityDimensions.fixed(2.5f, 2.5f))
                    .trackRangeChunks(10)
                    .build());

    @Override
    public void onInitialize() {
        GeckoLib.initialize();
        FabricDefaultAttributeRegistry.register(AJDAHO, AjdahoEntity.createAttributes());

        Item egg = Registry.register(Registries.ITEM, new Identifier("ajdaho", "ajdaho_spawn_egg"),
                new SpawnEggItem(AJDAHO, 0x7A1F1F, 0xE8A33D, new Item.Settings()));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.SPAWN_EGGS).register(entries -> entries.add(egg));

        ServerPlayNetworking.registerGlobalReceiver(ROAR_PACKET, (server, player, handler, buf, sender) ->
                server.execute(() -> {
                    if (player.getVehicle() instanceof AjdahoEntity dragon) dragon.roar(player);
                }));
    }
}
