from pathlib import Path
import re

base = Path("T1deedynToolsBuild/src/main/java/com/t1deedyn/tools")
(base / "modules").mkdir(parents=True, exist_ok=True)

auto_berry = r"""package com.t1deedyn.tools.modules;

import com.t1deedyn.tools.config.ConfigManager;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.SweetBerryBushBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Client-side sweet berry collector. It interacts with ripe bushes and never breaks blocks or moves the player. */
public final class AutoBerry {
    private static final List<BlockPos> RIPE = new ArrayList<>(128);
    private static long lastScanTick = Long.MIN_VALUE;
    private static long nextActionAtMs;
    private static final Comparator<BlockPos> DISTANCE_ORDER = Comparator.comparingDouble(AutoBerry::distanceSquaredToPlayer);

    private AutoBerry() {}

    public static void registerRenderer() {
        WorldRenderEvents.AFTER_ENTITIES.register(AutoBerry::renderHighlights);
    }

    public static void tick(MinecraftClient client) {
        if (client.player == null || client.world == null || client.interactionManager == null) {
            RIPE.clear();
            return;
        }
        var config = ConfigManager.CONFIG;
        if (!config.autoBerryEnabled && !config.autoBerryHighlight) {
            RIPE.clear();
            return;
        }
        long tick = client.world.getTime();
        if (lastScanTick != Long.MIN_VALUE && tick - lastScanTick < config.autoBerryScanIntervalTicks) return;
        lastScanTick = tick;
        scan(client.player, client);
        if (!config.autoBerryEnabled || RIPE.isEmpty()) return;
        long now = System.currentTimeMillis();
        if (now < nextActionAtMs) return;
        RIPE.sort(DISTANCE_ORDER);
        double reach = Math.max(1.0, client.player.getBlockInteractionRange());
        double reachSq = reach * reach;
        int actions = 0;
        for (BlockPos pos : RIPE) {
            if (actions >= config.autoBerryMaxActionsPerScan) break;
            if (client.player.squaredDistanceTo(Vec3d.ofCenter(pos)) > reachSq) continue;
            if (!client.player.canInteractWithBlockAt(pos, 0.0)) continue;
            BlockState state = client.world.getBlockState(pos);
            if (!isRipe(state, config.autoBerryIncludeAge2)) continue;
            BlockHitResult hit = new BlockHitResult(new Vec3d(pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5), Direction.UP, pos, false);
            client.interactionManager.interactBlock(client.player, Hand.MAIN_HAND, hit);
            client.player.swingHand(Hand.MAIN_HAND);
            actions++;
        }
        if (actions > 0) nextActionAtMs = now + config.autoBerryActionDelayMs;
    }

    private static void scan(PlayerEntity player, MinecraftClient client) {
        RIPE.clear();
        var config = ConfigManager.CONFIG;
        int radius = (int) Math.ceil(config.autoBerryRadius);
        BlockPos.Mutable cursor = new BlockPos.Mutable();
        BlockPos origin = player.getBlockPos();
        int verticalRange = Math.max(1, Math.min(6, config.autoBerryVerticalRange));
        int minY = origin.getY() - verticalRange;
        int maxY = origin.getY() + verticalRange;
        double radiusSq = config.autoBerryRadius * config.autoBerryRadius;
        for (int x = origin.getX() - radius; x <= origin.getX() + radius; x++) {
            for (int z = origin.getZ() - radius; z <= origin.getZ() + radius; z++) {
                double dx = (x + 0.5) - player.getX();
                double dz = (z + 0.5) - player.getZ();
                if (dx * dx + dz * dz > radiusSq) continue;
                for (int y = minY; y <= maxY; y++) {
                    cursor.set(x, y, z);
                    BlockState state = client.world.getBlockState(cursor);
                    if (isRipe(state, config.autoBerryIncludeAge2)) RIPE.add(cursor.toImmutable());
                }
            }
        }
    }

    private static boolean isRipe(BlockState state, boolean includeAge2) {
        if (!state.isOf(net.minecraft.block.Blocks.SWEET_BERRY_BUSH)) return false;
        int age = state.get(SweetBerryBushBlock.AGE);
        return includeAge2 ? age >= 2 : age >= 3;
    }

    private static double distanceSquaredToPlayer(BlockPos pos) {
        MinecraftClient client = MinecraftClient.getInstance();
        return client.player == null ? Double.MAX_VALUE : client.player.squaredDistanceTo(Vec3d.ofCenter(pos));
    }

    private static void renderHighlights(WorldRenderContext context) {
        if (!ConfigManager.CONFIG.autoBerryHighlight || RIPE.isEmpty()) return;
        var matrices = context.matrixStack();
        var consumers = context.consumers();
        if (matrices == null || consumers == null || context.camera() == null) return;
        Vec3d camera = context.camera().getPos();
        matrices.push();
        matrices.translate(-camera.x, -camera.y, -camera.z);
        VertexConsumer lines = consumers.getBuffer(RenderLayer.getLines());
        int count = Math.min(RIPE.size(), 128);
        for (int i = 0; i < count; i++) {
            BlockPos pos = RIPE.get(i);
            WorldRenderer.drawBox(matrices, lines, new Box(pos).expand(0.015), 0.35f, 1.0f, 0.48f, 0.95f);
        }
        matrices.pop();
    }
}
"""
(base / "modules/AutoBerry.java").write_text(auto_berry)

