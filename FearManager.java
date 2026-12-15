package dev.talkmobs.ai;

import dev.talkmobs.mixin.MobEntityAccessor;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** Хранит, какие мобы сейчас напуганы и кем. Работает только на серверном потоке. */
public final class FearManager {
    private static final class State {
        long until;
        UUID source;
        boolean goalAdded;
    }

    private static final Map<MobEntity, State> STATES = new WeakHashMap<>();

    private FearManager() {}

    public static void scare(MobEntity mob, PlayerEntity from, int ticks) {
        State s = STATES.computeIfAbsent(mob, k -> new State());
        s.until = mob.getWorld().getTime() + ticks;
        s.source = from.getUuid();
        mob.setTarget(null);
        if (!s.goalAdded) {
            ((MobEntityAccessor) mob).talkmobs$getGoalSelector().add(0, new FearGoal(mob));
            s.goalAdded = true;
        }
    }

    public static boolean isScared(MobEntity mob) {
        State s = STATES.get(mob);
        return s != null && mob.getWorld().getTime() < s.until;
    }

    public static PlayerEntity scaredOf(MobEntity mob) {
        State s = STATES.get(mob);
        if (s == null || s.source == null) return null;
        return mob.getWorld().getPlayerByUuid(s.source);
    }

    /** Напуганный моб не выбирает целью того, кого боится. */
    public static boolean isScaredOf(MobEntity mob, LivingEntity target) {
        State s = STATES.get(mob);
        return s != null && s.source != null
                && mob.getWorld().getTime() < s.until
                && target.getUuid().equals(s.source);
    }
}
