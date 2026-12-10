from pathlib import Path

root = Path("T1deedynToolsBuild/src/main/java/com/t1deedyn/tools")
ui = root / "gui/MainScreen.java"
s = ui.read_text()
# Keep the world completely clear: remove the remaining legacy translucent full-screen fill.
s = s.replace("        context.fill(0, 0, width, height, 0x9905000B);\\n", "")
s = s.replace("        context.fill(0, 0, width, height, 0x4205000B);\\n", "")
# The older UI uses a different version string than the Stage 13 preview.
old = '        context.drawText(textRenderer, "Minecraft 1.21.0  •  Fabric", panelX + 220, panelY + 18, 0xFF9B91A8, false);'
new = old + '''
        String pageTitle = switch (page) { case 0 -> "ФАРМ И АВТОДЕЙСТВИЯ"; case 1 -> "МУЛЬТИТАЙМЕРЫ"; case 2 -> "ПРОФИЛИ"; default -> "НАСТРОЙКИ HUD"; };
        context.drawText(textRenderer, pageTitle, panelX + 18, panelY + 76, 0xFFBDA5E8, false);
        GuiDraw.roundedRect(context, panelX + 14, panelY + 86, PANEL_W - 28, 1, 0, 0x553C3150);'''
s = s.replace(old, new)
# In the intermediary source variant the equivalent render call is remapped by Loom after this patch.
ui.write_text(s)

preview = root / "gui/HudPositionScreen.java"
s = preview.read_text()
s = s.replace("T1DEEDYN / TIMERS", "PvE_BoTiK / BINDS")
s = s.replace("Feed       01:24", "Auto Clicker [F8]")
s = s.replace("Heal       04:52", "Автосбор ягод [F7]")
preview.write_text(s)
