package com.t1deedyn.tools.client;

import com.t1deedyn.tools.config.ConfigManager;
import com.t1deedyn.tools.gui.MainScreen;
import com.t1deedyn.tools.gui.ProfileEditorScreen;
import com.t1deedyn.tools.gui.HudPositionScreen;
import com.t1deedyn.tools.gui.TimerEditorScreen;
import com.t1deedyn.tools.hud.TimerHud;
import com.t1deedyn.tools.modules.AutoClicker;
import com.t1deedyn.tools.timer.TimerManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public final class ToolsClient implements ClientModInitializer {
    private static KeyBinding openMenuKey;
    private static KeyBinding toggleClickerKey;
    private static KeyBinding toggleHudKey;
    private static long lastMenuToggleNanos = Long.MIN_VALUE;
    private static boolean capturingModKeybind;
    private static boolean wasPhysicalXDown;

    @Override
    public void onInitializeClient() {
        ConfigManager.load();
        TimerManager.initialize();
        TimerHud.register();
        openMenuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.t1deedyntools.open_menu",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_X,
                KeyBinding.MISC_CATEGORY
        ));

        toggleClickerKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.t1deedyntools.toggle_clicker", InputUtil.Type.KEYSYM, ConfigManager.CONFIG.autoClickerToggleKeyCode, KeyBinding.MISC_CATEGORY));
        toggleHudKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.t1deedyntools.toggle_hud", InputUtil.Type.KEYSYM, ConfigManager.CONFIG.hudToggleKeyCode, KeyBinding.MISC_CATEGORY));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // Some launchers do not reliably enqueue KeyBinding presses. Keep the
            // registered binding, and add an edge-triggered physical X fallback.
            boolean physicalXDown = client.getWindow().isFocused()
                    && GLFW.glfwGetKey(client.getWindow().getHandle(), GLFW.GLFW_KEY_X) == GLFW.GLFW_PRESS;
            if (!capturingModKeybind && physicalXDown && !wasPhysicalXDown) {
                handleMenuToggle(client);
            }
            wasPhysicalXDown = physicalXDown;

            if (!capturingModKeybind) {
                while (openMenuKey.wasPressed()) {
                    handleMenuToggle(client);
                }
            } else {
                while (openMenuKey.wasPressed()) { }
            }

            if (capturingModKeybind) {
                clearPendingTogglePresses();
            } else {
                while (toggleClickerKey.wasPressed()) {
                    ConfigManager.CONFIG.autoClickerEnabled = !ConfigManager.CONFIG.autoClickerEnabled;
                    ConfigManager.save();
                }
                while (toggleHudKey.wasPressed()) {
                    ConfigManager.CONFIG.hudEnabled = !ConfigManager.CONFIG.hudEnabled;
                    ConfigManager.save();
                }
            }
            TimerHud.tick();
            AutoClicker.tick(client);
            TimerManager.tick(client);
        });
    }

    public static void setKeyCaptureActive(boolean active) {
        capturingModKeybind = active;
        if (!active) clearPendingTogglePresses();
    }

    public static void clearPendingTogglePresses() {
        if (openMenuKey != null) while (openMenuKey.wasPressed()) { }
        if (toggleClickerKey != null) while (toggleClickerKey.wasPressed()) { }
        if (toggleHudKey != null) while (toggleHudKey.wasPressed()) { }
    }

    /** Handles X from both the global key binding and our screens. */
    public static void handleMenuToggle(MinecraftClient client) {
        if (client == null) return;
        long now = System.nanoTime();
        if (lastMenuToggleNanos != Long.MIN_VALUE && now - lastMenuToggleNanos < 150_000_000L) return;
        lastMenuToggleNanos = now;
        if (client.currentScreen instanceof MainScreen || client.currentScreen instanceof TimerEditorScreen
                || client.currentScreen instanceof ProfileEditorScreen || client.currentScreen instanceof HudPositionScreen) {
            capturingModKeybind = false;
            clearPendingTogglePresses();
            client.setScreen(null);
        } else if (client.currentScreen == null) {
            client.setScreen(new MainScreen());
        }
    }

    public static void rebindClicker(int keyCode, int scanCode) {
        if (toggleClickerKey == null || keyCode <= 0 || keyCode == GLFW.GLFW_KEY_X || keyCode == GLFW.GLFW_KEY_ESCAPE) return;
        int oldClickerKey = ConfigManager.CONFIG.autoClickerToggleKeyCode;
        if (keyCode == ConfigManager.CONFIG.hudToggleKeyCode) {
            ConfigManager.CONFIG.hudToggleKeyCode = oldClickerKey;
            if (toggleHudKey != null) toggleHudKey.setBoundKey(InputUtil.fromKeyCode(oldClickerKey, 0));
        }
        toggleClickerKey.setBoundKey(InputUtil.fromKeyCode(keyCode, scanCode));
        KeyBinding.updateKeysByCode();
        ConfigManager.CONFIG.autoClickerToggleKeyCode = keyCode;
        ConfigManager.save();
    }

    public static void rebindHud(int keyCode, int scanCode) {
        if (toggleHudKey == null || keyCode <= 0 || keyCode == GLFW.GLFW_KEY_X || keyCode == GLFW.GLFW_KEY_ESCAPE) return;
        int oldHudKey = ConfigManager.CONFIG.hudToggleKeyCode;
        if (keyCode == ConfigManager.CONFIG.autoClickerToggleKeyCode) {
            ConfigManager.CONFIG.autoClickerToggleKeyCode = oldHudKey;
            if (toggleClickerKey != null) toggleClickerKey.setBoundKey(InputUtil.fromKeyCode(oldHudKey, 0));
        }
        toggleHudKey.setBoundKey(InputUtil.fromKeyCode(keyCode, scanCode));
        KeyBinding.updateKeysByCode();
        ConfigManager.CONFIG.hudToggleKeyCode = keyCode;
        ConfigManager.save();
    }

    public static String getClickerKeyName() {
        return toggleClickerKey == null ? "F8" : toggleClickerKey.getBoundKeyLocalizedText().getString();
    }

    public static String getHudKeyName() {
        return toggleHudKey == null ? "F9" : toggleHudKey.getBoundKeyLocalizedText().getString();
    }
}
