package dev.talkmobs.ai;

import dev.talkmobs.TalkConfig;
import dev.talkmobs.TalkHandler;
import dev.talkmobs.TalkMobs;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * «Болтающая» цель: ничего не контролирует, просто время от времени
 * говорит хозяину фразу в чат. Время считается по часам мира, поэтому
 * не зависит от того, как часто вызывается canStart().
 */
public class AllyChatGoal extends Goal {
    private final MobEntity mob;
    private long next = -1;

    public AllyChatGoal(MobEntity mob) {
        this.mob = mob;
    }

    private long delay() {
        TalkConfig c = TalkMobs.CONFIG;
        int min = Math.max(5, c.allyChatMinSeconds);
        int max = Math.max(min, c.allyChatMaxSeconds);
        return 20L * (min + mob.getRandom().nextInt(max - min + 1));
    }

    @Override
    public boolean canStart() {
        TalkConfig cfg = TalkMobs.CONFIG;
        if (!cfg.allyChat) return false;
        long now = mob.getWorld().getTime();
        if (next < 0) {
            next = now + delay();
            return false;
        }
        if (now < next) return false;
        next = now + delay();

        PlayerEntity owner = AllyManager.getOwner(mob);
        if (owner instanceof ServerPlayerEntity sp
                && mob.getTarget() == null
                && !FearManager.isScared(mob)
                && mob.squaredDistanceTo(sp) <= cfg.allyChatRange * cfg.allyChatRange) {
            TalkHandler.reply(sp, mob, cfg.allyIdleReplies);
        }
        return false; // сама цель никогда не «запускается»
    }
}
