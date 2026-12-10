from pathlib import Path
import re, json

base = Path("T1deedynToolsBuild/src/main/java/com/t1deedyn/tools")

# Add persistent AutoDrop settings for existing config files.
config_file = base / "config/ModConfig.java"
config_text = config_file.read_text()
if "autoDropItems" not in config_text:
    pos = config_text.rfind("}")
    config_text = config_text[:pos] + """
    public boolean autoDropEnabled = false;
    public int autoDropDelayMs = 200;
    public java.util.List<String> autoDropItems = new java.util.ArrayList<>();
""" + config_text[pos:]
config_file.write_text(config_text)

# Implement explicit allowlist dropping. It never acts with a GUI/container open.
drop = base / "modules/AutoDrop.java"
drop.parent.mkdir(parents=True, exist_ok=True)
drop.write_text(r'''package com.t1deedyn.tools.modules;

import com.t1deedyn.tools.config.ConfigManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import java.util.Locale;
import java.util.Map;

public final class AutoDrop {
    private static final Map<String, String> RU = Map.ofEntries(
        Map.entry("камень", "minecraft:stone"),
        Map.entry("булыжник", "minecraft:cobblestone"),
        Map.entry("земля", "minecraft:dirt"),
        Map.entry("дерн", "minecraft:grass_block"),
        Map.entry("дёрн", "minecraft:grass_block"),
        Map.entry("песок", "minecraft:sand"),
        Map.entry("красный песок", "minecraft:red_sand"),
        Map.entry("гравий", "minecraft:gravel"),
        Map.entry("незерак", "minecraft:netherrack"),
        Map.entry("глубинный сланец", "minecraft:deepslate"),
        Map.entry("андезит", "minecraft:andesite"),
        Map.entry("диорит", "minecraft:diorite"),
        Map.entry("гранит", "minecraft:granite"),
        Map.entry("палка", "minecraft:stick"),
        Map.entry("уголь", "minecraft:coal"),
        Map.entry("стекло", "minecraft:glass"),
        Map.entry("глина", "minecraft:clay_ball"),
        Map.entry("семена", "minecraft:wheat_seeds")
    );
    private static long nextDropAt;
    private AutoDrop() {}

    public static void tick(MinecraftClient client) {
        var c = ConfigManager.CONFIG;
        if (!c.autoDropEnabled || c.autoDropItems == null || c.autoDropItems.isEmpty()) return;
        if (client.player == null || client.world == null || client.interactionManager == null) return;
        if (client.currentScreen != null || client.player.currentScreenHandler != client.player.playerScreenHandler) return;
        long now = System.currentTimeMillis();
        if (now < nextDropAt) return;
        for (Slot slot : client.player.playerScreenHandler.slots) {
            if (slot.id < 9 || slot.id > 44 || slot.inventory != client.player.getInventory() || !slot.hasStack()) continue;
            ItemStack stack = slot.getStack();
            if (!matches(stack, c.autoDropItems)) continue;
            client.interactionManager.clickSlot(client.player.playerScreenHandler.syncId, slot.id, 1,
                    SlotActionType.THROW, client.player);
            nextDropAt = now + Math.max(100, c.autoDropDelayMs);
            return;
        }
    }

    private static boolean matches(ItemStack stack, java.util.List<String> configured) {
        var itemId = Registries.ITEM.getId(stack.getItem());
        String id = itemId.toString().toLowerCase(Locale.ROOT);
        String path = itemId.getPath().toLowerCase(Locale.ROOT);
        String display = stack.getName().getString().trim().toLowerCase(Locale.ROOT);
        for (String raw : configured) {
            if (raw == null || raw.isBlank()) continue;
            String query = raw.trim().toLowerCase(Locale.ROOT);
            String alias = RU.get(query);
            if (query.equals(id) || query.equals(path) || (alias != null && alias.equals(id)) || query.equals(display)) return true;
        }
        return false;
    }
}
''')

