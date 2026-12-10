package dev.t1deedyn.shulkerpreview;

import dev.t1deedyn.shulkerpreview.mixin.HandledScreenAccessor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import net.minecraft.util.collection.DefaultedList;

import java.util.Locale;

import org.lwjgl.glfw.GLFW;

// Client-only preview renderer for shulker inventory and auction listings in 1.21.0; configurable keybinding.
public final class ShulkerPreviewClient implements ClientModInitializer {
    private static boolean enabled = true;
    private static final int PANEL_WIDTH = 184;
    private static final int PANEL_HEIGHT = 101;
    private static final int PANEL_HEIGHT_WITH_PRICE = 126;
    private static KeyBinding toggleKey;

    @Override
    public void onInitializeClient() {
        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.shulkerpreview.toggle",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_J,
                "key.category.shulkerpreview.main"
        ));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggleKey.wasPressed()) {
                toggle();
            }
        });
    }

    public static void toggle() {
        enabled = !enabled;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null) {
            Text status = Text.literal("[ShulkerPreview] ")
                    .styled(style -> style.withColor(0x9B78FF))
                    .append(Text.literal(enabled ? "Включён" : "Выключен")
                            .styled(style -> style.withColor(enabled ? 0x55DD88 : 0xFF7777)));
            client.player.sendMessage(status, false);
        }
    }

    public static boolean shouldSuppressVanillaTooltip(ItemStack stack) {
        if (!enabled || stack == null || stack.isEmpty()) return false;
        if (!(stack.getItem() instanceof BlockItem blockItem)
                || !(blockItem.getBlock() instanceof ShulkerBoxBlock)) return false;
        return stack.get(DataComponentTypes.CONTAINER) != null;
    }

    private static String findAuctionPrice(ItemStack stack) {
        LoreComponent lore = stack.get(DataComponentTypes.LORE);
        if (lore == null) return null;

        for (Text line : lore.lines()) {
            String value = line.getString().trim();
            if (value.isEmpty()) continue;

            String normalized = value.toLowerCase(Locale.ROOT);
            boolean priceLine = normalized.contains("цена")
                    || normalized.contains("стоимость")
                    || normalized.contains("price")
                    || normalized.contains("монет")
                    || normalized.contains("coin")
                    || value.contains("$")
                    || value.contains("⛃");
            if (priceLine) return value;
        }
        return null;
    }

    public static void renderPreview(MinecraftClient client, HandledScreen<?> screen,
                                     DrawContext context, int mouseX, int mouseY) {
        if (!enabled || client.player == null) return;
        Slot slot = ((HandledScreenAccessor) screen).shulkerpreview$getFocusedSlot();
        if (slot == null || !slot.hasStack()) return;
        ItemStack hovered = slot.getStack();
        if (!shouldSuppressVanillaTooltip(hovered)) return;

        ContainerComponent container = hovered.get(DataComponentTypes.CONTAINER);
        if (container == null) return;

        String auctionPrice = findAuctionPrice(hovered);
        int panelHeight = auctionPrice == null ? PANEL_HEIGHT : PANEL_HEIGHT_WITH_PRICE;
        DefaultedList<ItemStack> contents = DefaultedList.ofSize(27, ItemStack.EMPTY);
        container.copyTo(contents);

        int screenWidth = client.getWindow().getScaledWidth();
        int screenHeight = client.getWindow().getScaledHeight();
        int x = mouseX + 18;
        int y = mouseY + 12;
        if (x + PANEL_WIDTH > screenWidth - 4) x = mouseX - PANEL_WIDTH - 14;
        if (y + panelHeight > screenHeight - 4) y = mouseY - panelHeight - 12;

        // Clamp against the actual viewport. The panel stays fully visible even
        // when the cursor is close to any screen edge.
        int maxX = Math.max(4, screenWidth - PANEL_WIDTH - 4);
        int maxY = Math.max(4, screenHeight - panelHeight - 4);
        x = Math.max(4, Math.min(x, maxX));
        y = Math.max(4, Math.min(y, maxY));

        // HandledScreen draws slots, item stacks, stack counts and vanilla
        // tooltips before its render() method returns. Use a dedicated high Z
        // plane so none of those earlier GUI elements can cover the preview.
        context.getMatrices().push();
        try {
            context.getMatrices().translate(0.0, 0.0, 1000.0);

            // Opaque panel and border are drawn first on the elevated plane.
            drawPanel(context, x, y, PANEL_WIDTH, panelHeight);
            context.drawText(client.textRenderer, Text.literal("СОДЕРЖИМОЕ ШАЛКЕРА")
                    .styled(style -> style.withColor(0xE9E2FF).withBold(true)),
                    x + 9, y + 7, 0xFFFFFF, false);
            context.fill(x + 8, y + 20, x + PANEL_WIDTH - 8, y + 21, 0xFF7658D6);

            // Draw item backgrounds, icons and stack counts after the panel.
            for (int index = 0; index < 27; index++) {
                int column = index % 9;
                int row = index / 9;
                int itemX = x + 9 + column * 18;
                int itemY = y + 27 + row * 18;
                context.fill(itemX, itemY, itemX + 17, itemY + 17, 0xFF29233A);
                ItemStack item = contents.get(index);
                if (!item.isEmpty()) {
                    context.drawItem(item, itemX, itemY);
                    context.drawItemInSlot(client.textRenderer, item, itemX, itemY);
                }
            }

            if (auctionPrice != null) {
                context.fill(x + 8, y + 98, x + PANEL_WIDTH - 8, y + 99, 0xFF594879);
                context.drawText(client.textRenderer, Text.literal("ЦЕНА ЛОТА")
                        .styled(style -> style.withColor(0xBBA9E8).withBold(true)),
                        x + 9, y + 103, 0xFFFFFFFF, false);
                String visiblePrice = client.textRenderer.trimToWidth(auctionPrice, PANEL_WIDTH - 18);
                context.drawText(client.textRenderer, Text.literal(visiblePrice)
                        .styled(style -> style.withColor(0x72E6A0).withBold(true)),
                        x + 9, y + 114, 0xFFFFFFFF, false);
            }
        } finally {
            context.getMatrices().pop();
        }
    }

    private static void drawPanel(DrawContext context, int x, int y, int width, int height) {
        // Fully opaque layers prevent inventory items behind the preview from showing through.
        context.fill(x - 1, y - 1, x + width + 1, y + height + 1, 0xFF8D6CE8);
        context.fill(x, y, x + width, y + height, 0xFF0F0D18);
        context.fill(x + 1, y + 1, x + width - 1, y + 2, 0xFFB39AFF);
        context.fill(x + 2, y + 2, x + width - 2, y + 3, 0xFF4B3B6C);
    }
}
