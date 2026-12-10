from pathlib import Path
import json

root = Path("T1deedynToolsBuild/src/main")
gui = root / "java/com/t1deedyn/tools/gui/MainScreen.java"
s = gui.read_text()
s = s.replace('T1deedyn Tools', 'PvE_BoTiK')
s = s.replace('T1deedyn', 'PvE_BoTiK')
s = s.replace('private static final int PANEL_H = 270;', 'private static final int PANEL_H = 410;')
s = s.replace('private static final int PANEL_H = 390;', 'private static final int PANEL_H = 410;')
# The legacy farm page had a save button exactly where berry maturity controls now sit.
s = s.replace('''        method_37063(class_4185.method_46430(class_2561.method_43470("Сохранить настройки"), b -> ConfigManager.save())
                .method_46434(panelX + 20, panelY + 176, 165, 22).method_46431());
''', '')
s = s.replace('''        addDrawableChild(ButtonWidget.builder(Text.literal("Сохранить настройки"), b -> ConfigManager.save())
                .dimensions(panelX + 20, panelY + 176, 165, 22).build());''', '')
# Fit berry controls to the actual 390px panel width.
s = s.replace('.method_46434(panelX + 20, panelY + 148, 185, 24)', '.method_46434(panelX + 20, panelY + 148, 165, 24)')
s = s.replace('.method_46434(panelX + 215, panelY + 148, 185, 24)', '.method_46434(panelX + 195, panelY + 148, 165, 24)')
s = s.replace('.method_46434(panelX + 20, panelY + 178, 240, 24)', '.method_46434(panelX + 20, panelY + 178, 210, 24)')
s = s.replace('.method_46434(panelX + 270, panelY + 178, 130, 24)', '.method_46434(panelX + 240, panelY + 178, 120, 24)')
s = s.replace('new class_357(panelX + 20, panelY + 208, 380, 20', 'new class_357(panelX + 20, panelY + 208, 340, 20')
s = s.replace('new class_357(panelX + 20, panelY + 238, 380, 20', 'new class_357(panelX + 20, panelY + 238, 340, 20')
s = s.replace('new class_357(panelX + 20, panelY + 268, 380, 20', 'new class_357(panelX + 20, panelY + 268, 340, 20')
s = s.replace('new class_357(panelX + 20, panelY + 298, 380, 20', 'new class_357(panelX + 20, panelY + 298, 340, 20')
s = s.replace('new class_357(panelX + 20, panelY + 328, 380, 20', 'new class_357(panelX + 20, panelY + 328, 340, 20')
# Newer named-mapped form may be present in a source revision.
s = s.replace('.dimensions(panelX + 20, panelY + 148, 185, 24)', '.dimensions(panelX + 20, panelY + 148, 165, 24)')
s = s.replace('.dimensions(panelX + 215, panelY + 148, 185, 24)', '.dimensions(panelX + 195, panelY + 148, 165, 24)')
s = s.replace('.dimensions(panelX + 20, panelY + 178, 240, 24)', '.dimensions(panelX + 20, panelY + 178, 210, 24)')
s = s.replace('.dimensions(panelX + 270, panelY + 178, 130, 24)', '.dimensions(panelX + 240, panelY + 178, 120, 24)')
s = s.replace('new SliderWidget(panelX + 20, panelY + 208, 380, 20', 'new SliderWidget(panelX + 20, panelY + 208, 340, 20')
s = s.replace('new SliderWidget(panelX + 20, panelY + 238, 380, 20', 'new SliderWidget(panelX + 20, panelY + 238, 340, 20')
s = s.replace('new SliderWidget(panelX + 20, panelY + 268, 380, 20', 'new SliderWidget(panelX + 20, panelY + 268, 340, 20')
s = s.replace('new SliderWidget(panelX + 20, panelY + 298, 380, 20', 'new SliderWidget(panelX + 20, panelY + 298, 340, 20')
s = s.replace('new SliderWidget(panelX + 20, panelY + 328, 380, 20', 'new SliderWidget(panelX + 20, panelY + 328, 340, 20')
gui.write_text(s)

# Replace legacy HUD heading and show enabled keybinds above timer rows.
hud = root / "java/com/t1deedyn/tools/hud/TimerHud.java"
s = hud.read_text()
if "import com.t1deedyn.tools.client.ToolsClient;" not in s:
    s = s.replace("import com.t1deedyn.tools.timer.TimerEntry;", "import com.t1deedyn.tools.timer.TimerEntry;\nimport com.t1deedyn.tools.client.ToolsClient;")
s = s.replace("T1DEEDYN  /  TIMERS", "PvE_BoTiK  /  BINDS")
s = s.replace("T1DEEDYN / TIMERS", "PvE_BoTiK / BINDS")
needle = "        for (TimerEntry timer : config.timers) {"
if "Автосбор ягод" not in s:
    bind_rows = """        if (config.autoClickerEnabled && lineCount < max) {
            LINES[lineCount] = "Auto Clicker [" + ToolsClient.getClickerKeyName() + "]";
            COLORS[lineCount++] = 0xFFBFA2FF;
        }
        if (config.autoBerryEnabled && lineCount < max) {
            LINES[lineCount] = "Автосбор ягод [" + ToolsClient.getBerryKeyName() + "]";
            COLORS[lineCount++] = 0xFF7DE6A1;
        }
        if (config.hudEnabled && lineCount < max) {
            LINES[lineCount] = "HUD [" + ToolsClient.getHudKeyName() + "]";
            COLORS[lineCount++] = 0xFF9CCBFF;
        }
"""
    s = s.replace(needle, bind_rows + needle)
hud.write_text(s)

meta = root / "resources/fabric.mod.json"
data = json.loads(meta.read_text())
data["name"] = "PvE_BoTiK"
data["description"] = "Client-side utility mod with berry collection, timers and a configurable HUD."
data["authors"] = ["PvE_BoTiK"]
meta.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n")

for lang_name in ("ru_ru.json", "en_us.json"):
    path = root / "resources/assets/t1deedyntools/lang" / lang_name
    if not path.exists():
        continue
    data = json.loads(path.read_text())
    for key, value in list(data.items()):
        if isinstance(value, str):
            data[key] = value.replace("T1deedyn", "PvE_BoTiK").replace("T1DEEDYN", "PvE_BoTiK")
    data["category.t1deedyntools"] = "PvE_BoTiK"
    data["key.t1deedyntools.open_menu"] = "Открыть меню PvE_BoTiK" if lang_name == "ru_ru.json" else "Open PvE_BoTiK menu"
    if lang_name == "ru_ru.json":
        data["key.t1deedyntools.toggle_berry"] = "Переключить автосбор ягод"
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n")
