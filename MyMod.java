package com.mymod;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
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
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.debug.gizmo.GizmoDrawing;
import org.lwjgl.glfw.GLFW;

public class MyMod implements ClientModInitializer {
    public static KeyBinding zoom;
    public static boolean zoomEnabled = true;
    private static KeyBinding toggle, menu;
    private static java.util.Set<String> myServers;
    private static boolean showHud = true;
    private static final String[] NAMES = {"FPS", "Координаты", "WASD", "Зум", "CPS", "Пинг", "Часы", "Броня", "Авто-бег",
            "След", "Кит. шляпа", "Круг прыжка", "Эффект удара", "Звук удара", "Прицел", "Цель", "Зелья", "Название", "Яркость",
            "Частицы", "Время", "Без дождя", "Аура", "Крылья", "Блок", "Тонировка", "Триггер-бот", "Амбиенс"};
    private static final boolean[] ON = {true, true, true, true, true, true, true, true, false,
            false, false, true, true, true, false, true, true, true, false,
            false, false, false, false, false, false, false,
            false, false};
    public static float zoomFactor = 4;
    private static final String[] SET_NAMES = {"Сила зума", "Длина следа", "Толщина следа", "Ширина шляпы",
            "Высота шляпы", "Радиус круга", "Частиц удара", "Тон звука", "Длина прицела", "Отступ прицела", "Оттенок",
            "Вид частиц", "Кол-во частиц", "Время суток", "Радиус ауры", "Шапка", "Крылья", "Рюкзак"};
    private static final int[] SET_MODULE = {3, 9, 9, 10, 10, 11, 12, 13, 14, 14, 17, 19, 19, 20, 22, -1, -1, -1};
    private static final float[][] LIMITS = {{2, 10, 1}, {10, 80, 10}, {1, 8, 1}, {0.3f, 1.2f, 0.1f},
            {0.15f, 0.8f, 0.05f}, {0.4f, 2, 0.2f}, {5, 50, 5}, {0.5f, 2, 0.25f}, {2, 12, 1}, {1, 10, 1}, {0, 3, 1},
            {0, 3, 1}, {1, 20, 1}, {0, 23000, 1000}, {0.5f, 2, 0.25f},
            {0, 5, 1}, {0, 4, 1}, {0, 3, 1}};
    private static final float[] VAL = {4, 30, 3, 0.6f, 0.35f, 0.8f, 15, 1.5f, 5, 3, 0, 0, 5, 18000, 1, 0, 0, 0};
    private static final int[] PALETTE = {0xA855F7, 0x7C3AED, 0xC084FC, 0xD946EF};
    private static boolean brightWas;

    private static Text font(String value) {
        return Text.literal(Lang.en(value)).styled(style -> style.withFont(
                new net.minecraft.text.StyleSpriteSource.Font(Identifier.of("minecraft", "uniform"))));
    }

    private static int accent() {
        return PALETTE[(int) VAL[10]];
    }

    private static boolean hasSettings(int module) {
        for (int m : SET_MODULE) if (m == module) return true;
        return false;
    }

