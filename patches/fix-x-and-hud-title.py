from pathlib import Path

base = Path("T1deedynToolsBuild/src/main/java/com/t1deedyn/tools")
client = base / "client/ToolsClient.java"
s = client.read_text()

if "private static boolean wasPhysicalXDown;" not in s:
    anchor = "    private static boolean capturingModKeybind;"
    if anchor not in s:
        raise SystemExit("ToolsClient: cannot find key-capture state")
    s = s.replace(anchor, anchor + "\n    private static boolean wasPhysicalXDown;")

anchor = "        ClientTickEvents.END_CLIENT_TICK.register(client -> {"
fallback = """        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // Pojav/mobile launchers can miss KeyBinding.wasPressed for some keyboards.
            // Poll X as a physical key edge as a fallback; debounce merges both paths.
            boolean physicalXDown = client.isWindowFocused()
                    && GLFW.glfwGetKey(client.getWindow().getHandle(), GLFW.GLFW_KEY_X) == GLFW.GLFW_PRESS;
            if (!capturingModKeybind && physicalXDown && !wasPhysicalXDown) {
                handleMenuToggle(client);
            }
            wasPhysicalXDown = physicalXDown;
"""
if "boolean physicalXDown = client.isWindowFocused()" not in s:
    if anchor not in s:
        raise SystemExit("ToolsClient: cannot find END_CLIENT_TICK registration")
    s = s.replace(anchor, fallback)

# Clear pending X presses too when a GUI is capturing a rebind.
anchor = "    public static void clearPendingTogglePresses() {"
if anchor in s and "openMenuKey.wasPressed()" not in s[s.index(anchor):s.index(anchor)+500]:
    s = s.replace(anchor, anchor + "\n        if (openMenuKey != null) while (openMenuKey.wasPressed()) { }")

# A longer debounce prevents one physical press from opening and immediately closing the screen.
s = s.replace("now - lastMenuToggleNanos < 50_000_000L", "now - lastMenuToggleNanos < 180_000_000L")
client.write_text(s)

hud = base / "hud/TimerHud.java"
s = hud.read_text()
for old in ("PvE_BoTiK  /  BINDS", "PvE_BoTiK / BINDS", "T1DEEDYN  /  TIMERS", "T1DEEDYN / TIMERS", "T1deedyn / Time", "PvE_BoTiK / Time"):
    s = s.replace(old, "ХУЙНЮШКИ")
hud.write_text(s)

preview = base / "gui/HudPositionScreen.java"
s = preview.read_text()
for old in ("PvE_BoTiK / BINDS", "T1DEEDYN / TIMERS", "PvE_BoTiK / Time"):
    s = s.replace(old, "ХУЙНЮШКИ")
preview.write_text(s)

print("Patched X fallback/debounce and HUD title.")
