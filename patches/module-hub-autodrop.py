from pathlib import Path
import re, json

base = Path("T1deedynToolsBuild/src/main/java/com/t1deedyn/tools")
config_file = base / "config/ModConfig.java"
s = config_file.read_text()
if "autoDropItems" not in s:
    pos = s.rfind("}")
    s = s[:pos] + """
    // AutoDrop only drops items explicitly listed by the player.
    public boolean autoDropEnabled = false;
    public int autoDropDelayMs = 200;
    public java.util.List<String> autoDropItems = new java.util.ArrayList<>();
""" + s[pos:]
config_file.write_text(s)

config_manager = base / "config/ConfigManager.java"
s = config_manager.read_text()
if "CONFIG.autoDropDelayMs" not in s:
    anchor = "CONFIG.autoBerryVerticalRange = Math.max(1, Math.min(6, CONFIG.autoBerryVerticalRange));"
    s = s.replace(anchor, anchor + """
            CONFIG.autoDropDelayMs = Math.max(100, Math.min(2000, CONFIG.autoDropDelayMs));
            if (CONFIG.autoDropItems == null) CONFIG.autoDropItems = new ArrayList<>();
            CONFIG.autoDropItems.removeIf(item -> item == null || item.isBlank());
            if (CONFIG.autoDropItems.size() > 100) CONFIG.autoDropItems = new ArrayList<>(CONFIG.autoDropItems.subList(0, 100));""")
config_manager.write_text(s)

auto_drop = r'''package com.t1deedyn.tools.modules;

import com.t1deedyn.tools.config.ConfigManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import java.util.Locale;
import java.util.Map;

/** Drops only explicitly selected inventory items. Never operates while a container or GUI is open. */
public final class AutoDrop {
    private static final Map<String, String> RU_ALIASES = Map.ofEntries(
        Map.entry("камень", "minecraft:stone"),
        Map.entry("булыжник", "minecraft:cobblestone"),
        Map.entry("земля", "minecraft:dirt"),
        Map.entry("дёрн", "minecraft:grass_block"),
        Map.entry("дерн", "minecraft:grass_block"),
        Map.entry("песок", "minecraft:sand"),
        Map.entry("красный песок", "minecraft:red_sand"),
        Map.entry("гравий", "minecraft:gravel"),
        Map.entry("незерак", "minecraft:netherrack"),
        Map.entry("глубинный сланец", "minecraft:deepslate"),
        Map.entry("андезит", "minecraft:andesite"),
        Map.entry("диорит", "minecraft:diorite"),
        Map.entry("гранит", "minecraft:granite"),
        Map.entry("палка", "minecraft:stick"),
        Map.entry("палки", "minecraft:stick"),
        Map.entry("уголь", "minecraft:coal"),
        Map.entry("стекло", "minecraft:glass"),
        Map.entry("мак", "minecraft:poppy"),
        Map.entry("семена пшеницы", "minecraft:wheat_seeds")
    );
    private static long nextDropAt;
    private AutoDrop() {}

    public static void tick(MinecraftClient client) {
        var config = ConfigManager.CONFIG;
        if (!config.autoDropEnabled || config.autoDropItems == null || config.autoDropItems.isEmpty()) return;
        if (client.player == null || client.world == null || client.interactionManager == null) return;
        if (client.currentScreen != null || client.player.currentScreenHandler != client.player.playerScreenHandler) return;
        long now = System.currentTimeMillis();
        if (now < nextDropAt) return;
        for (Slot slot : client.player.playerScreenHandler.slots) {
            if (slot.id < 9 || slot.id > 44 || slot.inventory != client.player.getInventory() || !slot.hasStack()) continue;
            ItemStack stack = slot.getStack();
            if (!matches(stack, config.autoDropItems)) continue;
            client.interactionManager.clickSlot(client.player.playerScreenHandler.syncId, slot.id, 1,
                    SlotActionType.THROW, client.player);
            nextDropAt = now + Math.max(100, config.autoDropDelayMs);
            return;
        }
    }

    private static boolean matches(ItemStack stack, java.util.List<String> configured) {
        String id = Registries.ITEM.getId(stack.getItem()).toString().toLowerCase(Locale.ROOT);
        String path = Registries.ITEM.getId(stack.getItem()).getPath().toLowerCase(Locale.ROOT);
        String display = stack.getName().getString().trim().toLowerCase(Locale.ROOT);
        for (String raw : configured) {
            if (raw == null || raw.isBlank()) continue;
            String query = raw.trim().toLowerCase(Locale.ROOT);
            String alias = RU_ALIASES.get(query);
            if (query.equals(id) || query.equals(path) || (alias != null && alias.equals(id)) || query.equals(display)) return true;
        }
        return false;
    }
}
'''
(base / "modules/AutoDrop.java").write_text(auto_drop)

