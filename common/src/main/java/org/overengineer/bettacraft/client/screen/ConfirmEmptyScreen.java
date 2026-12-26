package org.overengineer.bettacraft.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.overengineer.bettacraft.platform.network.PacketDistributor;
import org.overengineer.bettacraft.network.EmptyConfirmPayload;

/**
 * M22.1: asks before the animals of a bucket or a bag go into the world ({@code ContainerRules}): the container and what
 * happens, two buttons "Cancel" (focused, also Escape) and "Empty". Only "Empty" tells the server to let them go.
 * M79.6: the same question before a take-out of the tank menu scoops the last water of the tank ({@link #lastWater}):
 * "Cancel" and "Take it out", back to the menu either way.
 */
public final class ConfirmEmptyScreen extends Screen {
    /** M67.5: the box is as high as the wrapped text needs (a long bucket name pushed the text under the buttons). */
    private static final int W = 240, TEXT_TOP = 32, LINE = 10, BUTTONS = 34;
    private final ItemStack stack;
    private final Component text, confirmLabel;
    private final Runnable onConfirm;
    @org.jetbrains.annotations.Nullable
    private final Screen parent;
    /** The last screen opened (smoke tests press its buttons). */
    public static ConfirmEmptyScreen last;
    private Button cancel, empty;

    public ConfirmEmptyScreen(InteractionHand hand, ItemStack stack) {
        this(null, stack, Component.translatable("gui.bettacraft.confirm_empty.title"),
                Component.translatable("gui.bettacraft.confirm_empty.text", stack.getHoverName()),
                Component.translatable("gui.bettacraft.confirm_empty.empty"), () -> PacketDistributor.sendToServer(new EmptyConfirmPayload(hand)));
    }

    /** M79.6: a question with its own texts; {@code parent} (may be null) comes back after either button. */
    public ConfirmEmptyScreen(@org.jetbrains.annotations.Nullable Screen parent, ItemStack icon, Component title, Component text,
                              Component confirmLabel, Runnable onConfirm) {
        super(title);
        this.parent = parent;
        this.stack = icon;
        this.text = text;
        this.confirmLabel = confirmLabel;
        this.onConfirm = onConfirm;
        last = this;
    }

    /**
     * M79.6: the server refused a take-out of the tank menu because it would scoop the last water while other animals stay
     * ({@code tank.LastWater}): asks over the menu; "Take it out" sends the action again, confirmed.
     */
    public static void lastWater(org.overengineer.bettacraft.network.LastWaterPayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        Screen parent = mc.gui.screen();
        if (parent instanceof ConfirmEmptyScreen) return; // already asking
        org.overengineer.bettacraft.network.TankActionPayload a = p.action();
        mc.gui.setScreen(new ConfirmEmptyScreen(parent, new ItemStack(net.minecraft.world.item.Items.BUCKET),
                Component.translatable("gui.bettacraft.last_water.title"), p.text(), Component.translatable("gui.bettacraft.last_water.confirm"),
                () -> PacketDistributor.sendToServer(new org.overengineer.bettacraft.network.TankActionPayload(a.containerId(),
                        a.action() | org.overengineer.bettacraft.tank.menu.TankActions.CONFIRMED, a.value(), a.text(), a.target()))));
    }

    /** Opens the screen (client thread), unless another screen is open. */
    public static void open(InteractionHand hand, ItemStack stack) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            if (mc.gui.screen() == null) mc.gui.setScreen(new ConfirmEmptyScreen(hand, stack));
        });
    }

    private Component text() {
        return text;
    }

    /** Height of the box: title, every wrapped line of the text, the buttons. */
    int boxHeight() {
        return TEXT_TOP + font.split(text(), W - 20).size() * LINE + 4 + BUTTONS;
    }

    /** Smoke test: the last line of the text ends above the buttons. */
    public boolean textAboveButtons() {
        return TEXT_TOP + font.split(text(), W - 20).size() * LINE <= boxHeight() - 28;
    }

    @Override
    protected void init() {
        int H = boxHeight();
        int left = (width - W) / 2, top = (height - H) / 2;
        cancel = addRenderableWidget(Button.builder(Component.translatable("gui.bettacraft.confirm_empty.cancel"), b -> onClose())
                .bounds(left + 12, top + H - 28, 94, 20).build());
        empty = addRenderableWidget(Button.builder(confirmLabel, b -> confirm())
                .bounds(left + W - 106, top + H - 28, 94, 20).build());
        setInitialFocus(cancel);
    }

    /** "Empty": the server lets the animals go (and checks everything again). */
    public void confirm() {
        onClose();
        onConfirm.run();
    }

    @Override
    public void onClose() {
        if (minecraft != null) minecraft.gui.setScreen(parent);
        else super.onClose();
    }

    public void cancel() {
        onClose();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        int H = boxHeight();
        int left = (width - W) / 2, top = (height - H) / 2;
        GuiSkin.fill(g, left, top, left + W, top + H, 0xE0101820);
        g.outline(left, top, W, H, 0xFF6A8CA8);
        g.item(stack, left + 10, top + 9);
        g.text(font, title, left + 32, top + 13, org.overengineer.bettacraft.client.ClientCompat.textColor(0xFFFFFF));
        int y = top + TEXT_TOP;
        for (var line : font.split(text(), W - 20)) {
            g.text(font, line, left + 10, y, org.overengineer.bettacraft.client.ClientCompat.textColor(0xC8D2DC));
            y += LINE;
        }
        // the buttons over the box
        cancel.extractRenderState(g, mouseX, mouseY, partialTick);
        empty.extractRenderState(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
