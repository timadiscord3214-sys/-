package com.example.razvod;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.MinecraftClient;

public class RazvodClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(Razvod.COP, CopRenderer::new);
        Razvod.openScreen = () -> {
            MinecraftClient.getInstance().setScreen(new PhoneScreen());
            PhoneScreen.send("open");
        };
        ClientPlayNetworking.registerGlobalReceiver(Razvod.STATE, (client, handler, buf, sender) -> {
            int money = buf.readInt();
            int suspicion = buf.readInt();
            int dialog = buf.readInt();
            int doubt = buf.readInt();
            String line = buf.readString();
            String[] opts = { buf.readString(), buf.readString(), buf.readString() };
            String msg = buf.readString();
            client.execute(() -> PhoneScreen.update(money, suspicion, dialog, doubt, line, opts, msg));
        });
    }
}
