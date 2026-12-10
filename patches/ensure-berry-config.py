from pathlib import Path

root = Path("T1deedynToolsBuild/src/main/java/com/t1deedyn/tools")
mod = root / "config/ModConfig.java"
s = mod.read_text()
if "autoBerryRadius" not in s:
    fields = """
    // PvE_BoTiK sweet berry collector settings.
    public boolean autoBerryEnabled = false;
    public boolean autoBerryHighlight = true;
    public boolean autoBerryIncludeAge2 = false;
    public double autoBerryRadius = 3.0;
    public int autoBerryScanIntervalTicks = 1;
    public int autoBerryActionDelayMs = 75;
    public int autoBerryMaxActionsPerScan = 1;
    public int autoBerryToggleKeyCode = 296;
    public int autoBerryVerticalRange = 2;
"""
    pos = s.rfind("}")
    if pos < 0:
        raise SystemExit("ModConfig.java has no class closing brace")
    s = s[:pos] + fields + s[pos:]
mod.write_text(s)

cfg = root / "config/ConfigManager.java"
s = cfg.read_text()
anchor = "CONFIG.autoClickerIntervalMs = Math.max(100, Math.min(10000, CONFIG.autoClickerIntervalMs));"
if anchor in s and "CONFIG.autoBerryRadius =" not in s:
    s = s.replace(anchor, anchor + """
            CONFIG.autoBerryRadius = Math.max(1.0, Math.min(5.0, CONFIG.autoBerryRadius));
            CONFIG.autoBerryScanIntervalTicks = Math.max(1, Math.min(20, CONFIG.autoBerryScanIntervalTicks));
            CONFIG.autoBerryActionDelayMs = Math.max(50, Math.min(1000, CONFIG.autoBerryActionDelayMs));
            CONFIG.autoBerryMaxActionsPerScan = Math.max(1, Math.min(4, CONFIG.autoBerryMaxActionsPerScan));
            CONFIG.autoBerryVerticalRange = Math.max(1, Math.min(6, CONFIG.autoBerryVerticalRange));""")
cfg.write_text(s)
