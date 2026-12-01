package io.github.arcanestaff.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.arcanestaff.ArcaneStaff;
import io.github.arcanestaff.SpellMode;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class SpellMenu extends Screen {
    private static final int INK = 0xFF101422;
    private static final int EDGE = 0xFF6C598D;
    private static final int MUTED = 0xFFB8AFCA;
    private static final int TEXT = 0xFFF6EFF9;
    private static final Identifier WAND_ICON = ArcaneStaff.id("textures/item/staff.png");
    private final SpellMode selected;
    private int left, top, panelWidth, panelHeight, footerY;

    public SpellMenu(SpellMode selected) {
        super(Component.translatable("screen.arcane_staff.title"));
        this.selected = selected;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(310, width - 12);
        int row = height < 204 ? 27 : 33;
        int gap = 5;
        panelHeight = 76 + 3 * row + 2 * gap;
        left = (width - panelWidth) / 2;
        top = Math.max(2, (height - panelHeight) / 2);
        for (SpellMode mode : SpellMode.values()) {
            addRenderableWidget(new SpellOption(mode, left + 11, top + 51 + (row + gap) * mode.ordinal(), panelWidth - 22, row));
        }
        footerY = top + panelHeight - 17;
    }

    private void choose(SpellMode choice) {
        ArcaneStaffClient.selectMode(minecraft, choice);
        onClose();
    }

    @Override
    public boolean keyPressed(KeyEvent key) {
        SpellMode mode = switch (key.key()) {
            case InputConstants.KEY_1 -> SpellMode.LIGHTNING;
            case InputConstants.KEY_2 -> SpellMode.FIRE;
            case InputConstants.KEY_3 -> SpellMode.CLONES;
            default -> null;
        };
        if (mode == null) return super.keyPressed(key);
        AbstractButton.playButtonClickSound(minecraft.getSoundManager());
        choose(mode);
        return true;
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void extractBackground(GuiGraphicsExtractor gui, int x, int y, float ticks) {
        gui.fillGradient(0, 0, width, height, 0xAD191324, 0xCE080A14);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gui, int x, int y, float ticks) {
        int right = left + panelWidth;
        int bottom = top + panelHeight;
        gui.fill(left + 4, top + 5, right + 4, bottom + 5, 0x9005050A);
        gui.fill(left, top, right, bottom, EDGE);
        gui.fill(left + 1, top + 1, right - 1, bottom - 1, INK);
        gui.fillGradient(left + 1, top + 1, right - 1, top + 46, 0xFF2C2141, INK);
        gui.fill(left + 11, top + 45, right - 11, top + 46, 0xFF514463);
        gui.fill(left + 11, top + 45, left + 42, top + 46, 0xFFC098F5);
        gui.blit(RenderPipelines.GUI_TEXTURED, WAND_ICON, left + 11, top + 9, 0, 0, 32, 32, 32, 32);
        gui.text(font, Component.translatable("screen.arcane_staff.kicker"), left + 49, top + 10, 0xFFD7B4FF, false);
        gui.text(font, title, left + 49, top + 24, TEXT, true);
        fitted(gui, Component.translatable("screen.arcane_staff.keys"), left + 12, footerY, panelWidth - 24, MUTED);
        super.extractRenderState(gui, x, y, ticks);
    }

    private void fitted(GuiGraphicsExtractor gui, Component line, int x, int y, int available, int color) {
        if (available > 0) gui.text(font, font.substrByWidth(line, available).getString(), x, y, color, false);
    }

    private final class SpellOption extends AbstractButton {
        private final SpellMode mode;
        private final Identifier icon;

        private SpellOption(SpellMode mode, int x, int y, int width, int height) {
            super(x, y, width, height, mode.label());
            this.mode = mode;
            this.icon = ArcaneStaff.id("textures/gui/" + mode.getSerializedName() + ".png");
        }

        @Override public void onPress(InputWithModifiers input) { choose(mode); }
        @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }

        @Override
        protected void extractContents(GuiGraphicsExtractor gui, int mouseX, int mouseY, float ticks) {
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            boolean current = mode == selected;
            boolean focus = isHoveredOrFocused();
            int accent = mode.accent();
            gui.fill(x, y, x + w, y + h, focus || current ? accent : 0xFF38334C);
            gui.fill(x + 1, y + 1, x + w - 1, y + h - 1, focus ? 0xFF352C48 : current ? 0xFF2B233E : 0xFF1D2031);
            gui.fill(x, y + 1, x + 2, y + h - 1, accent);
            gui.blit(RenderPipelines.GUI_TEXTURED, icon, x + 9, y + (h - 16) / 2, 0, 0, 16, 16, 16, 16);
            Component trigger = (mode.usesSummonKey() ? ArcaneStaffClient.summonBinding() : minecraft.options.keyAttack)
                    .getTranslatedKeyMessage();
            String number = Integer.toString(mode.ordinal() + 1);
            int titleY = y + (h - 20) / 2;
            int textX = x + 34;
            fitted(gui, getMessage(), textX, titleY, w - 67, accent);
            int descWidth = w - 67;
            int keyWidth = font.width(trigger);
            if (w >= 254 && keyWidth <= 96 && descWidth - keyWidth >= 136) {
                gui.text(font, trigger, x + w - 29 - keyWidth, y + (h - 8) / 2, MUTED, false);
                descWidth -= keyWidth + 4;
            }
            fitted(gui, mode.description(), textX, titleY + 11, descWidth, TEXT);
            int badgeX = x + w - 21;
            int badgeY = y + (h - 15) / 2;
            gui.fill(badgeX, badgeY, badgeX + 15, badgeY + 15, current ? accent : 0xFF34304A);
            gui.text(font, number, badgeX + (15 - font.width(number)) / 2, badgeY + 4, current ? INK : TEXT, false);
        }
    }
}
