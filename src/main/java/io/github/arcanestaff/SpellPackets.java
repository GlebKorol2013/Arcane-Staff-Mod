package io.github.arcanestaff;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public final class SpellPackets {
    private SpellPackets() {}

    public record Select(SpellMode mode) implements CustomPacketPayload {
        public static final Type<Select> TYPE = new Type<>(ArcaneStaff.id("select_mode"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Select> CODEC =
                StreamCodec.composite(SpellMode.STREAM_CODEC, Select::mode, Select::new);
        @Override public Type<Select> type() { return TYPE; }
    }

    // Only the trigger travels over the network. The server decides the mode, origin and target.
    public record Cast(boolean summon) implements CustomPacketPayload {
        public static final Type<Cast> TYPE = new Type<>(ArcaneStaff.id("cast"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Cast> CODEC =
                StreamCodec.composite(ByteBufCodecs.BOOL, Cast::summon, Cast::new);
        @Override public Type<Cast> type() { return TYPE; }
    }
}