client = base / "client/ToolsClient.java"
s = client.read_text()
if "import com.t1deedyn.tools.modules.AutoBerry;" not in s:
    s = s.replace("import com.t1deedyn.tools.modules.AutoClicker;", "import com.t1deedyn.tools.modules.AutoClicker;\nimport com.t1deedyn.tools.modules.AutoBerry;")
if "private static KeyBinding toggleBerryKey;" not in s:
    s = s.replace("private static KeyBinding toggleHudKey;", "private static KeyBinding toggleHudKey;\n    private static KeyBinding toggleBerryKey;")
if "AutoBerry.registerRenderer();" not in s:
    s = s.replace("TimerHud.register();", "TimerHud.register();\n        AutoBerry.registerRenderer();")
if 'key.t1deedyntools.toggle_berry' not in s:
    s = s.replace("        ClientTickEvents.END_CLIENT_TICK.register(client -> {", """        toggleBerryKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.t1deedyntools.toggle_berry", InputUtil.Type.KEYSYM, ConfigManager.CONFIG.autoBerryToggleKeyCode, KeyBinding.MISC_CATEGORY));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {""")
if "AutoBerry.tick(client);" not in s:
    s = s.replace("            AutoClicker.tick(client);", """            AutoClicker.tick(client);
            AutoBerry.tick(client);""")
if "while (toggleBerryKey.wasPressed())" not in s:
    s = s.replace("                while (toggleHudKey.wasPressed()) {", """                while (toggleBerryKey.wasPressed()) {
                    ConfigManager.CONFIG.autoBerryEnabled = !ConfigManager.CONFIG.autoBerryEnabled;
                    ConfigManager.save();
                }
                while (toggleHudKey.wasPressed()) {""")
if "getBerryKeyName()" not in s:
    s = s.replace("    public static String getHudKeyName() {", """    public static String getBerryKeyName() {
        return toggleBerryKey == null ? "F7" : toggleBerryKey.getBoundKeyLocalizedText().getString();
    }
    public static String getHudKeyName() {""")
# Include berry binding in capture flush and rebind support.
if "toggleBerryKey != null" not in s:
    s = s.replace("if (toggleHudKey != null) while (toggleHudKey.wasPressed()) { }", "if (toggleHudKey != null) while (toggleHudKey.wasPressed()) { }\n        if (toggleBerryKey != null) while (toggleBerryKey.wasPressed()) { }")
if "public static void rebindBerry(" not in s:
    marker = "    public static String getClickerKeyName() {"
    method = """    public static void rebindBerry(int keyCode, int scanCode) {
        if (toggleBerryKey == null || keyCode <= 0 || keyCode == GLFW.GLFW_KEY_X || keyCode == GLFW.GLFW_KEY_ESCAPE) return;
        int oldKey = ConfigManager.CONFIG.autoBerryToggleKeyCode;
        if (keyCode == ConfigManager.CONFIG.autoClickerToggleKeyCode) {
            ConfigManager.CONFIG.autoClickerToggleKeyCode = oldKey;
            toggleClickerKey.setBoundKey(InputUtil.fromKeyCode(oldKey, 0));
        }
        if (keyCode == ConfigManager.CONFIG.hudToggleKeyCode) {
            ConfigManager.CONFIG.hudToggleKeyCode = oldKey;
            toggleHudKey.setBoundKey(InputUtil.fromKeyCode(oldKey, 0));
        }
        toggleBerryKey.setBoundKey(InputUtil.fromKeyCode(keyCode, scanCode));
        KeyBinding.updateKeysByCode();
        ConfigManager.CONFIG.autoBerryToggleKeyCode = keyCode;
        ConfigManager.save();
    }

"""
    s = s.replace(marker, method + marker)
client.write_text(s)