cfg = base / "config/ConfigManager.java"
cs = cfg.read_text()
anchor = "            CONFIG.autoBerryMaxActionsPerScan = Math.max(1, Math.min(4, CONFIG.autoBerryMaxActionsPerScan));"
if "CONFIG.autoDropItems == null" not in cs:
    cs = cs.replace(anchor, anchor + """
            CONFIG.autoDropDelayMs = Math.max(100, Math.min(2000, CONFIG.autoDropDelayMs));
            if (CONFIG.autoDropItems == null) CONFIG.autoDropItems = new ArrayList<>();
            CONFIG.autoDropItems.removeIf(item -> item == null || item.isBlank());
            if (CONFIG.autoDropItems.size() > 100) CONFIG.autoDropItems = new ArrayList<>(CONFIG.autoDropItems.subList(0, 100));""")
cfg.write_text(cs)

ui = base / "gui/MainScreen.java"
s = ui.read_text()

# Keep the existing timer/profile/settings screens and replace only the Farm module flow.
s = s.replace("import org.lwjgl.glfw.GLFW;", "import org.lwjgl.glfw.GLFW;\nimport net.minecraft.client.gui.widget.TextFieldWidget;")
if "private TextFieldWidget dropInput;" not in s:
    s = s.replace('    private String profileNotice = "";', '    private String profileNotice = "";\n    private TextFieldWidget dropInput;\n    private int dropListScroll;')
s = s.replace("private static final int PANEL_W = 420;", "private static final int PANEL_W = 520;")
s = s.replace("private static final int PANEL_H = 390;", "private static final int PANEL_H = 450;")
s = s.replace("panelY = (height - PANEL_H) / 2;", "panelY = Math.max(8, (height - PANEL_H) / 2);")
s = s.replace('.dimensions(panelX + 12, panelY + 48, 84, 22)', '.dimensions(panelX + 12, panelY + 48, 112, 22)')
s = s.replace('.dimensions(panelX + 104, panelY + 48, 84, 22)', '.dimensions(panelX + 136, panelY + 48, 112, 22)')
s = s.replace('.dimensions(panelX + 196, panelY + 48, 84, 22)', '.dimensions(panelX + 260, panelY + 48, 112, 22)')
s = s.replace('.dimensions(panelX + 288, panelY + 48, 90, 22)', '.dimensions(panelX + 384, panelY + 48, 124, 22)')

start = s.index("    private void buildFarmPage() {")
end = s.index("    private void buildTimerPage() {", start)

