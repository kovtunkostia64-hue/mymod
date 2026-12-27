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
    private static boolean showHud = true;
    private static final String[] NAMES = {"FPS", "Координаты", "WASD", "Зум", "CPS", "Пинг", "Часы", "Броня", "Авто-бег",
            "След", "Кит. шляпа", "Круг прыжка", "Эффект удара", "Звук удара", "Прицел", "Цель", "Зелья", "Название"};
    private static final boolean[] ON = {true, true, true, true, true, true, true, true, false,
            false, false, true, true, true, false, true, true, true};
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

        load();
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
                    for (int i = 0; i < 15; i++) {
                        MinecraftClient.getInstance().world.addParticleClient(ParticleTypes.CRIT,
                                entity.getX() + Math.random() - 0.5, entity.getY() + Math.random() * 1.8,
                                entity.getZ() + Math.random() - 0.5, 0, 0, 0);
                    }
                }
                if (ON[13]) player.playSound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 0.5f, 1.5f);
            }
            return ActionResult.PASS;
        });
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
        if (trail.size() > 30) trail.remove(0);

        if (ON[11] && wasOnGround && !client.player.isOnGround() && client.player.getVelocity().y > 0) {
            DustParticleEffect dust = new DustParticleEffect(0x3DDC84, 0.6f);
            for (int i = 0; i < 30; i++) {
                double a = Math.PI * 2 * i / 30;
                client.world.addParticleClient(dust, x + Math.cos(a) * 0.8, y + 0.05, z + Math.sin(a) * 0.8, 0, 0, 0);
            }
        }
        wasOnGround = client.player.isOnGround();
    }

    private static void drawWorld() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;
        try {
            for (int i = 1; i < trail.size(); i++) {
                int color = (255 * i / trail.size()) << 24 | 0x3DDC84;
                for (double up = 0; up < 0.6; up += 0.15) {
                    GizmoDrawing.line(trail.get(i - 1).add(0, up, 0), trail.get(i).add(0, up, 0), color, 3.0f);
                }
            }
            if (ON[10] && !client.options.getPerspective().isFirstPerson()) {
                float delta = client.getRenderTickCounter().getTickProgress(false);
                Vec3d base = client.player.getLerpedPos(delta).add(0, client.player.getHeight() + 0.02, 0);
                Vec3d top = base.add(0, 0.35, 0);
                Vec3d last = base.add(0.6, 0, 0);
                for (int i = 1; i <= 48; i++) {
                    double a = Math.PI * 2 * i / 48;
                    Vec3d point = base.add(Math.cos(a) * 0.6, 0, Math.sin(a) * 0.6);
                    GizmoDrawing.line(top, point, 0x903DDC84, 4.0f);
                    GizmoDrawing.line(last, point, 0xFF3DDC84, 3.0f);
                    last = point;
                }
            }
        } catch (IllegalStateException ignored) {
            // no gizmo collector at this point: skip drawing instead of crashing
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

        for (Elem e : ELEMS) if (e.visible()) e.draw(context);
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

    private static final Elem[] ELEMS = {
            new Elem("Название", 17, 5, 5), new Elem("FPS", 0, 5, 25), new Elem("CPS", 4, 5, 45), new Elem("Пинг", 5, 5, 65),
            new Elem("Часы", 6, 5, 85), new Elem("Координаты", 1, 5, 105), new Elem("Зелья", 16, 5, 125),
            new Elem("WASD", 2, 5, 150), new Elem("Скорость", -1, 110, 5), new Elem("Биом", -1, 110, 25),
            new Elem("День мира", -1, 110, 45), new Elem("Свет", -1, 110, 65), new Elem("Память", -1, 110, 85),
            new Elem("Время в игре", -1, 110, 105)};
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
            return x + " " + y + " " + scale + " " + visible();
        }

        void set(String line) {
            String[] a = line.split(" ");
            x = Integer.parseInt(a[0]);
            y = Integer.parseInt(a[1]);
            scale = Float.parseFloat(a[2]);
            show(Boolean.parseBoolean(a[3]));
        }

        boolean over(double mx, double my) {
            return mx >= x && mx < x + w * scale && my >= y && my < y + h * scale;
        }

        private ArrayList<String> text(MinecraftClient c) {
            ArrayList<String> t = new ArrayList<>();
            var p = c.player;
            switch (name) {
                case "Название" -> t.add("MY CLIENT");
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
            } else {
                ArrayList<String> t = text(c);
                w = 50;
                for (String line : t) w = Math.max(w, c.textRenderer.getWidth(line) + 12);
                h = t.size() * 11 + 5;
                context.fill(0, 0, w, h, 0xB0101420);
                for (int i = 0; i < t.size(); i++) {
                    context.drawCenteredTextWithShadow(c.textRenderer, t.get(i), w / 2, 4 + i * 11, 0xFFFFFFFF);
                }
            }
            m.popMatrix();
        }
    }

    private static void key(DrawContext context, String name, KeyBinding key, int x, int y) {
        context.fill(x, y, x + 20, y + 20, key.isPressed() ? 0xD05AD1F0 : 0xB0101420);
        context.drawCenteredTextWithShadow(MinecraftClient.getInstance().textRenderer, name, x + 10, y + 6, 0xFFFFFFFF);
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
            context.fill(x, y, x + w, y + 20, hot ? 0xFF2C4A66 : 0xF01A2030);
            context.drawCenteredTextWithShadow(textRenderer, label, x + w / 2, y + 6, 0xFFFFFFFF);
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
                            e.y + (int) (e.h * e.scale) + 2, 0xFF5AD1F0);
                }
            }
            if (adding) {
                context.fill(width / 2 - 182, height / 2 - 90, width / 2 + 182, height / 2 + 56, 0xF0101420);
                context.drawCenteredTextWithShadow(textRenderer, "Добавить элемент", width / 2, height / 2 - 82, 0xFFFFFFFF);
                for (int i = 0; i < ELEMS.length; i++) {
                    box(context, ELEMS[i].name + (ELEMS[i].visible() ? " ✔" : " +"), ax(i), ay(i), 112,
                            in(mx, my, ax(i), ay(i), 112, 20));
                }
            }
            for (int i = 0; i < BUTTONS.length; i++) {
                box(context, BUTTONS[i], bx(i), height - 62, 70, in(mx, my, bx(i), height - 62, 70, 20));
            }
            context.drawCenteredTextWithShadow(textRenderer,
                    "ЛКМ: двигать   Колесо: размер   Стрелки: шаг   Del: убрать", width / 2, height - 36, 0xFFCCCCCC);
        }

        @Override
        public boolean mouseClicked(net.minecraft.client.gui.Click click, boolean doubled) {
            if (click.button() != 0) return false;
            double mx = click.x(), my = click.y();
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
            context.fill(x0, y0 + 202, x0 + 298, y0 + 222, 0xFF2C4A66);
            context.drawCenteredTextWithShadow(textRenderer, "Редактор HUD", width / 2, y0 + 208, 0xFFFFFFFF);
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
            if (click.button() == 0 && Math.abs(click.x() - width / 2.0) < 149
                    && click.y() >= height / 2 + 104 && click.y() < height / 2 + 124) {
                client.setScreen(new Editor());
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
}
