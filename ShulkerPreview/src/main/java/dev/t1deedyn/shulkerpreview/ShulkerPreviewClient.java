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
    private static final float PANEL_SCALE = 0.90f;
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
        int renderedWidth = (int) Math.ceil(PANEL_WIDTH * PANEL_SCALE);
        int renderedHeight = (int) Math.ceil(panelHeight * PANEL_SCALE);
        DefaultedList<ItemStack> contents = DefaultedList.ofSize(27, ItemStack.EMPTY);
        container.copyTo(contents);

        int screenWidth = client.getWindow().getScaledWidth();
        int screenHeight = client.getWindow().getScaledHeight();
        int x = mouseX + 16;
        int y = mouseY + 10;
        if (x + renderedWidth > screenWidth - 4) x = mouseX - renderedWidth - 12;
        if (y + renderedHeight > screenHeight - 4) y = mouseY - renderedHeight - 10;

        int maxX = Math.max(4, screenWidth - renderedWidth - 4);
        int maxY = Math.max(4, screenHeight - renderedHeight - 4);
        x = Math.max(4, Math.min(x, maxX));
        y = Math.max(4, Math.min(y, maxY));

        // Render on a dedicated high Z plane. The 0.90 scale makes the overlay
        // more compact without changing the 16px item rendering or slot layout.
        context.getMatrices().push();
        try {
            context.getMatrices().translate(x, y, 1000.0);
            context.getMatrices().scale(PANEL_SCALE, PANEL_SCALE, 1.0f);

            drawPanel(context, 0, 0, PANEL_WIDTH, panelHeight);
            context.drawText(client.textRenderer, Text.literal("СОДЕРЖИМОЕ ШАЛКЕРА")
                    .styled(style -> style.withColor(0xE9E2FF).withBold(true)),
                    10, 7, 0xFFFFFF, false);
            context.fill(10, 21, PANEL_WIDTH - 10, 22, 0xFF7658D6);
            // A small accent glint gives the header a little more depth.
            context.fill(10, 21, 34, 22, 0xFFC5B3FF);

            for (int index = 0; index < 27; index++) {
                int column = index % 9;
                int row = index / 9;
                int itemX = 10 + column * 18;
                int itemY = 28 + row * 18;
                drawRoundedRect(context, itemX, itemY, 16, 16, 3, 0xFF29233A);
                ItemStack item = contents.get(index);
                if (!item.isEmpty()) {
                    context.drawItem(item, itemX, itemY);
                    context.drawItemInSlot(client.textRenderer, item, itemX, itemY);
                }
            }

            if (auctionPrice != null) {
                context.fill(10, 100, PANEL_WIDTH - 10, 101, 0xFF594879);
                context.drawText(client.textRenderer, Text.literal("ЦЕНА ЛОТА")
                        .styled(style -> style.withColor(0xBBA9E8).withBold(true)),
                        10, 105, 0xFFFFFFFF, false);
                String visiblePrice = client.textRenderer.trimToWidth(auctionPrice, PANEL_WIDTH - 20);
                context.drawText(client.textRenderer, Text.literal(visiblePrice)
                        .styled(style -> style.withColor(0x72E6A0).withBold(true)),
                        10, 116, 0xFFFFFFFF, false);
            }
        } finally {
            context.getMatrices().pop();
        }
    }

    private static void drawPanel(DrawContext context, int x, int y, int width, int height) {
        // Layered opaque rounded silhouette: soft shadow, violet rim, dark body.
        drawRoundedRect(context, x + 2, y + 3, width, height, 8, 0x66000000);
        drawRoundedRect(context, x, y, width, height, 8, 0xFF8D6CE8);
        drawRoundedRect(context, x + 1, y + 1, width - 2, height - 2, 7, 0xFF0F0D18);
        drawRoundedRect(context, x + 3, y + 3, width - 6, height - 6, 5, 0xFF14101F);
        // Restrained top highlight, clipped to the rounded silhouette.
        drawRoundedRect(context, x + 7, y + 3, width - 14, 2, 1, 0xFF493965);
    }

    private static void drawRoundedRect(DrawContext context, int x, int y, int width, int height,
                                        int radius, int color) {
        int safeRadius = Math.max(0, Math.min(radius, Math.min(width, height) / 2));
        for (int row = 0; row < height; row++) {
            int inset = 0;
            if (row < safeRadius) {
                int dy = safeRadius - row;
                inset = safeRadius - (int) Math.floor(Math.sqrt(
                        safeRadius * safeRadius - dy * dy));
            } else if (row >= height - safeRadius) {
                int dy = row - (height - safeRadius - 1);
                inset = safeRadius - (int) Math.floor(Math.sqrt(
                        safeRadius * safeRadius - dy * dy));
            }
            context.fill(x + inset, y + row, x + width - inset, y + row + 1, color);
        }
    }
}
