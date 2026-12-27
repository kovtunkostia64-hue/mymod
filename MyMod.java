package com.mymod;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class MyMod implements ClientModInitializer {
    public static KeyBinding zoom;
    public static boolean zoomEnabled = true;
    private static KeyBinding toggle, menu;
    private static boolean showHud = true;
    private static final String[] NAMES = {"FPS", "XYZ", "WASD", "Zoom", "CPS", "Ping", "Clock", "Armor", "AutoSprint",
            "Trails", "China Hat", "Jump Circle", "Hit FX", "Hit Sound", "Crosshair", "Target HUD", "Potions", "Watermark"};
    private static final boolean[] ON = {true, true, true, true, true, true, true, true, false,
            false, false, true, true, true, false, true, true, true};
    private static final ArrayDeque<Long> left = new ArrayDeque<>(), right = new ArrayDeque<>();
    private static boolean leftWas, rightWas, wasOnGround;
    private static int textY;

    @Override
    public void onInitializeClient() {
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("mymod", "main"));
        zoom = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.mymod.zoom", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_C, category));
        toggle = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.mymod.hud", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_H, category));
        menu = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "Mod menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));

        ClientTickEvents.END_CLIENT_TICK.register(MyMod::tick);
        HudElementRegistry.addLast(Identifier.of("mymod", "hud"), (context, tickCounter) -> render(context));

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient()) {
                if (ON[12]) {
                    for (int i = 0; i < 15; i++) {
                        particle(ParticleTypes.CRIT, entity.getX() + Math.random() - 0.5,
                                entity.getY() + Math.random() * 1.8, entity.getZ() + Math.random() - 0.5);
                    }
                }
                if (ON[13]) player.playSound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 0.5f, 1.5f);
            }
            return ActionResult.PASS;
        });
    }

    private static void particle(ParticleEffect effect, double x, double y, double z) {
        MinecraftClient.getInstance().world.addParticleClient(effect, x, y, z, 0, 0, 0);
    }

    private static void ring(double x, double y, double z, double radius, int points) {
        DustParticleEffect dust = new DustParticleEffect(0x3DDC84, 0.6f);
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points;
            particle(dust, x + Math.cos(a) * radius, y, z + Math.sin(a) * radius);
        }
    }

    private static void tick(MinecraftClient client) {
        while (toggle.wasPressed()) showHud = !showHud;
        while (menu.wasPressed()) client.setScreen(new Menu());
        if (client.player == null || client.world == null) return;
        if (ON[8] && client.currentScreen == null) client.options.sprintKey.setPressed(true);

        double x = client.player.getX(), y = client.player.getY(), z = client.player.getZ();
        if (ON[9] && client.player.getVelocity().horizontalLengthSquared() > 0.005) {
            particle(new DustParticleEffect(0x3DDC84, 1.0f), x, y + 0.2, z);
        }
        if (ON[10] && !client.options.getPerspective().isFirstPerson()) {
            for (int i = 0; i < 4; i++) ring(x, y + client.player.getHeight() + 0.25 - i * 0.08, z, 0.05 + i * 0.18, 4 + i * 6);
        }
        if (ON[11] && wasOnGround && !client.player.isOnGround() && client.player.getVelocity().y > 0) {
            ring(x, y + 0.05, z, 0.8, 30);
        }
        wasOnGround = client.player.isOnGround();
    }

    private static void render(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!showHud || client.player == null || client.options.hudHidden) return;
        int w = context.getScaledWindowWidth(), h = context.getScaledWindowHeight();

        boolean l = client.options.attackKey.isPressed(), r = client.options.useKey.isPressed();
        long now = System.currentTimeMillis();
        if (l && !leftWas) left.add(now);
        if (r && !rightWas) right.add(now);
        leftWas = l;
        rightWas = r;
        while (!left.isEmpty() && now - left.peek() > 1000) left.poll();
        while (!right.isEmpty() && now - right.peek() > 1000) right.poll();

        textY = 5;
        if (ON[17]) line(context, "MY CLIENT", 0xFF3DDC84);
        if (ON[0]) line(context, "FPS: " + client.getCurrentFps());
        if (ON[1]) {
            line(context, String.format("XYZ: %.1f / %.1f / %.1f",
                    client.player.getX(), client.player.getY(), client.player.getZ()));
            line(context, "Facing: " + client.player.getHorizontalFacing().asString());
        }
        if (ON[4]) line(context, "CPS: " + left.size() + " | " + right.size());
        if (ON[5] && client.getNetworkHandler() != null) {
            PlayerListEntry entry = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
            if (entry != null) line(context, "Ping: " + entry.getLatency() + " ms");
        }
        if (ON[6]) line(context, LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")));
        if (ON[16]) {
            for (StatusEffectInstance e : client.player.getStatusEffects()) {
                String time = e.isInfinite() ? "∞" : e.getDuration() / 20 + "s";
                line(context, e.getEffectType().value().getName().getString() + " " + (e.getAmplifier() + 1) + ": " + time);
            }
        }
        if (ON[2]) {
            int y = textY + 4;
            key(context, "W", client.options.forwardKey, 27, y);
            key(context, "A", client.options.leftKey, 5, y + 22);
            key(context, "S", client.options.backKey, 27, y + 22);
            key(context, "D", client.options.rightKey, 49, y + 22);
        }
        if (ON[7]) {
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            for (int i = 0; i < slots.length; i++) {
                ItemStack stack = client.player.getEquippedStack(slots[i]);
                context.drawItem(stack, w - 22, h / 2 - 36 + i * 18);
                context.drawStackOverlay(client.textRenderer, stack, w - 22, h / 2 - 36 + i * 18);
            }
        }
        if (ON[14]) {
            int cx = w / 2, cy = h / 2;
            context.fill(cx - 8, cy, cx - 3, cy + 1, 0xFF3DDC84);
            context.fill(cx + 4, cy, cx + 9, cy + 1, 0xFF3DDC84);
            context.fill(cx, cy - 8, cx + 1, cy - 3, 0xFF3DDC84);
            context.fill(cx, cy + 4, cx + 1, cy + 9, 0xFF3DDC84);
        }
        if (ON[15] && client.targetedEntity instanceof LivingEntity target) {
            int x = w / 2 + 16, y = h / 2 + 8;
            float part = Math.min(1, target.getHealth() / target.getMaxHealth());
            context.fill(x, y, x + 120, y + 28, 0xC0101018);
            context.drawTextWithShadow(client.textRenderer, target.getName().getString(), x + 5, y + 5, 0xFFFFFFFF);
            context.fill(x + 5, y + 18, x + 5 + (int) (110 * part), y + 23, 0xFF3DDC84);
        }
    }

    private static void line(DrawContext context, String text) {
        line(context, text, 0xFFFFFFFF);
    }

    private static void line(DrawContext context, String text, int color) {
        context.drawTextWithShadow(MinecraftClient.getInstance().textRenderer, text, 5, textY, color);
        textY += 12;
    }

    private static void key(DrawContext context, String name, KeyBinding key, int x, int y) {
        context.fill(x, y, x + 20, y + 20, key.isPressed() ? 0xC0FFFFFF : 0x80000000);
        context.drawTextWithShadow(MinecraftClient.getInstance().textRenderer, name, x + 7, y + 6,
                key.isPressed() ? 0xFF000000 : 0xFFFFFFFF);
    }

    private static class Menu extends Screen {
        Menu() {
            super(Text.literal("My Mod"));
        }

        private int cardX(int i) {
            return width / 2 - 141 + (i % 3) * 96;
        }

        private int cardY(int i) {
            return height / 2 - 72 + (i / 3) * 28;
        }

        private boolean over(int i, double mx, double my) {
            return mx >= cardX(i) && mx < cardX(i) + 90 && my >= cardY(i) && my < cardY(i) + 24;
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY, float delta) {
            int x0 = width / 2 - 149, y0 = height / 2 - 98;
            context.fill(x0, y0, x0 + 298, y0 + 198, 0xE0101018);
            context.fill(x0, y0, x0 + 298, y0 + 2, 0xFF3DDC84);
            context.drawCenteredTextWithShadow(textRenderer, "MY CLIENT", width / 2, y0 + 10, 0xFFFFFFFF);
            for (int i = 0; i < NAMES.length; i++) {
                int x = cardX(i), y = cardY(i);
                context.fill(x, y, x + 90, y + 24, over(i, mouseX, mouseY) ? 0xFF34344A : 0xFF22222E);
                context.fill(x, y + 22, x + 90, y + 24, ON[i] ? 0xFF3DDC84 : 0xFF555566);
                context.drawCenteredTextWithShadow(textRenderer, NAMES[i], x + 45, y + 8,
                        ON[i] ? 0xFF3DDC84 : 0xFF999999);
            }
            super.render(context, mouseX, mouseY, delta);
        }

        @Override
        public boolean mouseClicked(net.minecraft.client.gui.Click click, boolean doubled) {
            for (int i = 0; i < NAMES.length; i++) {
                if (click.button() == 0 && over(i, click.x(), click.y())) {
                    ON[i] = !ON[i];
                    if (i == 3) zoomEnabled = ON[i];
                    if (i == 8 && !ON[i]) client.options.sprintKey.setPressed(false);
                    return true;
                }
            }
            return super.mouseClicked(click, doubled);
        }

        @Override
        public boolean shouldPause() {
            return false;
        }
    }
}