methods = r"""
    private void addBackButton() {
        addDrawableChild(ButtonWidget.builder(Text.literal("‹ Назад"), b -> {
            page = 0; dropInput = null; rebuild();
        }).dimensions(panelX + 18, panelY + 94, 90, 22).build());
    }

    private void buildFarmPage() {
        ModConfig c = ConfigManager.CONFIG;
        addDrawableChild(ButtonWidget.builder(Text.literal("АВТОКЛИКЕР  ·  " + (c.autoClickerEnabled ? "ВКЛ" : "ВЫКЛ")), b -> {
            page = 4; rebuild();
        }).dimensions(panelX + 20, panelY + 126, 232, 72).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("АВТОСБОР ЯГОД  ·  " + (c.autoBerryEnabled ? "ВКЛ" : "ВЫКЛ")), b -> {
            page = 5; rebuild();
        }).dimensions(panelX + 268, panelY + 126, 232, 72).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("АВТОДРОП  ·  " + (c.autoDropEnabled ? "ВКЛ" : "ВЫКЛ")), b -> {
            page = 6; rebuild();
        }).dimensions(panelX + 20, panelY + 214, 232, 72).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("ТАЙМЕРЫ  →"), b -> {
            page = 1; rebuild();
        }).dimensions(panelX + 268, panelY + 214, 232, 72).build());
    }

    private void buildClickerPage() {
        ModConfig c = ConfigManager.CONFIG;
        addBackButton();
        addDrawableChild(ButtonWidget.builder(Text.literal("Автокликер: " + (c.autoClickerEnabled ? "ВКЛ" : "ВЫКЛ")), b -> {
            c.autoClickerEnabled = !c.autoClickerEnabled; ConfigManager.save(); rebuild();
        }).dimensions(panelX + 20, panelY + 132, 232, 28).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Кнопка: " + (c.autoClickerRightClick ? "ПКМ" : "ЛКМ")), b -> {
            c.autoClickerRightClick = !c.autoClickerRightClick; ConfigManager.save(); rebuild();
        }).dimensions(panelX + 268, panelY + 132, 232, 28).build());
        addDrawableChild(new SliderWidget(panelX + 20, panelY + 178, 480, 22,
                Text.literal("Интервал клика: " + c.autoClickerIntervalMs + " мс"), (c.autoClickerIntervalMs - 100) / 9900.0) {
            @Override protected void updateMessage() { setMessage(Text.literal("Интервал клика: " + c.autoClickerIntervalMs + " мс")); }
            @Override protected void applyValue() {
                c.autoClickerIntervalMs = Math.max(100, Math.min(10000, 100 + (int)Math.round(value * 9900 / 50.0) * 50));
                ConfigManager.save();
            }
        });
        addDrawableChild(ButtonWidget.builder(Text.literal("Бинд включения: " + ToolsClient.getClickerKeyName()), b -> {
            capturingBind = 1; ToolsClient.setKeyCaptureActive(true); rebuild();
        }).dimensions(panelX + 20, panelY + 220, 232, 26).build());
    }

    private void buildBerryPage() {
        ModConfig c = ConfigManager.CONFIG;
        addBackButton();
        addDrawableChild(ButtonWidget.builder(Text.literal("Автосбор: " + (c.autoBerryEnabled ? "ВКЛ" : "ВЫКЛ")), b -> {
            c.autoBerryEnabled = !c.autoBerryEnabled; ConfigManager.save(); rebuild();
        }).dimensions(panelX + 20, panelY + 130, 232, 26).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Подсветка: " + (c.autoBerryHighlight ? "ВКЛ" : "ВЫКЛ")), b -> {
            c.autoBerryHighlight = !c.autoBerryHighlight; ConfigManager.save(); rebuild();
        }).dimensions(panelX + 268, panelY + 130, 232, 26).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Зрелость: " + (c.autoBerryIncludeAge2 ? "с 2 стадии" : "только спелые")), b -> {
            c.autoBerryIncludeAge2 = !c.autoBerryIncludeAge2; ConfigManager.save(); rebuild();
        }).dimensions(panelX + 20, panelY + 164, 232, 24).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Бинд: " + ToolsClient.getBerryKeyName()), b -> {
            capturingBind = 3; ToolsClient.setKeyCaptureActive(true); rebuild();
        }).dimensions(panelX + 268, panelY + 164, 232, 24).build());
        addDrawableChild(new SliderWidget(panelX + 20, panelY + 202, 480, 20,
                Text.literal("Радиус: " + String.format(java.util.Locale.ROOT, "%.1f", c.autoBerryRadius)), (c.autoBerryRadius - 1.0) / 4.0) {
            @Override protected void updateMessage() { setMessage(Text.literal("Радиус: " + String.format(java.util.Locale.ROOT, "%.1f", c.autoBerryRadius))); }
            @Override protected void applyValue() { c.autoBerryRadius = Math.max(1.0, Math.min(5.0, 1.0 + Math.round(value * 8.0) * 0.5)); ConfigManager.save(); }
        });
        addDrawableChild(new SliderWidget(panelX + 20, panelY + 230, 480, 20,
                Text.literal("Задержка сбора: " + c.autoBerryActionDelayMs + " мс"), (c.autoBerryActionDelayMs - 50) / 950.0) {
            @Override protected void updateMessage() { setMessage(Text.literal("Задержка сбора: " + c.autoBerryActionDelayMs + " мс")); }
            @Override protected void applyValue() { c.autoBerryActionDelayMs = Math.max(50, Math.min(1000, 50 + (int)Math.round(value * 950 / 10.0) * 10)); ConfigManager.save(); }
        });
        addDrawableChild(new SliderWidget(panelX + 20, panelY + 258, 480, 20,
                Text.literal("Сканирование: " + c.autoBerryScanIntervalTicks + " тик."), (c.autoBerryScanIntervalTicks - 1) / 19.0) {
            @Override protected void updateMessage() { setMessage(Text.literal("Сканирование: " + c.autoBerryScanIntervalTicks + " тик.")); }
            @Override protected void applyValue() { c.autoBerryScanIntervalTicks = 1 + (int)Math.round(value * 19.0); ConfigManager.save(); }
        });
        addDrawableChild(new SliderWidget(panelX + 20, panelY + 286, 480, 20,
                Text.literal("Действий за цикл: " + c.autoBerryMaxActionsPerScan), (c.autoBerryMaxActionsPerScan - 1) / 3.0) {
            @Override protected void updateMessage() { setMessage(Text.literal("Действий за цикл: " + c.autoBerryMaxActionsPerScan)); }
            @Override protected void applyValue() { c.autoBerryMaxActionsPerScan = 1 + (int)Math.round(value * 3.0); ConfigManager.save(); }
        });
        addDrawableChild(new SliderWidget(panelX + 20, panelY + 314, 480, 20,
                Text.literal("Высота поиска: ±" + c.autoBerryVerticalRange), (c.autoBerryVerticalRange - 1) / 5.0) {
            @Override protected void updateMessage() { setMessage(Text.literal("Высота поиска: ±" + c.autoBerryVerticalRange)); }
            @Override protected void applyValue() { c.autoBerryVerticalRange = 1 + (int)Math.round(value * 5.0); ConfigManager.save(); }
        });
    }

    private void buildDropPage() {
        ModConfig c = ConfigManager.CONFIG;
        addBackButton();
        addDrawableChild(ButtonWidget.builder(Text.literal("Автодроп: " + (c.autoDropEnabled ? "ВКЛ" : "ВЫКЛ")), b -> {
            c.autoDropEnabled = !c.autoDropEnabled; ConfigManager.save(); rebuild();
        }).dimensions(panelX + 20, panelY + 128, 480, 26).build());

        dropInput = new TextFieldWidget(textRenderer, panelX + 20, panelY + 164, 350, 22, Text.empty());
        dropInput.setMaxLength(64);
        dropInput.setPlaceholder(Text.literal("Например: камень, булыжник, minecraft:dirt"));
        addDrawableChild(dropInput);
        addDrawableChild(ButtonWidget.builder(Text.literal("+ Добавить"), b -> {
            String value = dropInput == null ? "" : dropInput.getText().trim();
            if (!value.isEmpty() && c.autoDropItems.stream().noneMatch(v -> v.equalsIgnoreCase(value)) && c.autoDropItems.size() < 100) {
                c.autoDropItems.add(value); ConfigManager.save(); dropListScroll = Math.max(0, c.autoDropItems.size() - 5); rebuild();
            }
        }).dimensions(panelX + 380, panelY + 164, 120, 22).build());

        addDrawableChild(new SliderWidget(panelX + 20, panelY + 198, 480, 20,
                Text.literal("Пауза между выбросами: " + c.autoDropDelayMs + " мс"), (c.autoDropDelayMs - 100) / 1900.0) {
            @Override protected void updateMessage() { setMessage(Text.literal("Пауза между выбросами: " + c.autoDropDelayMs + " мс")); }
            @Override protected void applyValue() { c.autoDropDelayMs = 100 + (int)Math.round(value * 1900 / 50.0) * 50; ConfigManager.save(); }
        });

        int maxScroll = Math.max(0, c.autoDropItems.size() - 5);
        dropListScroll = Math.max(0, Math.min(dropListScroll, maxScroll));
        for (int i = dropListScroll; i < Math.min(c.autoDropItems.size(), dropListScroll + 5); i++) {
            final String item = c.autoDropItems.get(i);
            int row = i - dropListScroll;
            int y = panelY + 232 + row * 25;
            addDrawableChild(ButtonWidget.builder(Text.literal("• " + item), b -> {})
                    .dimensions(panelX + 20, y, 390, 22).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Убрать"), b -> {
                c.autoDropItems.remove(item); ConfigManager.save(); rebuild();
            }).dimensions(panelX + 418, y, 82, 22).build());
        }
        if (c.autoDropItems.size() > 5) {
            addDrawableChild(ButtonWidget.builder(Text.literal("↑"), b -> { dropListScroll = Math.max(0, dropListScroll - 1); rebuild(); })
                    .dimensions(panelX + 20, panelY + 364, 38, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("↓"), b -> { dropListScroll = Math.min(maxScroll, dropListScroll + 1); rebuild(); })
                    .dimensions(panelX + 64, panelY + 364, 38, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal((dropListScroll + 1) + "-" + Math.min(c.autoDropItems.size(), dropListScroll + 5) + " / " + c.autoDropItems.size()), b -> {})
                    .dimensions(panelX + 112, panelY + 364, 120, 20).build());
        }
    }

"""
s = s[:start] + methods + s[end:]
s = s.replace("        if (page == 0) buildFarmPage();", """        if (page == 0) buildFarmPage();
        if (page == 4) buildClickerPage();
        if (page == 5) buildBerryPage();
        if (page == 6) buildDropPage();""")

