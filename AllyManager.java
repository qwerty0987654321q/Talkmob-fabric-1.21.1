package dev.talkmobs.ai;

import dev.talkmobs.mixin.MobEntityAccessor;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;

import java.util.UUID;

/** Хозяин хранится в командном теге моба, поэтому сохраняется вместе с миром. */
public final class AllyManager {
    public static final String PREFIX = "talkmobs_ally:";

    private AllyManager() {}

    public static UUID getOwnerId(Entity e) {
        for (String t : e.getCommandTags()) {
            if (t.startsWith(PREFIX)) {
                try { return UUID.fromString(t.substring(PREFIX.length())); }
                catch (IllegalArgumentException ignored) {}
            }
        }
        return null;
    }

    public static PlayerEntity getOwner(MobEntity mob) {
        UUID id = getOwnerId(mob);
        return id == null ? null : mob.getWorld().getPlayerByUuid(id);
    }

    public static boolean areFriends(MobEntity mob, LivingEntity target) {
        UUID owner = getOwnerId(mob);
        if (owner == null) return false;
        if (target.getUuid().equals(owner)) return true;
        return owner.equals(getOwnerId(target));
    }

    public static void makeAlly(MobEntity mob, PlayerEntity owner) {
        mob.addCommandTag(PREFIX + owner.getUuid());
        mob.setPersistent();
        LivingEntity t = mob.getTarget();
        if (t != null && areFriends(mob, t)) mob.setTarget(null);
        applyGoals(mob);
    }

    public static void applyGoals(MobEntity mob) {
        MobEntityAccessor acc = (MobEntityAccessor) mob;
        acc.talkmobs$getGoalSelector().add(2, new AllyFollowGoal(mob));
        acc.talkmobs$getTargetSelector().add(1, new AllyTargetGoal(mob));
        acc.talkmobs$getGoalSelector().add(6, new AllyChatGoal(mob));
    }
}
