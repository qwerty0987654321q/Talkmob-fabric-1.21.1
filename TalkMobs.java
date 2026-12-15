package dev.talkmobs;

import com.mojang.brigadier.arguments.StringArgumentType;
import dev.talkmobs.ai.AllyManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.text.Text;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class TalkMobs implements ModInitializer {
    public static final String MOD_ID = "talkmobs";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static TalkConfig CONFIG;

    @Override
    public void onInitialize() {
        CONFIG = TalkConfig.load();

        // После перезагрузки мира возвращаем союзникам их ИИ
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity instanceof MobEntity mob && AllyManager.getOwnerId(mob) != null) {
                AllyManager.applyGoals(mob);
            }
        });

        // Хозяин не может случайно ранить своего союзника
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (source.getAttacker() instanceof PlayerEntity p
                    && entity instanceof MobEntity m
                    && p.getUuid().equals(AllyManager.getOwnerId(m))) {
                return false;
            }
            return true;
        });

        // /talk <текст> — то же самое, что сказать голосом (для проверки без микрофона)
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, env) ->
                dispatcher.register(CommandManager.literal("talk")
                        .then(CommandManager.argument("text", StringArgumentType.greedyString())
                                .executes(ctx -> {
                                    ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                                    TalkHandler.handleSpeech(p, StringArgumentType.getString(ctx, "text"), false);
                                    return 1;
                                }))));

        // Мобы поблизости иногда сами что-то говорят
        ServerTickEvents.END_SERVER_TICK.register(AmbientChatter::tick);

        // Сообщение при входе в мир
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            String msg = CONFIG.joinMessage;
            if (msg != null && !msg.isEmpty()) handler.getPlayer().sendMessage(Text.literal(msg), false);
        });

        // Общение через обычный чат
        ServerMessageEvents.CHAT_MESSAGE.register((message, sender, params) -> {
            if (!CONFIG.chatEnabled) return;
            String text = message.getSignedContent();
            String prefix = CONFIG.chatPrefix == null ? "" : CONFIG.chatPrefix;
            if (!prefix.isEmpty()) {
                if (!text.startsWith(prefix)) return;
                text = text.substring(prefix.length());
            }
            TalkHandler.handleSpeech(sender, text, false);
        });

        LOGGER.info("Talk to Mobs загружен");
    }
}