# Keep title/header readable and add a restrained star field outside the panel.
s = s.replace("        context.fill(0, 0, width, height, 0x4205000B);\n", "")
s = s.replace("        GuiDraw.panel(context, panelX, panelY, PANEL_W, PANEL_H);", """        drawStarfield(context);
        GuiDraw.panel(context, panelX, panelY, PANEL_W, PANEL_H);""")
s = s.replace('context.drawText(textRenderer, "1.21.0  •  Fabric  •  PvE_BoTiK", panelX + 230, panelY + 18, 0xFF9B91A8, false);',
              'context.drawText(textRenderer, "Minecraft 1.21.0  •  Fabric", panelX + 300, panelY + 18, 0xFF9B91A8, false);')
old_title = '        if (page == 1) {'
title = """        String pageTitle = switch (page) {
            case 0 -> "МОДУЛИ ФАРМА";
            case 1 -> "ТАЙМЕРЫ";
            case 2 -> "ПРОФИЛИ";
            case 3 -> "НАСТРОЙКИ";
            case 4 -> "АВТОКЛИКЕР";
            case 5 -> "АВТОСБОР ЯГОД";
            case 6 -> "АВТОДРОП";
            default -> "PvE_BoTiK";
        };
        int pageTitleWidth = textRenderer.getWidth(pageTitle);
        context.drawText(textRenderer, pageTitle, panelX + (PANEL_W - pageTitleWidth) / 2, panelY + 78, 0xFFBDA5E8, false);
"""
s = s.replace(old_title, title + old_title)
s = s.replace('        if (capturingBind != 0) context.drawText', '        if (page == 0) context.drawText(textRenderer, "Выбери модуль, чтобы открыть отдельные настройки.", panelX + 20, panelY + 318, 0xFF9B91A8, false);\n        if (page == 6) context.drawText(textRenderer, "Можно вводить русское название или ID minecraft:item.", panelX + 20, panelY + 416, 0xFF9B91A8, false);\n        if (capturingBind != 0) context.drawText')