client_file = base / "client/ToolsClient.java"
s = client_file.read_text()
if "import com.t1deedyn.tools.modules.AutoDrop;" not in s:
    s = s.replace("import com.t1deedyn.tools.modules.AutoBerry;", "import com.t1deedyn.tools.modules.AutoBerry;\nimport com.t1deedyn.tools.modules.AutoDrop;")
if "AutoDrop.tick(client);" not in s:
    s = s.replace("            AutoBerry.tick(client);", "            AutoBerry.tick(client);\n            AutoDrop.tick(client);")
client_file.write_text(s)

# Farm menu becomes a category hub; each feature gets its own settings page.
ui = base / "gui/MainScreen.java"
s = ui.read_text()
if "import net.minecraft.class_342;" not in s:
    s = s.replace("import net.minecraft.class_2561;", "import net.minecraft.class_2561;\\nimport net.minecraft.class_342;")
if "private class_342 dropInput;" not in s:
    s = s.replace("    private String profileNotice = \"\";", "    private String profileNotice = \"\";\n    private class_342 dropInput;\n    private int dropListScroll;")
s = s.replace("private static final int PANEL_W = 390;", "private static final int PANEL_W = 520;")
s = s.replace("private static final int PANEL_H = 410;", "private static final int PANEL_H = 450;")
# top navigation tabs
s = s.replace(".method_46434(panelX + 12, panelY + 48, 84, 22)", ".method_46434(panelX + 12, panelY + 48, 112, 22)")
s = s.replace(".method_46434(panelX + 104, panelY + 48, 84, 22)", ".method_46434(panelX + 136, panelY + 48, 112, 22)")
s = s.replace(".method_46434(panelX + 196, panelY + 48, 84, 22)", ".method_46434(panelX + 260, panelY + 48, 112, 22)")
s = s.replace(".method_46434(panelX + 288, panelY + 48, 90, 22)", ".method_46434(panelX + 384, panelY + 48, 124, 22)")

