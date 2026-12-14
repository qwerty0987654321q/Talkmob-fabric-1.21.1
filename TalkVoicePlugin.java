package dev.talkmobs.voice;

import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import de.maxhenkel.voicechat.api.events.PlayerDisconnectedEvent;
import de.maxhenkel.voicechat.api.opus.OpusDecoder;
import dev.talkmobs.TalkHandler;
import dev.talkmobs.TalkMobs;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

import java.io.ByteArrayOutputStream;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class TalkVoicePlugin implements VoicechatPlugin {
    private static final int MAX_BYTES = 16000 * 2 * 15; // максимум 15 сек фразы
    private static final int MIN_BYTES = 16000 * 2 / 2;  // минимум 0.5 сек

    private VoicechatApi api;
    private final SpeechService speech = new SpeechService();
    private final Map<UUID, Session> sessions = new ConcurrentHashMap<>();

    private static class Session {
        final OpusDecoder decoder;
        final ByteArrayOutputStream pcm = new ByteArrayOutputStream();
        Session(OpusDecoder d) { this.decoder = d; }
    }

    @Override
    public String getPluginId() { return "talkmobs"; }

    @Override
    public void initialize(VoicechatApi api) {
        this.api = api;
        speech.loadAsync(FabricLoader.getInstance().getGameDir().resolve(TalkMobs.CONFIG.modelPath));
    }

    @Override
    public void registerEvents(EventRegistration reg) {
        reg.registerEvent(MicrophonePacketEvent.class, this::onMic);
        reg.registerEvent(PlayerDisconnectedEvent.class, e -> {
            Session s = sessions.remove(e.getPlayerUuid());
            if (s != null) s.decoder.close();
        });
    }

    private void onMic(MicrophonePacketEvent e) {
        VoicechatConnection con = e.getSenderConnection();
        if (con == null) return;
        if (!(con.getPlayer().getPlayer() instanceof ServerPlayerEntity player)) return;

        byte[] opus = e.getPacket().getOpusEncodedData();
        Session s = sessions.computeIfAbsent(player.getUuid(), k -> new Session(api.createDecoder()));

        if (opus == null || opus.length == 0) { // игрок замолчал — фраза закончена
            finish(player, s);
            return;
        }

        short[] pcm48 = s.decoder.decode(opus);
        // 48 кГц -> 16 кГц (среднее по 3 отсчётам), little-endian 16 бит
        for (int i = 0; i + 2 < pcm48.length; i += 3) {
            int v = (pcm48[i] + pcm48[i + 1] + pcm48[i + 2]) / 3;
            s.pcm.write(v & 0xFF);
            s.pcm.write((v >> 8) & 0xFF);
        }
        if (s.pcm.size() >= MAX_BYTES) finish(player, s);
    }

    private void finish(ServerPlayerEntity player, Session s) {
        byte[] data = s.pcm.toByteArray();
        s.pcm.reset();
        s.decoder.resetState();
        if (data.length < MIN_BYTES) return;

        MinecraftServer server = player.getServer();
        if (server == null) return;
        speech.recognize(data, text -> server.execute(() -> {
            if (!player.isRemoved()) TalkHandler.handleSpeech(player, text, true);
        }));
    }
}
