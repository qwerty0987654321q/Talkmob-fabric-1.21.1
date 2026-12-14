package dev.talkmobs.voice;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.talkmobs.TalkMobs;
import org.vosk.LibVosk;
import org.vosk.LogLevel;
import org.vosk.Model;
import org.vosk.Recognizer;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** Офлайн-распознавание речи (Vosk). PCM: 16 кГц, 16 бит, моно. */
public class SpeechService {
    private volatile Model model;
    private final ExecutorService exec = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "talkmobs-stt");
        t.setDaemon(true);
        return t;
    });

    public void loadAsync(Path modelDir) {
        exec.submit(() -> {
            if (!Files.isDirectory(modelDir)) {
                TalkMobs.LOGGER.warn("Модель Vosk не найдена: {}. Скачай её с https://alphacephei.com/vosk/models "
                        + "и распакуй в эту папку (внутри должны лежать папки am, conf, graph...). "
                        + "Пока можно пользоваться командой /talk <текст>.", modelDir);
                return;
            }
            try {
                LibVosk.setLogLevel(LogLevel.WARNINGS);
                model = new Model(modelDir.toString());
                TalkMobs.LOGGER.info("Модель распознавания речи загружена");
            } catch (Throwable e) {
                TalkMobs.LOGGER.error("Не удалось загрузить модель Vosk", e);
            }
        });
    }

    public void recognize(byte[] pcm, Consumer<String> callback) {
        exec.submit(() -> {
            Model m = model;
            if (m == null) return;
            try (Recognizer rec = new Recognizer(m, 16000.0f)) {
                rec.acceptWaveForm(pcm, pcm.length);
                JsonObject o = JsonParser.parseString(rec.getFinalResult()).getAsJsonObject();
                String text = o.has("text") ? o.get("text").getAsString() : "";
                if (!text.isBlank()) callback.accept(text);
            } catch (Throwable e) {
                TalkMobs.LOGGER.error("Ошибка распознавания", e);
            }
        });
    }
}