# Replace old Farm page method, stopping immediately before timer page.
start = s.index("    private void buildFarmPage() {")
end = s.index("    private void buildTimerPage() {", start)
new_methods = r'''    private void buildFarmPage() {
        ModConfig c = ConfigManager.CONFIG;
        method_37063(class_4185.method_46430(class_2561.method_43470("АВТОКЛИКЕР  ·  " + (c.autoClickerEnabled ? "ВКЛ" : "ВЫКЛ")), b -> { page = 4; rebuild(); })
                .method_46434(panelX + 20, panelY + 112, 232, 76).method_46431());
        method_37063(class_4185.method_46430(class_2561.method_43470("АВТОСБОР ЯГОД  ·  " + (c.autoBerryEnabled ? "ВКЛ" : "ВЫКЛ")), b -> { page = 5; rebuild(); })
                .method_46434(panelX + 268, panelY + 112, 232, 76).method_46431());
        method_37063(class_4185.method_46430(class_2561.method_43470("АВТОДРОП  ·  " + (c.autoDropEnabled ? "ВКЛ" : "ВЫКЛ")), b -> { page = 6; rebuild(); })
                .method_46434(panelX + 20, panelY + 204, 232, 76).method_46431());
        method_37063(class_4185.method_46430(class_2561.method_43470("Настройки таймеров →"), b -> { page = 1; rebuild(); })
                .method_46434(panelX + 268, panelY + 204, 232, 76).method_46431());
    }

    private void backToFarm() { page = 0; dropInput = null; rebuild(); }

    private void addBackButton() {
        method_37063(class_4185.method_46430(class_2561.method_43470("‹ Назад"), b -> backToFarm())
                .method_46434(panelX + 18, panelY + 96, 84, 22).method_46431());
    }

    private void buildClickerPage() {
        ModConfig c = ConfigManager.CONFIG;
        addBackButton();
        method_37063(class_4185.method_46430(class_2561.method_43470("Автокликер: " + (c.autoClickerEnabled ? "ВКЛ" : "ВЫКЛ")), b -> {
            c.autoClickerEnabled = !c.autoClickerEnabled; ConfigManager.save(); rebuild();
        }).method_46434(panelX + 20, panelY + 132, 232, 26).method_46431());
        method_37063(class_4185.method_46430(class_2561.method_43470("Кнопка: " + (c.autoClickerRightClick ? "ПКМ" : "ЛКМ")), b -> {
            c.autoClickerRightClick = !c.autoClickerRightClick; ConfigManager.save(); rebuild();
        }).method_46434(panelX + 268, panelY + 132, 232, 26).method_46431());
        method_37063(new class_357(panelX + 20, panelY + 178, 480, 22,
                class_2561.method_43470("Интервал клика: " + c.autoClickerIntervalMs + " мс"),
                (c.autoClickerIntervalMs - 100) / 9900.0) {
            @Override protected void method_25346() { method_25355(class_2561.method_43470("Интервал клика: " + c.autoClickerIntervalMs + " мс")); }
            @Override protected void method_25344() { c.autoClickerIntervalMs = 100 + (int)Math.round(field_22753 * 9900 / 50.0) * 50; c.autoClickerIntervalMs = Math.max(100, Math.min(10000, c.autoClickerIntervalMs)); ConfigManager.save(); }
        });
        method_37063(class_4185.method_46430(class_2561.method_43470("Бинд включения: " + ToolsClient.getClickerKeyName()), b -> {
            capturingBind = 1; ToolsClient.setKeyCaptureActive(true); rebuild();
        }).method_46434(panelX + 20, panelY + 218, 232, 24).method_46431());
    }

    private void buildBerryPage() {
        ModConfig c = ConfigManager.CONFIG;
        addBackButton();
        method_37063(class_4185.method_46430(class_2561.method_43470("Автосбор: " + (c.autoBerryEnabled ? "ВКЛ" : "ВЫКЛ")), b -> {
            c.autoBerryEnabled = !c.autoBerryEnabled; ConfigManager.save(); rebuild();
        }).method_46434(panelX + 20, panelY + 132, 232, 26).method_46431());
        method_37063(class_4185.method_46430(class_2561.method_43470("Подсветка: " + (c.autoBerryHighlight ? "ВКЛ" : "ВЫКЛ")), b -> {
            c.autoBerryHighlight = !c.autoBerryHighlight; ConfigManager.save(); rebuild();
        }).method_46434(panelX + 268, panelY + 132, 232, 26).method_46431());
        method_37063(class_4185.method_46430(class_2561.method_43470("Зрелость: " + (c.autoBerryIncludeAge2 ? "с 2 стадии" : "только спелые")), b -> {
            c.autoBerryIncludeAge2 = !c.autoBerryIncludeAge2; ConfigManager.save(); rebuild();
        }).method_46434(panelX + 20, panelY + 166, 232, 24).method_46431());
        method_37063(class_4185.method_46430(class_2561.method_43470("Бинд: " + ToolsClient.getBerryKeyName()), b -> {
            capturingBind = 3; ToolsClient.setKeyCaptureActive(true); rebuild();
        }).method_46434(panelX + 268, panelY + 166, 232, 24).method_46431());
        method_37063(new class_357(panelX + 20, panelY + 204, 480, 20,
                class_2561.method_43470("Радиус: " + String.format(java.util.Locale.ROOT, "%.1f", c.autoBerryRadius)), (c.autoBerryRadius - 1.0) / 4.0) {
            @Override protected void method_25346() { method_25355(class_2561.method_43470("Радиус: " + String.format(java.util.Locale.ROOT, "%.1f", c.autoBerryRadius))); }
            @Override protected void method_25344() { c.autoBerryRadius = Math.max(1.0, Math.min(5.0, 1.0 + Math.round(field_22753 * 8.0) * 0.5)); ConfigManager.save(); }
        });
        method_37063(new class_357(panelX + 20, panelY + 232, 480, 20,
                class_2561.method_43470("Задержка: " + c.autoBerryActionDelayMs + " мс"), (c.autoBerryActionDelayMs - 50) / 950.0) {
            @Override protected void method_25346() { method_25355(class_2561.method_43470("Задержка: " + c.autoBerryActionDelayMs + " мс")); }
            @Override protected void method_25344() { c.autoBerryActionDelayMs = 50 + (int)Math.round(field_22753 * 950 / 10.0) * 10; ConfigManager.save(); }
        });
        method_37063(new class_357(panelX + 20, panelY + 260, 480, 20,
                class_2561.method_43470("Сканирование: " + c.autoBerryScanIntervalTicks + " тик."), (c.autoBerryScanIntervalTicks - 1) / 19.0) {
            @Override protected void method_25346() { method_25355(class_2561.method_43470("Сканирование: " + c.autoBerryScanIntervalTicks + " тик.")); }
            @Override protected void method_25344() { c.autoBerryScanIntervalTicks = 1 + (int)Math.round(field_22753 * 19.0); ConfigManager.save(); }
        });
        method_37063(new class_357(panelX + 20, panelY + 288, 480, 20,
                class_2561.method_43470("Действий за цикл: " + c.autoBerryMaxActionsPerScan), (c.autoBerryMaxActionsPerScan - 1) / 3.0) {
            @Override protected void method_25346() { method_25355(class_2561.method_43470("Действий за цикл: " + c.autoBerryMaxActionsPerScan)); }
            @Override protected void method_25344() { c.autoBerryMaxActionsPerScan = 1 + (int)Math.round(field_22753 * 3.0); ConfigManager.save(); }
        });
        method_37063(new class_357(panelX + 20, panelY + 316, 480, 20,
                class_2561.method_43470("Высота поиска: ±" + c.autoBerryVerticalRange), (c.autoBerryVerticalRange - 1) / 5.0) {
            @Override protected void method_25346() { method_25355(class_2561.method_43470("Высота поиска: ±" + c.autoBerryVerticalRange)); }
            @Override protected void method_25344() { c.autoBerryVerticalRange = 1 + (int)Math.round(field_22753 * 5.0); ConfigManager.save(); }
        });
    }

    private void buildDropPage() {
        ModConfig c = ConfigManager.CONFIG;
        addBackButton();
        method_37063(class_4185.method_46430(class_2561.method_43470("Автодроп: " + (c.autoDropEnabled ? "ВКЛ" : "ВЫКЛ")), b -> {
            c.autoDropEnabled = !c.autoDropEnabled; ConfigManager.save(); rebuild();
        }).method_46434(panelX + 20, panelY + 128, 480, 26).method_46431());
        dropInput = new class_342(field_22793, panelX + 20, panelY + 164, 350, 22, class_2561.method_43473());
        dropInput.method_1880(64);
        dropInput.method_47404(class_2561.method_43470("Например: камень, булыжник, minecraft:dirt"));
        method_37063(dropInput);
        method_37063(class_4185.method_46430(class_2561.method_43470("+ Добавить"), b -> {
            String value = dropInput == null ? "" : dropInput.method_1882().trim();
            if (!value.isEmpty() && c.autoDropItems.stream().noneMatch(v -> v.equalsIgnoreCase(value)) && c.autoDropItems.size() < 100) {
                c.autoDropItems.add(value); ConfigManager.save(); dropListScroll = Math.max(0, c.autoDropItems.size() - 6); rebuild();
            }
        }).method_46434(panelX + 380, panelY + 164, 120, 22).method_46431());
        method_37063(new class_357(panelX + 20, panelY + 198, 480, 20,
                class_2561.method_43470("Пауза между выбросами: " + c.autoDropDelayMs + " мс"), (c.autoDropDelayMs - 100) / 1900.0) {
            @Override protected void method_25346() { method_25355(class_2561.method_43470("Пауза между выбросами: " + c.autoDropDelayMs + " мс")); }
            @Override protected void method_25344() { c.autoDropDelayMs = 100 + (int)Math.round(field_22753 * 1900 / 50.0) * 50; ConfigManager.save(); }
        });
        int maxScroll = Math.max(0, c.autoDropItems.size() - 6);
        dropListScroll = Math.max(0, Math.min(dropListScroll, maxScroll));
        for (int i = dropListScroll; i < Math.min(c.autoDropItems.size(), dropListScroll + 6); i++) {
            final String item = c.autoDropItems.get(i);
            int row = i - dropListScroll;
            int y = panelY + 232 + row * 25;
            method_37063(class_4185.method_46430(class_2561.method_43470("• " + item), b -> {})
                    .method_46434(panelX + 20, y, 390, 22).method_46431());
            method_37063(class_4185.method_46430(class_2561.method_43470("Убрать"), b -> {
                c.autoDropItems.remove(item); ConfigManager.save(); rebuild();
            }).method_46434(panelX + 418, y, 82, 22).method_46431());
        }
        if (c.autoDropItems.size() > 6) {
            method_37063(class_4185.method_46430(class_2561.method_43470("↑"), b -> { dropListScroll = Math.max(0, dropListScroll - 1); rebuild(); })
                    .method_46434(panelX + 20, panelY + 386, 38, 20).method_46431());
            method_37063(class_4185.method_46430(class_2561.method_43470("↓"), b -> { dropListScroll = Math.min(maxScroll, dropListScroll + 1); rebuild(); })
                    .method_46434(panelX + 64, panelY + 386, 38, 20).method_46431());
            method_37063(class_4185.method_46430(class_2561.method_43470((dropListScroll + 1) + "-" + Math.min(c.autoDropItems.size(), dropListScroll + 6) + " / " + c.autoDropItems.size()), b -> {})
                    .method_46434(panelX + 112, panelY + 386, 120, 20).method_46431());
        }
    }

'''
s = s[:start] + new_methods + s[end:]
# route new subpages
s = s.replace("        if (page == 0) buildFarmPage();", """        if (page == 0) buildFarmPage();
        if (page == 4) buildClickerPage();
        if (page == 5) buildBerryPage();
        if (page == 6) buildDropPage();""")
