package dev.mcplayer;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.DoubleConsumer;
import java.util.function.Supplier;

/** Settings screen: the player can be dragged anywhere. */
public final class EditorScreen extends Screen {
    static boolean open;

    private final PlayerView view;
    private final Config config;
    private boolean dragging;
    private double grabX;
    private double grabY;

    EditorScreen(PlayerView view) {
        super(Component.literal("Настройки плеера"));
        this.view = view;
        this.config = view.config;
    }

    @Override
    protected void init() {
        open = true;
        int left = width / 2 - 154;
        int right = width / 2 + 4;
        int y = height - 106;
        addRenderableWidget(new Slider(left, y, "Прозрачность", config.opacity, 0.2, 1,
                v -> config.opacity = (float) v));
        addRenderableWidget(new Slider(right, y, "Фон", config.background, 0, 1,
                v -> config.background = (float) v));
        addRenderableWidget(new Slider(left, y + 24, "Размер", config.scale, 0.5, 2,
                v -> config.scale = (float) v));
        toggle(right, y + 24, () -> "Слова: " + (config.lyrics ? "да" : "нет"), () -> config.lyrics = !config.lyrics);
        toggle(left, y + 48, () -> "Тема: " + (config.light ? "светлая" : "тёмная"), () -> config.light = !config.light);
        toggle(right, y + 48, () -> config.locked ? "Закреплён" : "Закрепить", () -> config.locked = !config.locked);
        addRenderableWidget(Button.builder(Component.literal("Сбросить"), b -> {
            config.resetLook();
            rebuildWidgets();
        }).bounds(left, y + 72, 150, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Готово"), b -> onClose())
                .bounds(right, y + 72, 150, 20).build());
    }

    private void toggle(int x, int y, Supplier<String> label, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label.get()), b -> {
            action.run();
            b.setMessage(Component.literal(label.get()));
        }).bounds(x, y, 150, 20).build());
    }

    private boolean press(double mouseX, double mouseY) {
        float scale = view.scale(width, height);
        double x = (mouseX - view.left(width, height)) / scale;
        double y = (mouseY - view.top(width, height)) / scale;
        if (x < 0 || y < 0 || x >= PlayerView.WIDTH || y >= view.height()) return false;
        String button = view.buttonAt(x, y);
        if (button != null) {
            view.bridge.send(button);
        } else if (!config.locked) {
            dragging = true;
            grabX = x * scale;
            grabY = y * scale;
        }
        return true;
    }

    private void drag(double mouseX, double mouseY) {
        view.moveTo(mouseX - grabX, mouseY - grabY, width, height);
    }

    @Override
    public void removed() {
        open = false;
        dragging = false;
        config.save();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && press(event.x(), event.y())) return true;
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (!dragging) return super.mouseDragged(event, dx, dy);
        drag(event.x(), event.y());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = false;
        return super.mouseReleased(event);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, width, height, 0x55000000);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(font, "Перетащи плеер мышкой", width / 2, height - 120, 0xFFFFFFFF);
        GuiCanvas.drawPlayer(graphics, view);
    }

    private static final class Slider extends AbstractSliderButton {
        private final String label;
        private final double min;
        private final double max;
        private final DoubleConsumer setter;

        Slider(int x, int y, String label, double current, double min, double max, DoubleConsumer setter) {
            super(x, y, 150, 20, Component.empty(), (current - min) / (max - min));
            this.label = label;
            this.min = min;
            this.max = max;
            this.setter = setter;
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.literal(label + ": " + Math.round((min + value * (max - min)) * 100) + "%"));
        }

        @Override
        protected void applyValue() {
            setter.accept(min + value * (max - min));
        }
    }
}
