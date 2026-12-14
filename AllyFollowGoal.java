package dev.talkmobs.ai;

import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;

import java.util.EnumSet;

public class AllyFollowGoal extends Goal {
    private final MobEntity mob;
    private PlayerEntity owner;
    private int recalc;

    public AllyFollowGoal(MobEntity mob) {
        this.mob = mob;
        setControls(EnumSet.of(Control.MOVE, Control.LOOK));
    }

    @Override
    public boolean canStart() {
        owner = AllyManager.getOwner(mob);
        if (owner == null || owner.isSpectator() || mob.getTarget() != null) return false;
        return mob.squaredDistanceTo(owner) > 36.0;
    }

    @Override
    public boolean shouldContinue() {
        return owner != null && owner.isAlive() && mob.getTarget() == null
                && mob.squaredDistanceTo(owner) > 9.0;
    }

    @Override
    public void start() { recalc = 0; }

    @Override
    public void stop() { mob.getNavigation().stop(); }

    @Override
    public void tick() {
        mob.getLookControl().lookAt(owner, 10.0F, mob.getMaxLookPitchChange());
        if (--recalc > 0) return;
        recalc = 10;
        if (mob.squaredDistanceTo(owner) > 576.0 && owner.isOnGround()) { // дальше 24 блоков — телепорт
            mob.refreshPositionAndAngles(owner.getX(), owner.getY(), owner.getZ(), mob.getYaw(), mob.getPitch());
            mob.getNavigation().stop();
        } else {
            mob.getNavigation().startMovingTo(owner, 1.1);
        }
    }
}