# Move timers/profile/settings content to right positions if necessary: preserve existing offsets.
# key capture for berry and menu pages
s = s.replace("            if (capturingBind == 2) ToolsClient.rebindHud(keyCode, scanCode);", "            if (capturingBind == 2) ToolsClient.rebindHud(keyCode, scanCode);\n            if (capturingBind == 3) ToolsClient.rebindBerry(keyCode, scanCode);")
# Override screen background, render clear world and starfield instead of vanilla blurred background.
if "public void method_25420(class_332 context" not in s:
    marker = "    @Override\n    public void method_25394(class_332 context, int mouseX, int mouseY, float delta) {"
    s = s.replace(marker, """    @Override
    public void method_25420(class_332 context, int mouseX, int mouseY, float delta) {
        // Intentionally empty: keep the actual game world sharp, with no blur or dark overlay.
    }

    private void drawStarfield(class_332 context) {
        for (int i = 0; i < 34; i++) {
            int sx = (i * 97 + 31) % Math.max(1, field_22789);
            int sy = (i * 53 + 17) % Math.max(1, field_22790);
            if (sx >= panelX - 4 && sx <= panelX + PANEL_W + 4 && sy >= panelY - 4 && sy <= panelY + PANEL_H + 4) continue;
            int color = (i % 5 == 0) ? 0xBBAE91E8 : 0x668F83B4;
            context.method_25294(sx, sy, sx + (i % 7 == 0 ? 2 : 1), sy + 1, color);
        }
    }

""" + marker)
s = s.replace("        GuiDraw.panel(context, panelX, panelY, PANEL_W, PANEL_H);", "        drawStarfield(context);\n        GuiDraw.panel(context, panelX, panelY, PANEL_W, PANEL_H);")
# Replace subtitle and title for farm and subpages; add helper text on hub.
s = s.replace('String pageTitle = switch (page) { case 0 -> "ФАРМ И АВТОДЕЙСТВИЯ"; case 1 -> "МУЛЬТИТАЙМЕРЫ"; case 2 -> "ПРОФИЛИ"; default -> "НАСТРОЙКИ HUD"; };',
'''String pageTitle = switch (page) { case 0 -> "ФАРМ И АВТОДЕЙСТВИЯ"; case 1 -> "МУЛЬТИТАЙМЕРЫ"; case 2 -> "ПРОФИЛИ"; case 4 -> "АВТОКЛИКЕР"; case 5 -> "АВТОСБОР ЯГОД"; case 6 -> "АВТОДРОП"; default -> "НАСТРОЙКИ HUD"; };''')
s = s.replace("        super.method_25394(context, mouseX, mouseY, delta);", """        if (page == 0) {
            context.method_51433(field_22793, "Выбери модуль, чтобы открыть его отдельные настройки.", panelX + 20, panelY + 94, 0xFF9B91A8, false);
            context.method_51433(field_22793, "Каждая функция настраивается независимо.", panelX + 20, panelY + 294, 0xFF8F849A, false);
        } else if (page == 6) {
            context.method_51433(field_22793, "Русские названия, локализованное имя или ID minecraft:item.", panelX + 20, panelY + 420, 0xFF9B91A8, false);
        }
        super.method_25394(context, mouseX, mouseY, delta);""")
