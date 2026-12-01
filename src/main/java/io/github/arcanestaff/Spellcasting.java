package io.github.arcanestaff;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class Spellcasting {
    public static final double LIGHTNING_RANGE = 48.0;

    private Spellcasting() {}

    public static boolean canUse(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && player.getMainHandItem().is(ArcaneStaff.STAFF);
    }

    public static boolean select(ServerPlayer player, SpellMode mode) {
        if (!canUse(player)) return false;
        player.getMainHandItem().set(ArcaneStaff.MODE, mode);
        player.sendOverlayMessage(Component.translatable("message.arcane_staff.selected",
                mode.label().copy().withColor(mode.accent() & 0xFFFFFF)));
        return true;
    }

    public static boolean cast(ServerPlayer player, boolean summonTrigger) {
        if (!canUse(player) || player.isUsingItem()) return false;
        ItemStack staff = player.getMainHandItem();
        SpellMode mode = staff.get(ArcaneStaff.MODE);
        if (mode == null || mode.usesSummonKey() != summonTrigger || player.getCooldowns().isOnCooldown(staff)) {
            return false;
        }
        ServerLevel level = player.level();
        boolean cast = switch (mode) {
            case LIGHTNING -> lightning(level, player);
            case FIRE -> fireball(level, player);
            case CLONES -> Clones.summon(player);
        };
        if (cast) {
            player.getCooldowns().addCooldown(staff, mode.cooldownTicks());
            player.swing(InteractionHand.MAIN_HAND, staff.getAttackAnimation(), true);
        }
        return cast;
    }

    private static boolean lightning(ServerLevel level, ServerPlayer player) {
        Vec3 start = player.getEyePosition();
        Vec3 aim = player.getLookAngle().scale(LIGHTNING_RANGE);
        BlockHitResult block = level.clip(new ClipContext(start, start.add(aim),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 end = block.getLocation();
        EntityHitResult living = ProjectileUtil.getEntityHitResult(player, start, end,
                player.getBoundingBox().expandTowards(end.subtract(start)).inflate(1.0),
                entity -> entity instanceof LivingEntity target && target.isAlive()
                        && target.isPickable() && !target.isSpectator(), start.distanceToSqr(end));
        if (living == null && block.getType() == HitResult.Type.MISS) {
            message(player, "no_target");
            return false;
        }
        Vec3 strike = living != null ? living.getEntity().position() : end;
        if (!level.hasChunkAt(BlockPos.containing(strike)) || !level.getWorldBorder().isWithinBounds(strike)) return false;
        LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
        if (bolt == null) return false;
        bolt.setPos(strike);
        bolt.setCause(player);
        return level.addFreshEntity(bolt);
    }

    private static boolean fireball(ServerLevel level, ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 direction = player.getLookAngle();
        LargeFireball fireball = new LargeFireball(level, player, direction, 1);
        // Start at the eyes, not across an adjacent wall; subsequent collision is vanilla.
        fireball.setPos(eye);
        fireball.setDeltaMovement(direction.scale(0.8));
        if (!level.addFreshEntity(fireball)) return false;
        level.playSound(null, player.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.75f, 1.1f);
        return true;
    }

    static void message(ServerPlayer player, String key) {
        player.sendOverlayMessage(Component.translatable("message.arcane_staff." + key));
    }
}
