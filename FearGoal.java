package dev.talkmobs.ai;

import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.util.EnumSet;

/** Моб убегает от того, кто его напугал. */
public class FearGoal extends Goal {
    private final MobEntity mob;
    private PlayerEntity source;
    private int recalc;

    public FearGoal(MobEntity mob) {
        this.mob = mob;
        setControls(EnumSet.of(Control.MOVE, Control.LOOK));
    }

    @Override
    public boolean canStart() {
        if (!FearManager.isScared(mob)) return false;
        source = FearManager.scaredOf(mob);
        return source != null && source.isAlive();
    }

    @Override
    public boolean shouldContinue() {
        return FearManager.isScared(mob) && source != null && source.isAlive();
    }

    @Override
    public void start() {
        recalc = 0;
        mob.setTarget(null);
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
    }

    @Override
    public void tick() {
        if (--recalc > 0) return;
        recalc = 8;
        Vec3d away = mob.getPos().subtract(source.getPos());
        if (away.lengthSquared() < 0.01) away = new Vec3d(1, 0, 0);
        away = away.normalize().multiply(14.0);
        double jx = (mob.getRandom().nextDouble() - 0.5) * 8.0;
        double jz = (mob.getRandom().nextDouble() - 0.5) * 8.0;
        mob.getNavigation().startMovingTo(mob.getX() + away.x + jx, mob.getY(), mob.getZ() + away.z + jz, 1.4);
    }
}
