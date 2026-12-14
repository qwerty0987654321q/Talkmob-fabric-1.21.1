package dev.talkmobs;

import dev.talkmobs.ai.AllyManager;
import net.minecraft.entity.mob.Angerable;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.*;

/** Логика «уговоров». Вызывается на серверном потоке (голос, чат и /talk). */
public final class TalkHandler {
    private static final Map<UUID, Long> COOLDOWNS = new HashMap<>();

    private TalkHandler() {}

    /** @param echo показывать ли игроку распознанный текст (нужно для голоса) */
    public static void handleSpeech(ServerPlayerEntity player, String raw, boolean echo) {
        TalkConfig cfg = TalkMobs.CONFIG;
        String text = raw == null ? "" : raw.toLowerCase(Locale.ROOT).trim();
        if (text.isEmpty()) return;

        if (echo && cfg.debugChat) player.sendMessage(Text.literal("§7🎤 Вы сказали: §f" + raw), false);

        int friendly = count(text, cfg.friendlyWords);
        int hostile = count(text, cfg.hostileWords);

        ServerWorld world = (ServerWorld) player.getWorld();
        Vec3d eye = player.getEyePos();
        Vec3d look = player.getRotationVec(1.0F);
        Box box = player.getBoundingBox().expand(cfg.radius);
        long now = world.getTime();

        if (COOLDOWNS.size() > 200) COOLDOWNS.values().removeIf(t -> now - t > 1200);

        // Теперь слушают ВСЕ мобы (кроме чёрного списка)
        List<MobEntity> mobs = world.getEntitiesByClass(MobEntity.class, box, MobEntity::isAlive);

        int agreed = 0, refused = 0, confused = 0, replies = 0;
        for (MobEntity mob : mobs) {
            String id = Registries.ENTITY_TYPE.getId(mob.getType()).toString();
            if (cfg.blacklist.contains(id)) continue;
            if (mob instanceof TameableEntity t && t.isTamed()) continue; // приручённые питомцы
            if (AllyManager.getOwnerId(mob) != null) continue; // уже чей-то союзник

            Vec3d mobEye = mob.getEyePos();
            double dist = mobEye.distanceTo(eye);
            if (dist > cfg.radius) continue;
            if (dist > 3.0 && look.dotProduct(mobEye.subtract(eye).normalize()) < cfg.coneDot) continue;

            Long last = COOLDOWNS.get(mob.getUuid());
            if (last != null && now - last < cfg.cooldownTicks) continue;
            COOLDOWNS.put(mob.getUuid(), now);

            boolean canFight = mob instanceof Monster || mob instanceof Angerable;
            double base = canFight ? cfg.baseChance : cfg.passiveBaseChance;
            double chance = base + friendly * cfg.perFriendlyWord - hostile * cfg.perHostileWord;
            chance = Math.max(0.0, Math.min(cfg.maxChance, chance));
            chance *= cfg.difficulty.getOrDefault(id, 1.0);

            double x = mob.getX(), y = mob.getY() + mob.getHeight() + 0.2, z = mob.getZ();
            if (mob.getRandom().nextDouble() < chance) {
                AllyManager.makeAlly(mob, player);
                world.spawnParticles(ParticleTypes.HEART, x, y, z, 7, 0.3, 0.3, 0.3, 0.02);
                if (replies < cfg.maxReplies && reply(player, mob, cfg.agreeReplies)) replies++;
                agreed++;
            } else if (canFight) {
                // не уговорил — нападает
                if (mob.canTarget(player)) mob.setTarget(player);
                world.spawnParticles(ParticleTypes.ANGRY_VILLAGER, x, y, z, 5, 0.3, 0.3, 0.3, 0.02);
                if (replies < cfg.maxReplies && reply(player, mob, cfg.refuseReplies)) replies++;
                refused++;
            } else {
                // мирный моб просто не понял
                world.spawnParticles(ParticleTypes.SMOKE, x, y, z, 5, 0.2, 0.2, 0.2, 0.01);
                if (replies < cfg.maxReplies && reply(player, mob, cfg.confusedReplies)) replies++;
                confused++;
            }
        }

        if (agreed + refused + confused == 0) {
            if (cfg.debugChat) player.sendMessage(Text.literal("§8Никто не слушает. Посмотри на моба поближе."), true);
        } else {
            player.sendMessage(Text.literal("§a✔ Согласились: " + agreed
                    + "  §c✘ Разозлились: " + refused
                    + "  §7? Не поняли: " + confused), true);
        }
    }

    /** Моб «говорит» в чат: <Имя моба> фраза */
    private static boolean reply(ServerPlayerEntity player, MobEntity mob, List<String> phrases) {
        TalkConfig cfg = TalkMobs.CONFIG;
        if (!cfg.mobReplies || phrases == null || phrases.isEmpty()) return false;
        String phrase = phrases.get(mob.getRandom().nextInt(phrases.size()));
        player.sendMessage(Text.literal("<").append(mob.getName()).append(Text.literal("> " + phrase)), false);
        return true;
    }

    private static int count(String text, List<String> words) {
        int n = 0;
        for (String w : words) if (text.contains(w.toLowerCase(Locale.ROOT))) n++;
        return n;
    }
}
