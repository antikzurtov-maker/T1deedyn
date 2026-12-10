package dev.t1deedyn.shulkerpreview;

import dev.t1deedyn.shulkerpreview.mixin.HandledScreenAccessor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import net.minecraft.util.collection.DefaultedList;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public final class ShulkerPreviewClient implements ClientModInitializer {
    private static boolean enabled = true;
    private static final int PANEL_WIDTH = 184;
    private static final int PANEL_HEIGHT = 112;
    private static final Pattern PRICE_HINT = Pattern.compile("(?iu)(цена|стоимость|price|монет|coins|₽|руб|\\$)");

    @Override
    public void onInitializeClient() {
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof HandledScreen<?> handledScreen) {
                ScreenEvents.afterRender(screen).register((renderedScreen, context, mouseX, mouseY, tickDelta) ->
                        renderPreview(client, handledScreen, context, mouseX, mouseY));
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

    private static void renderPreview(MinecraftClient client, HandledScreen<?> screen,
                                      DrawContext context, int mouseX, int mouseY) {
        if (!enabled || client.player == null) return;
        Slot slot = ((HandledScreenAccessor) screen).shulkerpreview$getFocusedSlot();
        if (slot == null || !slot.hasStack()) return;
        ItemStack hovered = slot.getStack();
        if (!hovered.isIn(ItemTags.SHULKER_BOXES)) return;

        ContainerComponent container = hovered.get(DataComponentTypes.CONTAINER);
        if (container == null) return;

        DefaultedList<ItemStack> contents = DefaultedList.ofSize(27, ItemStack.EMPTY);
        container.copyTo(contents);
        List<String> prices = findPriceLines(hovered);

        int x = mouseX + 18;
        int y = mouseY + 12;
        if (x + PANEL_WIDTH > client.getWindow().getScaledWidth() - 4) x = mouseX - PANEL_WIDTH - 14;
        if (y + PANEL_HEIGHT > client.getWindow().getScaledHeight() - 4) y = mouseY - PANEL_HEIGHT - 12;
        x = Math.max(4, x);
        y = Math.max(4, y);
        int height = PANEL_HEIGHT;

        drawPanel(context, x, y, PANEL_WIDTH, height);
        context.drawText(client.textRenderer, Text.literal("СОДЕРЖИМОЕ ШАЛКЕРА")
                .styled(style -> style.withColor(0xE9E2FF).withBold(true)), x + 9, y + 7, 0xFFFFFF, false);
        context.fill(x + 8, y + 20, x + PANEL_WIDTH - 8, y + 21, 0xFF7658D6);

        for (int index = 0; index < 27; index++) {
            int column = index % 9;
            int row = index / 9;
            int itemX = x + 9 + column * 18;
            int itemY = y + 27 + row * 18;
            context.fill(itemX, itemY, itemX + 17, itemY + 17, 0x66332B48);
            ItemStack item = contents.get(index);
            if (!item.isEmpty()) {
                context.drawItem(item, itemX, itemY);
                context.drawStackOverlay(client.textRenderer, item, itemX, itemY);
            }
        }

        if (!prices.isEmpty()) {
            context.fill(x + 8, y + 83, x + PANEL_WIDTH - 8, y + 84, 0x665B4B7C);
            String priceLine = prices.isEmpty() ? "не найдена в описании" : stripPriceLabel(prices.get(0));
            if (client.textRenderer.getWidth(priceLine) > PANEL_WIDTH - 20) {
                priceLine = client.textRenderer.trimToWidth(priceLine, PANEL_WIDTH - 22);
            }
            context.drawText(client.textRenderer, Text.literal("Цена: ").styled(s -> s.withColor(0xB9A7E8))
                    .append(Text.literal(priceLine).styled(s -> s.withColor(prices.isEmpty() ? 0xFF9A76 : 0xFFD66E))),
                    x + 9, y + 91, 0xFFFFFF, false);
        }
    }

    private static void drawPanel(DrawContext context, int x, int y, int width, int height) {
        context.fill(x - 1, y - 1, x + width + 1, y + height + 1, 0xCC8D6CE8);
        context.fill(x, y, x + width, y + height, 0xF20F0D18);
        context.fill(x + 1, y + 1, x + width - 1, y + 2, 0xFFB39AFF);
        context.fill(x + 2, y + 2, x + width - 2, y + 3, 0xFF4B3B6C);
    }

    private static String stripPriceLabel(String line) {\n        return line.replaceFirst("(?iu)^.*?(?:цена|стоимость|price)\\\\s*[:：-]?\\\\s*", "").trim();\n    }\n\n    private static List<String> findPriceLines(ItemStack stack) {
        LoreComponent lore = stack.get(DataComponentTypes.LORE);
        if (lore == null) return List.of();
        List<String> result = new ArrayList<>();
        for (Text line : lore.lines()) {
            String raw = line.getString().replaceAll("\\s+", " ").trim();
            if (!raw.isEmpty() && PRICE_HINT.matcher(raw).find()) result.add(raw);
        }
        return result;
    }
}
