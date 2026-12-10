#!/usr/bin/env bash
set -euo pipefail
ROOT="T1deedynToolsBuild"
python3 - <<'PY'
from pathlib import Path
root = Path("T1deedynToolsBuild/src/main/java/com/t1deedyn/tools")
mod = root / "config/ModConfig.java"
s = mod.read_text()
s = s.replace("public int autoBerryScanIntervalTicks = 3;", "public int autoBerryScanIntervalTicks = 1;")
s = s.replace("public int autoBerryActionDelayMs = 90;", "public int autoBerryActionDelayMs = 75;")
s = s.replace("public int autoBerryMaxActionsPerScan = 2;", "public int autoBerryMaxActionsPerScan = 1;")
s = s.replace("public int autoBerryToggleKeyCode = 296; // GLFW F7", "public int autoBerryToggleKeyCode = 296; // GLFW F7" + chr(10) + "    public int autoBerryVerticalRange = 2;")
mod.write_text(s)

cfg = root / "config/ConfigManager.java"
s = cfg.read_text()
s = s.replace("CONFIG.autoBerryMaxActionsPerScan = Math.max(1, Math.min(4, CONFIG.autoBerryMaxActionsPerScan));", "CONFIG.autoBerryMaxActionsPerScan = Math.max(1, Math.min(4, CONFIG.autoBerryMaxActionsPerScan));" + chr(10) + "            CONFIG.autoBerryVerticalRange = Math.max(1, Math.min(6, CONFIG.autoBerryVerticalRange));")
s = s.replace("if (CONFIG.hudToggleKeyCode == CONFIG.autoClickerToggleKeyCode) {", "if (CONFIG.autoBerryToggleKeyCode == CONFIG.autoClickerToggleKeyCode || CONFIG.autoBerryToggleKeyCode == CONFIG.hudToggleKeyCode) CONFIG.autoBerryToggleKeyCode = 296;" + chr(10) + "            if (CONFIG.hudToggleKeyCode == CONFIG.autoClickerToggleKeyCode) {")
cfg.write_text(s)

berry = root / "modules/AutoBerry.java"
s = berry.read_text().replace("int minY = origin.getY() - 2;" + chr(10) + "        int maxY = origin.getY() + 2;", "int verticalRange = Math.max(1, Math.min(6, config.autoBerryVerticalRange));" + chr(10) + "        int minY = origin.getY() - verticalRange;" + chr(10) + "        int maxY = origin.getY() + verticalRange;")
berry.write_text(s)

ui = root / "gui/MainScreen.java"
s = ui.read_text()
s = s.replace("private static final int PANEL_H = 390;", "private static final int PANEL_H = 410;")
s = s.replace("""        addDrawableChild(ButtonWidget.builder(Text.literal("Сохранить настройки"), b -> ConfigManager.save())
                .dimensions(panelX + 20, panelY + 330, 180, 24).build());""", """        addDrawableChild(new SliderWidget(panelX + 20, panelY + 328, 380, 20,
                Text.literal("Высота поиска: ±" + c.autoBerryVerticalRange + " блок."), (c.autoBerryVerticalRange - 1) / 5.0) {
            @Override protected void updateMessage() { setMessage(Text.literal("Высота поиска: ±" + c.autoBerryVerticalRange + " блок.")); }
            @Override protected void applyValue() { c.autoBerryVerticalRange = 1 + (int)Math.round(value * 5.0); ConfigManager.save(); }
        });
        addDrawableChild(ButtonWidget.builder(Text.literal("Сохранить настройки"), b -> ConfigManager.save())
                .dimensions(panelX + 20, panelY + 360, 180, 24).build());""")
s = s.replace("""        context.fill(0, 0, width, height, 0x4205000B);
        GuiDraw.panel(context, panelX, panelY, PANEL_W, PANEL_H);""", """        // No dim overlay or background blur: the world remains clear behind the panel.
        GuiDraw.panel(context, panelX, panelY, PANEL_W, PANEL_H);
        GuiDraw.roundedRect(context, panelX + 10, panelY + 78, PANEL_W - 20, 1, 0, 0x553C3150);""")
s = s.replace("""        context.drawText(textRenderer, "1.21.0  •  Fabric  •  PvE_BoTiK", panelX + 230, panelY + 18, 0xFF9B91A8, false);""", """        context.drawText(textRenderer, "1.21.0  •  Fabric", panelX + 310, panelY + 18, 0xFF9B91A8, false);
        String pageTitle = switch (page) { case 0 -> "ФАРМ И АВТОДЕЙСТВИЯ"; case 1 -> "МУЛЬТИТАЙМЕРЫ"; case 2 -> "ПРОФИЛИ"; default -> "НАСТРОЙКИ HUD"; };
        context.drawText(textRenderer, pageTitle, panelX + 18, panelY + 78, 0xFFBDA5E8, false);""")
ui.write_text(s)

# Child screens must also leave the world unobscured.
for name in ("TimerEditorScreen.java", "ProfileEditorScreen.java", "HudPositionScreen.java"):
    path = root / "gui" / name
    s = path.read_text()
    s = s.replace("        context.fill(0, 0, width, height, 0xCC08050D);" + chr(10), "")
    s = s.replace("        context.fill(0, 0, width, height, 0xDD08050D);" + chr(10), "")
    path.write_text(s)
PY
