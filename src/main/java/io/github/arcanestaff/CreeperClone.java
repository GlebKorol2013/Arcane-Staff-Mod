package io.github.arcanestaff;

import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public final class CreeperClone extends Creeper implements BoundClone {
    private final CloneBond bond = new CloneBond();
    private LivingEntity fuseTarget;

    public CreeperClone(EntityType<? extends Creeper> type, Level level) { super(type, level); }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new PrimeAtThreat(this));
        goalSelector.addGoal(2, new CloneMoveGoal(this, 1.2, true));
        goalSelector.addGoal(3, new CloneMoveGoal(this, 1.05, false));
    }

    @Override public CloneBond bond() { return bond; }
    LivingEntity getFuseTarget() { return fuseTarget; }
    @Override public boolean canUsePortal(boolean allowPassengers) { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean isPreventingPlayerRest(ServerLevel level, Player player) { return false; }
    @Override protected int getBaseExperienceReward(ServerLevel level) { return 0; }
    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) { return InteractionResult.PASS; }

    @Override
    public void tick() {
        if (level() instanceof ServerLevel server) {
            if (!bond.beforeTick(this, server, Clones.Kind.CREEPER)) return;
            // Check before the vanilla fuse advances: never finish a fuse against a lost target.
            if (fuseTarget == null || fuseTarget != getTarget() || distanceToSqr(fuseTarget) > 49.0
                    || !hasLineOfSight(fuseTarget)) setSwellDir(-1);
        }
        super.tick();
    }

    // Retains the vanilla 3-block trigger, 7-block cancellation radius and vanilla explosion/fuse timer.
    private static final class PrimeAtThreat extends Goal {
        private final CreeperClone mob;

        private PrimeAtThreat(CreeperClone mob) {
            this.mob = mob;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override public boolean canUse() { return visibleWithin(mob.getTarget(), 9.0); }
        @Override public boolean canContinueToUse() {
            return mob.fuseTarget == mob.getTarget() && visibleWithin(mob.fuseTarget, 49.0);
        }
        @Override public void start() {
            mob.getNavigation().stop();
            mob.fuseTarget = mob.getTarget();
            mob.setSwellDir(1);
        }
        @Override public void stop() {
            mob.fuseTarget = null;
            mob.setSwellDir(-1);
        }

        private boolean visibleWithin(LivingEntity target, double squared) {
            return target != null && target.isAlive() && mob.distanceToSqr(target) < squared
                    && mob.getSensing().hasLineOfSight(target);
        }
    }
}