# Scroll list by mouse wheel; buttons are also available for touch users.
if "public boolean method_25401(double mouseX" not in s:
    marker = "    @Override\n    public boolean method_25402(double mouseX, double mouseY, int button) {"
    s = s.replace(marker, """    @Override
    public boolean method_25401(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (page == 6 && ConfigManager.CONFIG.autoDropItems != null && ConfigManager.CONFIG.autoDropItems.size() > 6
                && mouseX >= panelX && mouseX <= panelX + PANEL_W && mouseY >= panelY + 220 && mouseY <= panelY + PANEL_H - 30) {
            int max = Math.max(0, ConfigManager.CONFIG.autoDropItems.size() - 6);
            dropListScroll = Math.max(0, Math.min(max, dropListScroll + (verticalAmount < 0 ? 1 : -1)));
            rebuild();
            return true;
        }
        return super.method_25401(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

""" + marker)
# Use correct menu panel positioning when dimensions change.
s = s.replace("panelX = (field_22789 - PANEL_W) / 2;\n        panelY = (field_22790 - PANEL_H) / 2;", "panelX = (field_22789 - PANEL_W) / 2;\n        panelY = Math.max(8, (field_22790 - PANEL_H) / 2);")
ui.write_text(s)

# HUD heading is centered over active entries; autdrop state gets its own line.
hud = base / "hud/TimerHud.java"
s = hud.read_text()
if "Автодроп [" not in s:
    anchor = "        if (config.hudEnabled && lineCount < max) {"
    s = s.replace(anchor, """        if (config.autoDropEnabled && lineCount < max) {
            LINES[lineCount] = "Автодроп";
            COLORS[lineCount++] = 0xFFFFB36B;
        }
""" + anchor)
s = s.replace('context.method_51433(client.field_1772, "ХУЙНЮШКИ", x + 7, y + 6, 0xFFE9DDFB, false);',
'''int titleWidth = client.field_1772.method_1727("ХУЙНЮШКИ");
        context.method_51433(client.field_1772, "ХУЙНЮШКИ", x + Math.max(7, (174 - titleWidth) / 2), y + 6, 0xFFE9DDFB, false);''')
s = s.replace('"Нет активных таймеров"', '"Нет активных функций"')
hud.write_text(s)

print("Applied module hub, scrollable AutoDrop list, no-blur starfield background and centered HUD.")