# Inject the berry controls into the Farm page before the timer page method.
ui = base / "gui/MainScreen.java"
s = ui.read_text()
if "Автосбор ягод:" not in s:
    insertion = """
        addDrawableChild(ButtonWidget.builder(Text.literal("Автосбор ягод: " + (c.autoBerryEnabled ? "ВКЛ" : "ВЫКЛ")), b -> {
            c.autoBerryEnabled = !c.autoBerryEnabled; ConfigManager.save(); rebuild();
        }).dimensions(panelX + 20, panelY + 148, 185, 24).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Подсветка ягод: " + (c.autoBerryHighlight ? "ВКЛ" : "ВЫКЛ")), b -> {
            c.autoBerryHighlight = !c.autoBerryHighlight; ConfigManager.save(); rebuild();
        }).dimensions(panelX + 215, panelY + 148, 185, 24).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Зрелость: " + (c.autoBerryIncludeAge2 ? "с 2 стадии" : "только спелые")), b -> {
            c.autoBerryIncludeAge2 = !c.autoBerryIncludeAge2; ConfigManager.save(); rebuild();
        }).dimensions(panelX + 20, panelY + 178, 240, 24).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Бинд ягод: " + ToolsClient.getBerryKeyName()), b -> {
            capturingBind = 3; ToolsClient.setKeyCaptureActive(true); rebuild();
        }).dimensions(panelX + 270, panelY + 178, 130, 24).build());
        addDrawableChild(new SliderWidget(panelX + 20, panelY + 208, 380, 20,
                Text.literal("Радиус сбора: " + String.format(java.util.Locale.ROOT, "%.1f", c.autoBerryRadius)), (c.autoBerryRadius - 1.0) / 4.0) {
            @Override protected void updateMessage() { setMessage(Text.literal("Радиус сбора: " + String.format(java.util.Locale.ROOT, "%.1f", c.autoBerryRadius))); }
            @Override protected void applyValue() { c.autoBerryRadius = Math.max(1.0, Math.min(5.0, 1.0 + Math.round(value * 8.0) * 0.5)); ConfigManager.save(); }
        });
        addDrawableChild(new SliderWidget(panelX + 20, panelY + 238, 380, 20,
                Text.literal("Задержка: " + c.autoBerryActionDelayMs + " мс"), (c.autoBerryActionDelayMs - 50) / 950.0) {
            @Override protected void updateMessage() { setMessage(Text.literal("Задержка: " + c.autoBerryActionDelayMs + " мс")); }
            @Override protected void applyValue() { c.autoBerryActionDelayMs = 50 + (int)Math.round(value * 950 / 10.0) * 10; ConfigManager.save(); }
        });
        addDrawableChild(new SliderWidget(panelX + 20, panelY + 268, 380, 20,
                Text.literal("Сканирование: " + c.autoBerryScanIntervalTicks + " тик."), (c.autoBerryScanIntervalTicks - 1) / 19.0) {
            @Override protected void updateMessage() { setMessage(Text.literal("Сканирование: " + c.autoBerryScanIntervalTicks + " тик.")); }
            @Override protected void applyValue() { c.autoBerryScanIntervalTicks = 1 + (int)Math.round(value * 19.0); ConfigManager.save(); }
        });
        addDrawableChild(new SliderWidget(panelX + 20, panelY + 298, 380, 20,
                Text.literal("Действий за цикл: " + c.autoBerryMaxActionsPerScan), (c.autoBerryMaxActionsPerScan - 1) / 3.0) {
            @Override protected void updateMessage() { setMessage(Text.literal("Действий за цикл: " + c.autoBerryMaxActionsPerScan)); }
            @Override protected void applyValue() { c.autoBerryMaxActionsPerScan = 1 + (int)Math.round(value * 3.0); ConfigManager.save(); }
        });
        addDrawableChild(new SliderWidget(panelX + 20, panelY + 328, 380, 20,
                Text.literal("Высота поиска: ±" + c.autoBerryVerticalRange), (c.autoBerryVerticalRange - 1) / 5.0) {
            @Override protected void updateMessage() { setMessage(Text.literal("Высота поиска: ±" + c.autoBerryVerticalRange)); }
            @Override protected void applyValue() { c.autoBerryVerticalRange = 1 + (int)Math.round(value * 5.0); ConfigManager.save(); }
        });
"""
    # Add controls immediately before the closing brace of buildFarmPage.
    pattern = r"(    private void buildFarmPage\(\) \{.*?\n    \})(\n\n    private void buildTimerPage\(\))"
    m = re.search(pattern, s, flags=re.S)
    if not m:
        raise SystemExit("Could not locate buildFarmPage method")
    method = m.group(1)
    method = method[:-6] + insertion + "    }"
    s = s[:m.start(1)] + method + s[m.end(1):]
    s = s.replace("private static final int PANEL_H = 390;", "private static final int PANEL_H = 410;")
    s = s.replace("context.fill(0, 0, width, height, 0x4205000B);", "")
    ui.write_text(s)

# Give the berry key a localized keybind name in Russian.
lang = Path("T1deedynToolsBuild/src/main/resources/assets/t1deedyntools/lang/ru_ru.json")
if lang.exists():
    import json
    data = json.loads(lang.read_text())
    data["key.t1deedyntools.toggle_berry"] = "Переключить автосбор ягод"
    data["category.t1deedyntools"] = "PvE_BoTiK"
    lang.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n")
