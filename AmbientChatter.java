package dev.talkmobs;

import dev.talkmobs.ai.AllyManager;
import dev.talkmobs.ai.FearManager;
import net.minecraft.entity.mob.Angerable;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Мобы поблизости время от времени сами что-то говорят, пока ты ходишь. */
public final class AmbientChatter {
    private static final Map<UUID, Long> NEXT = new HashMap<>();

    private AmbientChatter() {}

    public static void tick(MinecraftServer server) {
        TalkConfig cfg = TalkMobs.CONFIG;
        if (!cfg.ambientChat || !cfg.mobReplies) return;
        if (server.getTicks() % 20 != 0) return;

        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            if (p.isSpectator()) continue;
            ServerWorld world = (ServerWorld) p.getWorld();
            long now = world.getTime();
            Long next = NEXT.get(p.getUuid());
            if (next == null) {
                NEXT.put(p.getUuid(), now + delay(p, cfg));
                continue;
            }
            if (now < next) continue;
            NEXT.put(p.getUuid(), now + delay(p, cfg));

            List<MobEntity> mobs = world.getEntitiesByClass(MobEntity.class,
                    p.getBoundingBox().expand(cfg.ambientRange), m -> eligible(m, cfg));
            if (mobs.isEmpty()) continue;

            MobEntity mob = mobs.get(p.getRandom().nextInt(mobs.size()));
            boolean fighter = mob instanceof Monster || mob instanceof Angerable;
            TalkHandler.reply(p, mob, fighter ? cfg.ambientHostileReplies : cfg.ambientPassiveReplies);
        }
    }

    private static boolean eligible(MobEntity m, TalkConfig cfg) {
        if (!m.isAlive()) return false;
        String id = Registries.ENTITY_TYPE.getId(m.getType()).toString();
        if (cfg.blacklist.contains(id)) return false;
        if (m instanceof TameableEntity t && t.isTamed()) return false;
        if (AllyManager.getOwnerId(m) != null) return false; // у союзников своя болтовня
        return !FearManager.isScared(m);
    }

    private static long delay(ServerPlayerEntity p, TalkConfig cfg) {
        int min = Math.max(5, cfg.ambientMinSeconds);
        int max = Math.max(min, cfg.ambientMaxSeconds);
        return 20L * (min + p.getRandom().nextInt(max - min + 1));
    }
}