    private static java.nio.file.Path settingsFile() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("mymod-settings.txt");
    }

    private static void saveSettings() {
        ArrayList<String> out = new ArrayList<>();
        for (float v : VAL) out.add(String.valueOf(v));
        try {
            java.nio.file.Files.write(settingsFile(), out);
        } catch (java.io.IOException ignored) {
        }
        zoomFactor = VAL[0];
    }

    private static void loadSettings() {
        try {
            var in = java.nio.file.Files.readAllLines(settingsFile());
            for (int i = 0; i < in.size() && i < VAL.length; i++) {
                VAL[i] = Math.max(LIMITS[i][0], Math.min(LIMITS[i][1], Float.parseFloat(in.get(i))));
            }
        } catch (java.io.IOException | RuntimeException ignored) {
        }
        zoomFactor = VAL[0];
        ON[10] = VAL[15] > 0;
        ON[23] = VAL[16] > 0;
    }

    private static final ArrayDeque<Long> left = new ArrayDeque<>(), right = new ArrayDeque<>();
    private static final ArrayList<Vec3d> trail = new ArrayList<>();
    private static boolean leftWas, rightWas, wasOnGround;

    @Override
    public void onInitializeClient() {
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("mymod", "main"));
        zoom = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.mymod.zoom", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_C, category));
        toggle = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.mymod.hud", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_H, category));
        menu = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "Mod menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));

        Extras.init();
        load();
        loadSettings();
        ClientTickEvents.END_CLIENT_TICK.register(MyMod::tick);
        HudElementRegistry.addLast(Identifier.of("mymod", "hud"), (context, tickCounter) -> render(context));
        // hide the vanilla crosshair while ours is on
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, vanilla -> (context, tickCounter) -> {
            if (!(showHud && ON[14])) vanilla.render(context, tickCounter);
        });
        WorldRenderEvents.BEFORE_ENTITIES.register(context -> drawWorld());

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient()) {
                if (ON[12]) {
                    for (int i = 0; i < (int) VAL[6]; i++) {
                        MinecraftClient.getInstance().world.addParticleClient(ParticleTypes.CRIT,
                                entity.getX() + Math.random() - 0.5, entity.getY() + Math.random() * 1.8,
                                entity.getZ() + Math.random() - 0.5, 0, 0, 0);
                    }
                }
                if (ON[13]) player.playSound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 0.5f, VAL[7]);
            }
            return ActionResult.PASS;
        });
    }

    private static boolean isMyServer(String address) {
        if (myServers == null) {
            myServers = new java.util.HashSet<>();
            try {
                var path = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("mymod-servers.txt");
                for (String line : java.nio.file.Files.readAllLines(path)) myServers.add(line.trim().toLowerCase());
            } catch (java.io.IOException ignored) {
            }
        }
        return myServers.contains(address.toLowerCase());
    }

    private static void tick(MinecraftClient client) {
        while (toggle.wasPressed()) showHud = !showHud;
        while (menu.wasPressed()) client.setScreen(new Menu());
        if (client.player == null || client.world == null) {
            trail.clear();
            return;
        }
        if (ON[8] && client.currentScreen == null) client.options.sprintKey.setPressed(true);

        double x = client.player.getX(), y = client.player.getY(), z = client.player.getZ();
        if (ON[9]) trail.add(new Vec3d(x, y + 0.1, z));
        else trail.clear();
        if (trail.size() > (int) VAL[1]) trail.remove(0);

        if (ON[11] && wasOnGround && !client.player.isOnGround() && client.player.getVelocity().y > 0) {
            DustParticleEffect dust = new DustParticleEffect(accent(), 0.6f);
            for (int i = 0; i < 30; i++) {
                double a = Math.PI * 2 * i / 30;
                client.world.addParticleClient(dust, x + Math.cos(a) * VAL[5], y + 0.05, z + Math.sin(a) * VAL[5], 0, 0, 0);
            }
        }
        wasOnGround = client.player.isOnGround();

        var vision = net.minecraft.entity.effect.StatusEffects.NIGHT_VISION;
        if (ON[18]) client.player.addStatusEffect(new StatusEffectInstance(vision, 400, 0, false, false, false));
        else if (brightWas) client.player.removeStatusEffect(vision);
        brightWas = ON[18];

        if (ON[19]) {
            var types = new net.minecraft.particle.SimpleParticleType[] {
                    ParticleTypes.END_ROD, ParticleTypes.SNOWFLAKE, ParticleTypes.CHERRY_LEAVES, ParticleTypes.FIREFLY};
            for (int i = 0; i < (int) VAL[12]; i++) {
                client.world.addParticleClient(types[(int) VAL[11]], x + Math.random() * 24 - 12,
                        y + Math.random() * 7, z + Math.random() * 24 - 12, 0, 0, 0);
            }
        }
        if (ON[20]) client.world.setTime(client.world.getTime(), (long) VAL[13], false);
        if (ON[21]) client.world.setRainGradient(0);

        var server = client.getCurrentServerEntry();
        boolean allowed = client.isInSingleplayer() || (server != null && isMyServer(server.address));
        if (ON[26] && allowed && client.currentScreen == null
                && client.targetedEntity instanceof LivingEntity target && target.isAlive()
                && !(target instanceof net.minecraft.entity.player.PlayerEntity)
                && client.player.getAttackCooldownProgress(0) >= 1) {
            client.interactionManager.attackEntity(client.player, target);
            client.player.swingHand(net.minecraft.util.Hand.MAIN_HAND);
        }

        if (ON[27]) {
            client.world.setTime(client.world.getTime(), 13000L, false);
            client.world.setRainGradient(0);
            client.world.addParticleClient(ParticleTypes.FIREFLY, x + Math.random() * 16 - 8,
                    y + Math.random() * 4, z + Math.random() * 16 - 8, 0, 0, 0);
        }

    }

    private static void drawWorld() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;
        try {
            for (int i = 1; i < trail.size(); i++) {
                int color = (255 * i / trail.size()) << 24 | accent();
                for (double up = 0; up < 0.6; up += 0.15) {
                    GizmoDrawing.line(trail.get(i - 1).add(0, up, 0), trail.get(i).add(0, up, 0), color, VAL[2]);
                }
            }
            float tick = client.getRenderTickCounter().getTickProgress(false);
            Vec3d feet = client.player.getLerpedPos(tick);
            boolean third = !client.options.getPerspective().isFirstPerson();
            if (ON[22]) {
                double turn = System.currentTimeMillis() % 3000 / 3000.0 * Math.PI * 2;
                for (int i = 0; i < 36; i++) {
                    if (i % 12 > 7) continue;
                    double a = turn + Math.PI * 2 * i / 36, b = turn + Math.PI * 2 * (i + 1) / 36;
                    GizmoDrawing.line(feet.add(Math.cos(a) * VAL[14], 0.1, Math.sin(a) * VAL[14]),
                            feet.add(Math.cos(b) * VAL[14], 0.1, Math.sin(b) * VAL[14]), 0xFF000000 | accent(), 4.0f);
                }
            }
            if (third) cosmetics(client, feet);
            if (ON[24] && client.crosshairTarget instanceof net.minecraft.util.hit.BlockHitResult hit
                    && hit.getType() == net.minecraft.util.hit.HitResult.Type.BLOCK) {
                var pos = hit.getBlockPos();
                for (int i = 0; i < 8; i++) {
                    for (int bit = 1; bit <= 4; bit *= 2) {
                        if ((i & bit) != 0) continue;
                        int j = i | bit;
                        GizmoDrawing.line(new Vec3d(pos.getX() + (i & 1), pos.getY() + (i >> 1 & 1), pos.getZ() + (i >> 2)),
                                new Vec3d(pos.getX() + (j & 1), pos.getY() + (j >> 1 & 1), pos.getZ() + (j >> 2)),
                                0xFF000000 | accent(), 3.0f);
                    }
                }
            }
        } catch (IllegalStateException ignored) {
            // no gizmo collector at this point: skip drawing instead of crashing
        }
    }

    private static final String[][] COSMETICS = {
            {"Нет", "Китайская", "Нимб", "Корона", "Рога", "Цилиндр"},
            {"Нет", "Энергия", "Ангел", "Демон", "Бабочка"},
            {"Нет", "Рюкзак", "Джетпак", "Катаны"}};

    private static void draw(Vec3d a, Vec3d b, int color) {
        GizmoDrawing.line(a, b, color, 3.5f);
    }

    private static void circle(Vec3d center, double r, int color) {
        for (int i = 0; i < 32; i++) {
            double a = Math.PI * 2 * i / 32, b = Math.PI * 2 * (i + 1) / 32;
            draw(center.add(Math.cos(a) * r, 0, Math.sin(a) * r), center.add(Math.cos(b) * r, 0, Math.sin(b) * r), color);
        }
    }

    // point relative to the body: x to the side, y up, z behind the back
    private static Vec3d at(Vec3d feet, double yaw, double x, double y, double z) {
        return feet.add(Math.cos(yaw) * x + Math.sin(yaw) * z, y, Math.sin(yaw) * x - Math.cos(yaw) * z);
    }

    private static void shape(Vec3d feet, double yaw, double dir, double spread, double base, int color, double[][] points) {
        Vec3d root = at(feet, yaw, 0, base, 0.22), previous = root;
        for (double[] q : points) {
            Vec3d next = at(feet, yaw, dir * q[0], base + q[1], 0.22 + q[0] * spread);
            draw(previous, next, color);
            draw(root, next, color & 0x80FFFFFF);
            previous = next;
        }
        draw(previous, root, color);
    }

    private static void cosmetics(MinecraftClient client, Vec3d feet) {
        double yaw = Math.toRadians(client.player.bodyYaw);
        int color = 0xFF000000 | accent();
        double sneak = client.player.isSneaking() ? 0.3 : 0;
        Vec3d head = feet.add(0, client.player.getHeight() + 0.02, 0);
        int hat = ON[10] ? Math.max(1, (int) VAL[15]) : 0;
        if (hat == 1) {
            circle(head, VAL[3], color);
            for (int i = 0; i < 32; i++) {
                double a = Math.PI * 2 * i / 32;
                draw(head.add(0, VAL[4], 0), head.add(Math.cos(a) * VAL[3], 0, Math.sin(a) * VAL[3]), color & 0x90FFFFFF);
            }
        } else if (hat == 2) {
            circle(head.add(0, 0.25, 0), 0.3, 0xFFFFE066);
            circle(head.add(0, 0.27, 0), 0.3, 0xFFFFE066);
        } else if (hat == 3) {
            circle(head, 0.3, 0xFFFFC83D);
            for (int i = 0; i < 16; i++) {
                double a = Math.PI * 2 * i / 16;
                draw(head.add(Math.cos(a) * 0.3, i % 2 == 0 ? 0.22 : 0.06, Math.sin(a) * 0.3),
                        head.add(Math.cos(a + Math.PI / 8) * 0.3, i % 2 == 0 ? 0.06 : 0.22, Math.sin(a + Math.PI / 8) * 0.3),
                        0xFFFFC83D);
            }
        } else if (hat == 4) {
            for (int dir = -1; dir <= 1; dir += 2) {
                Vec3d a = at(head, yaw, dir * 0.18, -0.08, 0), b = at(head, yaw, dir * 0.34, 0.12, 0);
                draw(a, b, 0xFFE0203A);
                draw(b, at(head, yaw, dir * 0.3, 0.32, 0), 0xFFE0203A);
            }
        } else if (hat == 5) {
            circle(head, 0.42, color);
            for (double up = 0; up <= 0.5; up += 0.1) circle(head.add(0, up, 0), 0.26, color);
        }

        double flap = 0.3 + Math.sin(System.currentTimeMillis() / 250.0) * 0.2;
        int wings = ON[23] ? Math.max(1, (int) VAL[16]) : 0;
        for (int dir = -1; dir <= 1 && wings > 0; dir += 2) {
            double base = 1.2 - sneak;
            if (wings == 1) shape(feet, yaw, dir, flap, base, color,
                    new double[][] {{0.6, 0.5}, {1.25, 0.6}, {0.9, 0.1}, {1.0, -0.3}, {0.4, -0.3}});
            if (wings == 2) shape(feet, yaw, dir, flap, base, 0xFFFFFFFF,
                    new double[][] {{0.4, 0.55}, {0.9, 0.8}, {1.3, 0.55}, {1.15, 0.25}, {1.0, -0.05}, {0.75, -0.3}, {0.45, -0.55}});
            if (wings == 3) shape(feet, yaw, dir, flap, base, 0xFFB0102A,
                    new double[][] {{0.5, 0.65}, {1.4, 0.7}, {1.15, 0.05}, {0.95, 0.25}, {0.7, -0.25}, {0.55, 0.05}, {0.25, -0.35}});
            if (wings == 4) {
                shape(feet, yaw, dir, flap, base, color,
                        new double[][] {{0.35, 0.6}, {0.85, 0.75}, {1.05, 0.45}, {0.75, 0.1}});
                shape(feet, yaw, dir, flap, base, 0xFFFF77D0,
                        new double[][] {{0.7, -0.1}, {0.8, -0.45}, {0.45, -0.7}, {0.2, -0.4}});
            }
        }

        int pack = (int) VAL[17];
        double low = 0.8 - sneak;
        if (pack == 1) {
            for (double up = 0; up <= 0.55; up += 0.11) {
                Vec3d a = at(feet, yaw, -0.22, low + up, 0.16), b = at(feet, yaw, 0.22, low + up, 0.16);
                Vec3d c = at(feet, yaw, 0.22, low + up, 0.4), d = at(feet, yaw, -0.22, low + up, 0.4);
                draw(a, b, color);
                draw(b, c, color);
                draw(c, d, color);
                draw(d, a, color);
            }
        }
        for (int dir = -1; dir <= 1; dir += 2) {
            if (pack == 2) {
                for (double x = 0.08; x <= 0.24; x += 0.04) {
                    draw(at(feet, yaw, dir * x, low, 0.25), at(feet, yaw, dir * x, low + 0.55, 0.25), 0xFFB8C0CC);
                }
                draw(at(feet, yaw, dir * 0.16, low, 0.25),
                        at(feet, yaw, dir * 0.16, low - 0.25 - Math.random() * 0.2, 0.25), 0xFFFF8A1F);
            }
            if (pack == 3) {
                draw(at(feet, yaw, dir * -0.35, low - 0.1, 0.2), at(feet, yaw, dir * 0.3, low + 0.65, 0.2), 0xFFDDE6F0);
                draw(at(feet, yaw, dir * 0.3, low + 0.65, 0.2), at(feet, yaw, dir * 0.45, low + 0.82, 0.2), color);
            }
        }
    }

    private static void render(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!showHud || client.player == null || client.options.hudHidden
                || client.currentScreen instanceof Editor) return;
        int w = context.getScaledWindowWidth(), h = context.getScaledWindowHeight();

        boolean l = client.options.attackKey.isPressed(), r = client.options.useKey.isPressed();
        long now = System.currentTimeMillis();
        if (l && !leftWas) left.add(now);
        if (r && !rightWas) right.add(now);
        leftWas = l;
        rightWas = r;
        while (!left.isEmpty() && now - left.peek() > 1000) left.poll();
        while (!right.isEmpty() && now - right.peek() > 1000) right.poll();

        if (ON[25]) context.fill(0, 0, w, h, 0x18000000 | accent());
        for (Elem e : ELEMS) if (e.visible()) e.draw(context);
        if (ON[14]) {
            int cx = w / 2, cy = h / 2, len = (int) VAL[8], gap = (int) VAL[9];
            int c = 0xFF000000 | accent();
            context.fill(cx - gap - len, cy, cx - gap, cy + 1, c);
            context.fill(cx + gap + 1, cy, cx + gap + 1 + len, cy + 1, c);
            context.fill(cx, cy - gap - len, cx + 1, cy - gap, c);
            context.fill(cx, cy + gap + 1, cx + 1, cy + gap + 1 + len, c);
        }
    }

    private static final Elem[] ELEMS = {
            new Elem("Название", 17, 5, 5), new Elem("FPS", 0, 5, 25), new Elem("CPS", 4, 5, 45), new Elem("Пинг", 5, 5, 65),
            new Elem("Часы", 6, 5, 85), new Elem("Координаты", 1, 5, 105), new Elem("Зелья", 16, 5, 125),
            new Elem("WASD", 2, 5, 150), new Elem("Скорость", -1, 110, 5), new Elem("Биом", -1, 110, 25),
            new Elem("День мира", -1, 110, 45), new Elem("Свет", -1, 110, 65), new Elem("Память", -1, 110, 85),
            new Elem("Время в игре", -1, 110, 105),
            new Elem("Броня", 7, 220, 5), new Elem("Цель", 15, 220, 90),
            new Elem("Клавиши", -1, 220, 130)};
    private static final long START = System.currentTimeMillis();

    private static java.nio.file.Path file() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("mymod-hud.txt");
    }

    private static void save() {
        ArrayList<String> out = new ArrayList<>();
        for (Elem e : ELEMS) out.add(e.x + " " + e.y + " " + e.scale + " " + e.visible());
        try {
            java.nio.file.Files.write(file(), out);
        } catch (java.io.IOException ignored) {
        }
    }

    private static void load() {
        try {
            var in = java.nio.file.Files.readAllLines(file());
            for (int i = 0; i < in.size() && i < ELEMS.length; i++) ELEMS[i].set(in.get(i));
        } catch (java.io.IOException | RuntimeException ignored) {
        }
    }

    private static class Elem {
        final String name;
        final int id, startX, startY;
        int x, y, w = 60, h = 16;
        float scale = 1;
        int color;
        boolean extra;

        Elem(String name, int id, int x, int y) {
            this.name = name;
            this.id = id;
            this.x = startX = x;
            this.y = startY = y;
        }

        boolean visible() {
            return id < 0 ? extra : ON[id];
        }

        void show(boolean value) {
            if (id < 0) extra = value;
            else ON[id] = value;
        }

        String state() {
            return x + " " + y + " " + scale + " " + visible() + " " + color;
        }

        void set(String line) {
            String[] a = line.split(" ");
            x = Integer.parseInt(a[0]);
            y = Integer.parseInt(a[1]);
            scale = Float.parseFloat(a[2]);
            show(Boolean.parseBoolean(a[3]));
            color = a.length > 4 ? Integer.parseInt(a[4]) : 0;
        }

        boolean over(double mx, double my) {
            return mx >= x && mx < x + w * scale && my >= y && my < y + h * scale;
        }

        private ArrayList<String> text(MinecraftClient c) {
            ArrayList<String> t = new ArrayList<>();
            var p = c.player;
            switch (name) {
                case "Название" -> t.add("Shadowl Visuals  |  "
                        + (c.getCurrentServerEntry() == null ? "одиночная игра" : c.getCurrentServerEntry().address)
                        + "  |  " + c.getCurrentFps() + " fps  |  " + c.getSession().getUsername());
                case "Клавиши" -> {
                    t.add("Зум   [" + zoom.getBoundKeyLocalizedText().getString() + "]");
                    t.add("Меню   [" + menu.getBoundKeyLocalizedText().getString() + "]");
                    t.add("HUD   [" + toggle.getBoundKeyLocalizedText().getString() + "]");
                }
                case "FPS" -> t.add(c.getCurrentFps() + " FPS");
                case "CPS" -> t.add(left.size() + " | " + right.size() + " CPS");
                case "Пинг" -> {
                    PlayerListEntry entry = c.getNetworkHandler() == null ? null
                            : c.getNetworkHandler().getPlayerListEntry(p.getUuid());
                    t.add((entry == null ? 0 : entry.getLatency()) + " мс");
                }
                case "Часы" -> t.add(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")));
                case "Координаты" -> t.add(String.format("X %.0f  Y %.0f  Z %.0f", p.getX(), p.getY(), p.getZ()));
                case "Зелья" -> {
                    for (StatusEffectInstance e : p.getStatusEffects()) {
                        t.add(e.getEffectType().value().getName().getString() + " " + (e.getAmplifier() + 1) + ": "
                                + (e.isInfinite() ? "∞" : e.getDuration() / 20 + " с"));
                    }
                    if (t.isEmpty()) t.add("Нет эффектов");
                }
                case "Скорость" -> t.add(String.format("%.1f бл/с",
                        Math.hypot(p.getX() - p.lastX, p.getZ() - p.lastZ) * 20));
                case "Биом" -> t.add(c.world.getBiome(p.getBlockPos()).getKey()
                        .map(k -> Text.translatable("biome.minecraft." + k.getValue().getPath()).getString()).orElse("?"));
                case "День мира" -> t.add("День " + c.world.getTimeOfDay() / 24000);
                case "Свет" -> t.add("Свет: " + c.world.getLightLevel(p.getBlockPos()));
                case "Память" -> t.add("Память: "
                        + (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / 1048576 + " МБ");
                case "Время в игре" -> {
                    long sec = (System.currentTimeMillis() - START) / 1000;
                    t.add(String.format("%d:%02d:%02d", sec / 3600, sec / 60 % 60, sec % 60));
                }
            }
            return t;
        }

        void draw(DrawContext context) {
            MinecraftClient c = MinecraftClient.getInstance();
            var m = context.getMatrices();
            m.pushMatrix();
            m.translate(x, y);
            m.scale(scale, scale);
            if (name.equals("WASD")) {
                w = 64;
                h = 42;
                key(context, "W", c.options.forwardKey, 22, 0);
                key(context, "A", c.options.leftKey, 0, 22);
                key(context, "S", c.options.backKey, 22, 22);
                key(context, "D", c.options.rightKey, 44, 22);
            } else if (name.equals("Броня")) {
                w = 18;
                h = 72;
                EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
                for (int i = 0; i < slots.length; i++) {
                    ItemStack stack = c.player.getEquippedStack(slots[i]);
                    context.drawItem(stack, 1, 1 + i * 18);
                    context.drawStackOverlay(c.textRenderer, stack, 1, 1 + i * 18);
                }
            } else if (name.equals("Цель")) {
                w = 130;
                h = 34;
                LivingEntity target = c.targetedEntity instanceof LivingEntity found ? found : null;
                if (target != null || c.currentScreen instanceof Editor) {
                    LivingEntity shown = target == null ? c.player : target;
                    float part = Math.max(0, Math.min(1, shown.getHealth() / shown.getMaxHealth()));
                    context.fill(0, 0, w, h, 0xD0140B24);
                    if (shown instanceof net.minecraft.client.network.AbstractClientPlayerEntity player) {
                        net.minecraft.client.gui.PlayerSkinDrawer.draw(context, player.getSkin(), 5, 5, 24);
                    } else {
                        context.fill(5, 5, 29, 29, 0xFF5B2A8C);
                    }
                    context.drawTextWithShadow(c.textRenderer, font(shown.getName().getString()), 34, 4, 0xFFFFFFFF);
                    context.drawTextWithShadow(c.textRenderer,
                            font(String.format("дистанция: %.1f бл.", c.player.distanceTo(shown))), 34, 15, 0xFF9D8BB5);
                    context.fill(34, 27, 125, 30, 0xFF2A1A42);
                    context.fill(34, 27, 34 + (int) (91 * part), 30, 0xFF000000 | accent());
                }
            } else {
                ArrayList<String> t = text(c);
                boolean panel = name.equals("Клавиши") || name.equals("Зелья");
                if (panel) t.add(0, name.equals("Зелья") ? "Эффекты" : name);
                w = panel ? 90 : 50;
                for (String line : t) w = Math.max(w, c.textRenderer.getWidth(font(line)) + 12);
                h = t.size() * 11 + 5;
                context.fill(0, 0, w, h, 0xC0140B24);
                context.fill(0, 0, w, 1, 0xFF000000 | accent());
                if (panel) context.fill(4, 13, w - 4, 14, 0x80000000 | accent());
                for (int i = 0; i < t.size(); i++) {
                    context.drawCenteredTextWithShadow(c.textRenderer, font(t.get(i)), w / 2, 4 + i * 11,
                            color == 0 ? 0xFFFFFFFF : 0xFF000000 | PALETTE[color - 1]);
                }
            }
            m.popMatrix();
        }
    }

    private static void key(DrawContext context, String name, KeyBinding key, int x, int y) {
        context.fill(x, y, x + 20, y + 20, key.isPressed() ? 0xD0A855F7 : 0xB01A0E2E);
        context.drawCenteredTextWithShadow(MinecraftClient.getInstance().textRenderer, font(name), x + 10, y + 6, 0xFFFFFFFF);
    }

    private static class Editor extends Screen {
        private static final String[] BUTTONS = {"+ Добавить", "Сетка", "Отменить", "Сбросить", "Готово"};
        private final ArrayDeque<String[]> history = new ArrayDeque<>();
        private Elem selected;
        private boolean adding, grid, dragging;
        private double dx, dy;

        Editor() {
            super(Text.literal("Редактор HUD"));
        }

        private void remember() {
            String[] state = new String[ELEMS.length];
            for (int i = 0; i < ELEMS.length; i++) state[i] = ELEMS[i].state();
            history.push(state);
        }

        private int bx(int i) {
            return width / 2 - 180 + i * 72;
        }

        private int ax(int i) {
            return width / 2 - 174 + (i % 3) * 118;
        }

        private int ay(int i) {
            return height / 2 - 66 + (i / 3) * 24;
        }

        private static boolean in(double mx, double my, int x, int y, int w, int h) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }

        private void box(DrawContext context, String label, int x, int y, int w, boolean hot) {
            context.fill(x, y, x + w, y + 20, hot ? 0xFF5B2A8C : 0xF0241438);
            context.drawCenteredTextWithShadow(textRenderer, font(label), x + w / 2, y + 6, 0xFFFFFFFF);
        }

        @Override
        public void render(DrawContext context, int mx, int my, float delta) {
            if (grid) {
                for (int x = 0; x < width; x += 20) context.fill(x, 0, x + 1, height, 0x30FFFFFF);
                for (int y = 0; y < height; y += 20) context.fill(0, y, width, y + 1, 0x30FFFFFF);
            }
            for (Elem e : ELEMS) {
                if (!e.visible()) continue;
                e.draw(context);
                if (e == selected) {
                    context.fill(e.x, e.y + (int) (e.h * e.scale), e.x + (int) (e.w * e.scale),
                            e.y + (int) (e.h * e.scale) + 2, (0xFF000000 | accent()));
                }
            }
            if (adding) {
                context.fill(width / 2 - 182, height / 2 - 90, width / 2 + 182, height / 2 + 56, 0xF0160C28);
                context.drawCenteredTextWithShadow(textRenderer, font("Добавить элемент"), width / 2, height / 2 - 82, 0xFFFFFFFF);
                for (int i = 0; i < ELEMS.length; i++) {
                    box(context, ELEMS[i].name + (ELEMS[i].visible() ? " ✔" : " +"), ax(i), ay(i), 112,
                            in(mx, my, ax(i), ay(i), 112, 20));
                }
            }
            for (int i = 0; i < BUTTONS.length; i++) {
                box(context, BUTTONS[i], bx(i), height - 62, 70, in(mx, my, bx(i), height - 62, 70, 20));
            }
            context.drawCenteredTextWithShadow(textRenderer, font("ЛКМ: двигать  ПКМ: цвет  Колесо: размер  Del: убрать"), width / 2, height - 36, 0xFFCCCCCC);
        }

        @Override
        public boolean mouseClicked(net.minecraft.client.gui.Click click, boolean doubled) {
            double mx = click.x(), my = click.y();
            if (click.button() == 1) {
                for (Elem e : ELEMS) {
                    if (e.visible() && e.over(mx, my)) {
                        remember();
                        e.color = (e.color + 1) % 5;
                    }
                }
                return true;
            }
            if (click.button() != 0) return false;
            for (int i = 0; i < BUTTONS.length; i++) {
                if (!in(mx, my, bx(i), height - 62, 70, 20)) continue;
                if (i == 0) adding = !adding;
                if (i == 1) grid = !grid;
                if (i == 2 && !history.isEmpty()) {
                    String[] state = history.pop();
                    for (int n = 0; n < ELEMS.length; n++) ELEMS[n].set(state[n]);
                }
                if (i == 3) {
                    remember();
                    for (Elem e : ELEMS) {
                        e.x = e.startX;
                        e.y = e.startY;
                        e.scale = 1;
                    }
                }
                if (i == 4) close();
                return true;
            }
            if (adding) {
                for (int i = 0; i < ELEMS.length; i++) {
                    if (in(mx, my, ax(i), ay(i), 112, 20)) {
                        remember();
                        ELEMS[i].show(!ELEMS[i].visible());
                    }
                }
                return true;
            }
            selected = null;
            for (Elem e : ELEMS) if (e.visible() && e.over(mx, my)) selected = e;
            if (selected != null) {
                remember();
                dragging = true;
                dx = mx - selected.x;
                dy = my - selected.y;
            }
            return true;
        }

        @Override
        public boolean mouseDragged(net.minecraft.client.gui.Click click, double offsetX, double offsetY) {
            if (!dragging) return false;
            int step = grid ? 5 : 1;
            selected.x = (int) Math.round((click.x() - dx) / step) * step;
            selected.y = (int) Math.round((click.y() - dy) / step) * step;
            return true;
        }

        @Override
        public boolean mouseReleased(net.minecraft.client.gui.Click click) {
            dragging = false;
            return true;
        }

        @Override
        public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
            for (Elem e : ELEMS) {
                if (e.visible() && e.over(mx, my)) {
                    remember();
                    e.scale = (float) Math.max(0.5, Math.min(3, e.scale + vertical * 0.1));
                    return true;
                }
            }
            return false;
        }

        @Override
        public boolean keyPressed(net.minecraft.client.input.KeyInput input) {
            int k = input.key();
            if (selected != null && (k == GLFW.GLFW_KEY_DELETE || (k >= GLFW.GLFW_KEY_RIGHT && k <= GLFW.GLFW_KEY_UP))) {
                remember();
                if (k == GLFW.GLFW_KEY_DELETE) selected.show(false);
                if (k == GLFW.GLFW_KEY_LEFT) selected.x--;
                if (k == GLFW.GLFW_KEY_RIGHT) selected.x++;
                if (k == GLFW.GLFW_KEY_UP) selected.y--;
                if (k == GLFW.GLFW_KEY_DOWN) selected.y++;
                return true;
            }
            return super.keyPressed(input);
        }

        @Override
        public void removed() {
            save();
        }

        @Override
        public boolean shouldPause() {
            return false;
        }
    }

    private static class Menu extends Screen {
        private static final String[] CATS = {"HUD", "Игрок", "Визуал", "Эффекты"};
        private static final int[][] COLUMNS = {
                {0, 1, 2, 4, 5, 6, 7, 15, 16, 17}, {3, 8, 26}, {9, 10, 11, 12, 13, 14, 22, 23, 24, 27}, {18, 19, 20, 21, 25}};
        private static int cat;

        Menu() {
            super(Text.literal("Shadowl Visuals"));
        }

        private int px() {
            return width / 2 - 170;
        }

        private int py() {
            return height / 2 - 115;
        }

        private boolean in(double mx, double my, int x, int y, int w, int h) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY, float delta) {
            int x0 = px(), y0 = py();
            context.fill(x0, y0, x0 + 340, y0 + 230, 0xF0120A1E);
            context.fill(x0, y0, x0 + 340, y0 + 2, 0xFF000000 | accent());
            context.fill(x0, y0 + 2, x0 + 92, y0 + 230, 0xF0180E2A);
            context.drawTextWithShadow(textRenderer, font("Shadowl"), x0 + 10, y0 + 10, 0xFF000000 | accent());
            context.drawTextWithShadow(textRenderer, font("Visuals"), x0 + 10, y0 + 21, 0xFFFFFFFF);
            for (int c = 0; c < CATS.length; c++) {
                int y = y0 + 40 + c * 22;
                boolean hot = c == cat || in(mouseX, mouseY, x0 + 6, y, 80, 18);
                if (hot) context.fill(x0 + 6, y, x0 + 86, y + 18, c == cat ? 0xFF5B2A8C : 0xFF2A1A42);
                if (c == cat) context.fill(x0 + 4, y, x0 + 6, y + 18, 0xFF000000 | accent());
                context.drawTextWithShadow(textRenderer, font(CATS[c]), x0 + 14, y + 5, 0xFFFFFFFF);
            }
            int by = y0 + 230 - 52;
            context.fill(x0 + 6, by, x0 + 86, by + 18, 0xFF5B2A8C);
            context.fill(x0 + 6, by + 22, x0 + 86, by + 40, 0xFF5B2A8C);
            context.drawCenteredTextWithShadow(textRenderer, font("Косметика"), x0 + 46, by + 5, 0xFFFFFFFF);
            context.drawCenteredTextWithShadow(textRenderer, font("Редактор HUD"), x0 + 46, by + 27, 0xFFFFFFFF);

            context.drawTextWithShadow(textRenderer, font(CATS[cat]), x0 + 102, y0 + 12, 0xFF000000 | accent());
            int[] list = COLUMNS[cat];
            for (int r = 0; r < list.length; r++) {
                int i = list[r], y = y0 + 28 + r * 20, x = x0 + 102;
                context.fill(x, y, x + 230, y + 18, in(mouseX, mouseY, x, y, 230, 18) ? 0xFF2A1A42 : 0xFF1E1230);
                context.drawTextWithShadow(textRenderer, font(NAMES[i]), x + 8, y + 5, 0xFFFFFFFF);
                if (hasSettings(i)) context.drawTextWithShadow(textRenderer, font("⚙"), x + 170, y + 5, 0xFF9D8BB5);
                context.fill(x + 198, y + 4, x + 224, y + 14, ON[i] ? 0xFF000000 | accent() : 0xFF3A2D52);
                int knob = ON[i] ? x + 214 : x + 200;
                context.fill(knob, y + 6, knob + 8, y + 12, 0xFFFFFFFF);
            }
            context.drawTextWithShadow(textRenderer,
                    font("Клик: вкл/выкл   ПКМ: настройки   Esc: закрыть"), x0 + 102, y0 + 216, 0xFF9D8BB5);
        }

        @Override
        public boolean mouseClicked(net.minecraft.client.gui.Click click, boolean doubled) {
            double mx = click.x(), my = click.y();
            int x0 = px(), y0 = py();
            if (click.button() == 0) {
                for (int c = 0; c < CATS.length; c++) {
                    if (in(mx, my, x0 + 6, y0 + 40 + c * 22, 80, 18)) {
                        cat = c;
                        return true;
                    }
                }
                int by = y0 + 230 - 52;
                if (in(mx, my, x0 + 6, by, 80, 18)) {
                    client.setScreen(new Wardrobe());
                    return true;
                }
                if (in(mx, my, x0 + 6, by + 22, 80, 18)) {
                    client.setScreen(new Editor());
                    return true;
                }
            }
            int[] list = COLUMNS[cat];
            for (int r = 0; r < list.length; r++) {
                int i = list[r];
                if (!in(mx, my, x0 + 102, y0 + 28 + r * 20, 230, 18)) continue;
                if (click.button() == 1 && hasSettings(i)) {
                    client.setScreen(new Settings(i));
                } else if (click.button() == 0) {
                    ON[i] = !ON[i];
                    if (i == 3) zoomEnabled = ON[i];
                    if (i == 8 && !ON[i]) client.options.sprintKey.setPressed(false);
                }
                return true;
            }
            return super.mouseClicked(click, doubled);
        }

        @Override
        public void removed() {
            save();
        }

        @Override
        public boolean shouldPause() {
            return false;
        }
    }

    private static class Settings extends Screen {
        private final int module;

        Settings(int module) {
            super(Text.literal("Настройки"));
            this.module = module;
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY, float delta) {
            int x = width / 2 - 100, y = height / 2 - 50;
            context.fill(x, y, x + 200, y + 100, 0xF0100A1C);
            context.fill(x, y, x + 200, y + 2, 0xFF000000 | accent());
            context.drawCenteredTextWithShadow(textRenderer, font(NAMES[module]), width / 2, y + 10, 0xFFFFFFFF);
            int row = y + 30;
            for (int i = 0; i < VAL.length; i++) {
                if (SET_MODULE[i] != module) continue;
                context.drawTextWithShadow(textRenderer, font(SET_NAMES[i]), x + 8, row, 0xFFFFFFFF);
                context.drawTextWithShadow(textRenderer, font("[-]  " + String.format("%.2f", VAL[i]) + "  [+]"), x + 110, row, 0xFF000000 | accent());
                row += 20;
            }
            context.drawCenteredTextWithShadow(textRenderer, font("Esc: назад"), width / 2, y + 85, 0xFF9D8BB5);
        }

        @Override
        public boolean mouseClicked(net.minecraft.client.gui.Click click, boolean doubled) {
            int x = width / 2 - 100, row = height / 2 - 20;
            for (int i = 0; i < VAL.length; i++) {
                if (SET_MODULE[i] != module) continue;
                if (click.y() >= row - 5 && click.y() < row + 14 && click.x() >= x + 105) {
                    float step = click.x() < x + 140 ? -LIMITS[i][2] : LIMITS[i][2];
                    VAL[i] = Math.max(LIMITS[i][0], Math.min(LIMITS[i][1], VAL[i] + step));
                    saveSettings();
                }
                row += 20;
            }
            return true;
        }

        @Override
        public void close() {
            client.setScreen(new Menu());
        }

        @Override
        public boolean shouldPause() {
            return false;
        }
    }

    private static class Wardrobe extends Screen {
        private static final String[] TITLES = {"Шапки", "Крылья", "Рюкзаки"};

        Wardrobe() {
            super(Text.literal("Косметика"));
        }

        @Override
        public void init() {
            client.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY, float delta) {
            for (int c = 0; c < 3; c++) {
                // columns sit at the sides so the player stays visible
                int x = c == 0 ? 8 : width - (3 - c) * 92, y = 30;
                context.drawCenteredTextWithShadow(textRenderer, font(TITLES[c]), x + 42, y, 0xFFFFFFFF);
                for (int i = 0; i < COSMETICS[c].length; i++) {
                    int row = y + 14 + i * 20;
                    context.fill(x, row, x + 84, row + 18, (int) VAL[15 + c] == i ? 0xF05B2A8C : 0xD0100A1C);
                    context.drawCenteredTextWithShadow(textRenderer, font(COSMETICS[c][i]), x + 42, row + 5, 0xFFFFFFFF);
                }
            }
        }

        @Override
        public boolean mouseClicked(net.minecraft.client.gui.Click click, boolean doubled) {
            for (int c = 0; c < 3; c++) {
                int x = c == 0 ? 8 : width - (3 - c) * 92;
                int i = (int) Math.floor((click.y() - 44) / 20);
                if (click.x() >= x && click.x() < x + 84 && i >= 0 && i < COSMETICS[c].length) {
                    VAL[15 + c] = i;
                    saveSettings();
                    ON[10] = VAL[15] > 0;
                    ON[23] = VAL[16] > 0;
                }
            }
            return true;
        }

        @Override
        public boolean shouldPause() {
            return false;
        }
    }
}
