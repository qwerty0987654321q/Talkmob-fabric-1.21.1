package dev.talkmobs.ai;

import dev.talkmobs.TalkHandler;
import dev.talkmobs.TalkMobs;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.EnumSet;
import java.util.List;

/**
 * Союзник защищает хозяина:
 *  1) бьёт того, кто ударил хозяина,
 *  2) бьёт того, кого бьёт хозяин,
 *  3) бьёт любого моба поблизости, который выбрал хозяина целью (ещё до первого удара).
 */
public class AllyTargetGoal extends Goal {
    private final MobEntity mob;
    private LivingEntity candidate;
    private int scanCooldown;
    private long lastSay = -1000;

    public AllyTargetGoal(MobEntity mob) {
        this.mob = mob;
        setControls(EnumSet.of(Control.TARGET));
    }

    private boolean valid(LivingEntity c) {
        return c != null && c.isAlive() && c != mob
                && !AllyManager.areFriends(mob, c) && mob.canTarget(c);
    }

    private LivingEntity findThreat(PlayerEntity owner) {
        List<MobEntity> near = mob.getWorld().getEntitiesByClass(MobEntity.class,
                owner.getBoundingBox().expand(16.0),
                m -> m != mob && m.isAlive() && m.getTarget() == owner);
        LivingEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (MobEntity m : near) {
            if (!valid(m)) continue;
            double d = m.squaredDistanceTo(owner);
            if (d < bestDist) { bestDist = d; best = m; }
        }
        return best;
    }

    @Override
    public boolean canStart() {
        if (FearManager.isScared(mob)) return false;
        PlayerEntity owner = AllyManager.getOwner(mob);
        if (owner == null) return false;

        LivingEntity c = owner.getAttacker();
        if (!valid(c)) {
            c = owner.getAttacking();
            if (owner.age - owner.getLastAttackTime() > 200) c = null;
        }
        if (!valid(c)) {
            c = null;
            if (--scanCooldown <= 0) {
                scanCooldown = 10;
                c = findThreat(owner);
            }
        }
        if (!valid(c)) return false;
        candidate = c;
        return true;
    }

    @Override
    public boolean shouldContinue() {
        LivingEntity t = mob.getTarget();
        return t != null && t.isAlive() && mob.squaredDistanceTo(t) < 1024.0
                && !AllyManager.areFriends(mob, t) && !FearManager.isScared(mob);
    }

    @Override
    public void start() {
        mob.setTarget(candidate);
        super.start();
        long now = mob.getWorld().getTime();
        if (now - lastSay > 200) {
            lastSay = now;
            PlayerEntity owner = AllyManager.getOwner(mob);
            if (owner instanceof ServerPlayerEntity sp) {
                TalkHandler.reply(sp, mob, TalkMobs.CONFIG.defendReplies);
            }
        }
    }
}