# Add no-blur background override and star points outside the panel.
if "private void drawStarfield" not in s:
    marker = "    @Override\n    public void render(DrawContext context, int mouseX, int mouseY, float delta) {"
    helper = """    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // Keep the live world sharp: no vanilla blur and no full-screen dark overlay.
    }

    private void drawStarfield(DrawContext context) {
        for (int i = 0; i < 46; i++) {
            int sx = (i * 97 + 31) % Math.max(1, width);
            int sy = (i * 53 + 17) % Math.max(1, height);
            if (sx >= panelX - 5 && sx <= panelX + PANEL_W + 5 && sy >= panelY - 5 && sy <= panelY + PANEL_H + 5) continue;
            int color = (i % 6 == 0) ? 0xBBAE91E8 : 0x668F83B4;
            context.fill(sx, sy, sx + (i % 7 == 0 ? 2 : 1), sy + 1, color);
        }
    }

"""
    s = s.replace(marker, helper + marker)

# Mouse-wheel scrolling for the item allowlist, with touch-friendly arrows retained.
if "public boolean mouseScrolled(" not in s:
    marker = "    @Override\n    public boolean mouseClicked(double mouseX, double mouseY, int button) {"
    scroll = """    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (page == 6 && ConfigManager.CONFIG.autoDropItems != null && ConfigManager.CONFIG.autoDropItems.size() > 5
                && mouseX >= panelX && mouseX <= panelX + PANEL_W && mouseY >= panelY + 220 && mouseY <= panelY + PANEL_H - 30) {
            int max = Math.max(0, ConfigManager.CONFIG.autoDropItems.size() - 5);
            dropListScroll = Math.max(0, Math.min(max, dropListScroll + (verticalAmount < 0 ? 1 : -1)));
            rebuild();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

"""
    s = s.replace(marker, scroll + marker)

# Key capture routes remain the existing supported bind APIs.
ui.write_text(s)

# Ensure AutoDrop tick is wired and imports are mapped to named Yarn APIs.
client = base / "client/ToolsClient.java"
cs = client.read_text()
if "import com.t1deedyn.tools.modules.AutoDrop;" not in cs:
    cs = cs.replace("import com.t1deedyn.tools.modules.AutoBerry;", "import com.t1deedyn.tools.modules.AutoBerry;\nimport com.t1deedyn.tools.modules.AutoDrop;")
