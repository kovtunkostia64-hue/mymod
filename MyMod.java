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
