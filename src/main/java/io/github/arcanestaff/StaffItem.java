package io.github.arcanestaff;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

public final class StaffItem extends Item {
    public StaffItem(Properties properties) { super(properties); }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> lines, TooltipFlag flags) {
        SpellMode mode = stack.get(ArcaneStaff.MODE);
        Component current = mode == null
                ? Component.translatable("tooltip.arcane_staff.unbound")
                : mode.label().copy().withColor(mode.accent() & 0xFFFFFF);
        lines.accept(Component.translatable("tooltip.arcane_staff.mode", current).withStyle(ChatFormatting.GRAY));
        lines.accept(Component.translatable("tooltip.arcane_staff.open", Component.keybind("key.arcane_staff.menu"))
                .withStyle(ChatFormatting.DARK_GRAY));
        if (mode != null) {
            String binding = mode.usesSummonKey() ? "key.arcane_staff.summon" : "key.attack";
            lines.accept(Component.translatable("tooltip.arcane_staff.cast", Component.keybind(binding))
                    .withStyle(ChatFormatting.GRAY));
        }
    }
}