if "AutoDrop.tick(client);" not in cs:
    cs = cs.replace("            AutoBerry.tick(client);", "            AutoBerry.tick(client);\n            AutoDrop.tick(client);")
client.write_text(cs)

# AutoDrop safety: only explicit allowlist, only player inventory, no GUI/container and one stack per delay.
drop = base / "modules/AutoDrop.java"
ds = drop.read_text()
ds = ds.replace('Map.entry("палка", "minecraft:stick"),', 'Map.entry("палка", "minecraft:stick"),\n        Map.entry("камни", "minecraft:stone"),\n        Map.entry("булыжники", "minecraft:cobblestone"),\n        Map.entry("земля", "minecraft:dirt"),\n        Map.entry("грязь", "minecraft:dirt"),\n        Map.entry("песчинки", "minecraft:sand"),\n        Map.entry("глина", "minecraft:clay_ball"),\n        Map.entry("листва", "minecraft:oak_leaves"),\n        Map.entry("саженец дуба", "minecraft:oak_sapling"),\n        Map.entry("семена", "minecraft:wheat_seeds"),')
drop.write_text(ds)

# Localized module label and metadata.
meta = Path("T1deedynToolsBuild/src/main/resources/fabric.mod.json")
data = json.loads(meta.read_text())
data["name"] = "PvE_BoTiK"
data["description"] = "Client-side modules: clicker, sweet berry collector, item auto-drop, timers and HUD."
data["authors"] = ["PvE_BoTiK"]
meta.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n")

lang = Path("T1deedynToolsBuild/src/main/resources/assets/t1deedyntools/lang/ru_ru.json")
if lang.exists():
    data = json.loads(lang.read_text())
    data["category.t1deedyntools"] = "PvE_BoTiK"
    data["key.t1deedyntools.open_menu"] = "Открыть меню PvE_BoTiK"
    data["key.t1deedyntools.toggle_drop"] = "Переключить автодроп"
    lang.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n")

# HUD title and module list use the requested centered heading.
hud = base / "hud/TimerHud.java"
hs = hud.read_text()
if 'LINES[lineCount] = "Автодроп";' not in hs:
    anchor = "        for (TimerEntry timer : config.timers) {"
    hs = hs.replace(anchor, """        if (config.autoDropEnabled && lineCount < max) {
            LINES[lineCount] = "Автодроп";
            COLORS[lineCount++] = 0xFFFFB36B;
        }
""" + anchor)
hs = hs.replace('"PvE_BoTiK  /  BINDS"', '"ХУЙНЮШКИ"')
hs = hs.replace('"Нет активных таймеров"', '"Нет активных функций"')
hs = hs.replace('''        context.drawText(client.textRenderer, "ХУЙНЮШКИ", x + 7, y + 6, 0xFFE9DDFB, false);''', '''        String hudTitle = "ХУЙНЮШКИ";
        int hudTitleWidth = client.textRenderer.getWidth(hudTitle);
        context.drawText(client.textRenderer, hudTitle, x + Math.max(7, (174 - hudTitleWidth) / 2), y + 6, 0xFFE9DDFB, false);''')
hud.write_text(hs)

# Sanitize the allowlist after loading old or partially written configuration.
cfg = base / "config/ConfigManager.java"
cs = cfg.read_text()
anchor = "            CONFIG.autoBerryMaxActionsPerScan = Math.max(1, Math.min(4, CONFIG.autoBerryMaxActionsPerScan));"
if "CONFIG.autoDropItems == null" not in cs:
    cs = cs.replace(anchor, anchor + """
            CONFIG.autoDropDelayMs = Math.max(100, Math.min(2000, CONFIG.autoDropDelayMs));
            if (CONFIG.autoDropItems == null) CONFIG.autoDropItems = new ArrayList<>();
            CONFIG.autoDropItems.removeIf(item -> item == null || item.isBlank());
            if (CONFIG.autoDropItems.size() > 100) CONFIG.autoDropItems = new ArrayList<>(CONFIG.autoDropItems.subList(0, 100));""")
cfg.write_text(cs)

print("Rebuilt Farm hub with separate module pages and safe allowlist AutoDrop UI.")
