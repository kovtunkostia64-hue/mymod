package com.mymod;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class MyMod implements ClientModInitializer {
    public static KeyBinding zoom;
    private static KeyBinding toggle;
    private static boolean showHud = true;

    @Override
    public void onInitializeClient() {
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("mymod", "main"));
        zoom = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.mymod.zoom", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_C, category));
        toggle = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.mymod.hud", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_H, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggle.wasPressed()) showHud = !showHud;
        });
        HudElementRegistry.addLast(Identifier.of("mymod", "hud"), (context, tickCounter) -> render(context));
    }

    private static void render(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!showHud || client.player == null || client.options.hudHidden) return;

        line(context, "FPS: " + client.getCurrentFps(), 5);
        line(context, String.format("XYZ: %.1f / %.1f / %.1f",
                client.player.getX(), client.player.getY(), client.player.getZ()), 17);
        line(context, "Facing: " + client.player.getHorizontalFacing().asString(), 29);

        key(context, "W", client.options.forwardKey, 27, 45);
        key(context, "A", client.options.leftKey, 5, 67);
        key(context, "S", client.options.backKey, 27, 67);
        key(context, "D", client.options.rightKey, 49, 67);
    }

    private static void line(DrawContext context, String text, int y) {
        context.drawTextWithShadow(MinecraftClient.getInstance().textRenderer, text, 5, y, 0xFFFFFFFF);
    }

    private static void key(DrawContext context, String name, KeyBinding key, int x, int y) {
        context.fill(x, y, x + 20, y + 20, key.isPressed() ? 0xC0FFFFFF : 0x80000000);
        context.drawTextWithShadow(MinecraftClient.getInstance().textRenderer, name, x + 7, y + 6,
                key.isPressed() ? 0xFF000000 : 0xFFFFFFFF);
    }
}
