package io.github.arcanestaff;

import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;

final class CloneMoveGoal extends Goal {
    private final PathfinderMob mob;
    private final double speed;
    private final boolean pursue;
    private int recalc;

    CloneMoveGoal(PathfinderMob mob, double speed, boolean pursue) {
        this.mob = mob;
        this.speed = speed;
        this.pursue = pursue;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    private LivingEntity destination() {
        if (pursue) return mob.getTarget();
        if (mob.level() instanceof ServerLevel level && mob instanceof BoundClone clone) return clone.bond().owner(level);
        return null;
    }

    @Override
    public boolean canUse() {
        LivingEntity target = destination();
        return target != null && target.isAlive() && (pursue || mob.distanceToSqr(target) >= 9.0);
    }

    @Override
    public boolean canContinueToUse() {
        LivingEntity target = destination();
        return target != null && target.isAlive() && (pursue || mob.distanceToSqr(target) > 4.0);
    }

    @Override public void start() { recalc = 0; }
    @Override public void stop() { mob.getNavigation().stop(); }
    @Override public boolean requiresUpdateEveryTick() { return true; }

    @Override
    public void tick() {
        LivingEntity target = destination();
        if (target != null && --recalc <= 0) {
            recalc = 10;
            mob.getLookControl().setLookAt(target, 30, 30);
            mob.getNavigation().moveTo(target, speed);
        }
    }
}
