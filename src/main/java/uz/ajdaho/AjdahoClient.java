package uz.ajdaho;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import net.minecraft.util.Identifier;

public class AjdahoClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(AjdahoMod.AJDAHO, context -> {
            GeoEntityRenderer<AjdahoEntity> renderer = new GeoEntityRenderer<>(context,
                    new DefaultedEntityGeoModel<>(new Identifier("ajdaho", "ajdaho")));
            return renderer;
        });

        KeyBinding roar = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.ajdaho.roar", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, "category.ajdaho"));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            boolean pressed = false;
            while (roar.wasPressed()) pressed = true;
            if (client.player == null || !(client.player.getVehicle() instanceof AjdahoEntity dragon)) return;
            dragon.ascending = client.options.jumpKey.isPressed();
            if (pressed) ClientPlayNetworking.send(AjdahoMod.ROAR_PACKET, PacketByteBufs.empty());
        });
    }
}
