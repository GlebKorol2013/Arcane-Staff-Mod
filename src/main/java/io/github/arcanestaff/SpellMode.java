package io.github.arcanestaff;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

public enum SpellMode implements StringRepresentable {
    LIGHTNING("lightning", 50, 0xFF83E9FF),
    FIRE("fire", 20, 0xFFFFAF72),
    CLONES("clones", 120, 0xFFD7B4FF);

    private static final SpellMode[] VALUES = values();
    public static final Codec<SpellMode> CODEC = StringRepresentable.fromEnum(SpellMode::values);
    public static final StreamCodec<ByteBuf, SpellMode> STREAM_CODEC = ByteBufCodecs.idMapper(index -> {
        if (index < 0 || index >= VALUES.length) throw new DecoderException("Unknown staff mode: " + index);
        return VALUES[index];
    }, SpellMode::ordinal);

    private final String id;
    private final int cooldownTicks;
    private final int accent;

    SpellMode(String id, int cooldownTicks, int accent) {
        this.id = id;
        this.cooldownTicks = cooldownTicks;
        this.accent = accent;
    }

    @Override
    public String getSerializedName() { return id; }
    public int cooldownTicks() { return cooldownTicks; }
    public int accent() { return accent; }
    public boolean usesSummonKey() { return this == CLONES; }
    public Component label() { return Component.translatable("mode.arcane_staff." + id); }
    public Component description() { return Component.translatable("mode.arcane_staff." + id + ".description"); }
}
