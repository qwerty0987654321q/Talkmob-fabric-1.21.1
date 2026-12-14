package dev.talkmobs.ai;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;

import java.util.EnumSet;

/** Союзник бьёт тех, кто напал на хозяина, и тех, кого бьёт хозяин. */
public class AllyTargetGoal extends Goal {
    private final MobEntity mob;
    private LivingEntity candidate;

    public AllyTargetGoal(MobEntity mob) {
        this.mob = mob;
        setControls(EnumSet.of(Control.TARGET));
    }

    private boolean valid(LivingEntity c) {
        return c != null && c.isAlive() && c != mob
                && !AllyManager.areFriends(mob, c) && mob.canTarget(c);
    }

    @Override
    public boolean canStart() {
        PlayerEntity owner = AllyManager.getOwner(mob);
        if (owner == null) return false;
        LivingEntity c = owner.getAttacker();
        if (!valid(c)) {
            c = owner.getAttacking();
            if (owner.age - owner.getLastAttackTime() > 200) c = null;
        }
        if (!valid(c)) return false;
        candidate = c;
        return true;
    }

    @Override
    public boolean shouldContinue() {
        LivingEntity t = mob.getTarget();
        return t != null && t.isAlive() && mob.squaredDistanceTo(t) < 1024.0
                && !AllyManager.areFriends(mob, t);
    }

    @Override
    public void start() {
        mob.setTarget(candidate);
        super.start();
    }
}
