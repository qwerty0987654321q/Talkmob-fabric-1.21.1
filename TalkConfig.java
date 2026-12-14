package dev.talkmobs;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class TalkConfig {
    /** Папка с моделью Vosk (относительно папки игры/сервера) */
    public String modelPath = "config/talkmobs/model";
    public double radius = 12.0;
    /** 1.0 = строго в центр, 0.8 ≈ конус ~37°. Мобы ближе 3 блоков слышат в любом направлении */
    public double coneDot = 0.8;
    public double baseChance = 0.10;
    /** Базовый шанс для мирных мобов (коровы, свиньи и т.д.) */
    public double passiveBaseChance = 0.30;
    /** Общение через чат */
    public boolean chatEnabled = true;
    /** Если не пусто — в чате мобы слышат только сообщения, начинающиеся с этого префикса (например "!") */
    public String chatPrefix = "";
    public double perFriendlyWord = 0.25;
    public double perHostileWord = 0.30;
    public double maxChance = 0.90;
    public int cooldownTicks = 100;
    public boolean debugChat = true;

    public List<String> friendlyWords = new ArrayList<>(List.of(
            "друг", "дружб", "мир", "пожалуйста", "помоги", "помощь", "не бойся", "прошу",
            "вместе", "союз", "привет", "хороший", "добрый", "давай", "пойдём", "пойдем", "команд",
            "friend", "peace", "please", "help", "together", "good", "buddy", "ally", "hello", "come with"));
    public List<String> hostileWords = new ArrayList<>(List.of(
            "убью", "умри", "сдохни", "ненавижу", "тупой", "урод", "уродлив", "смерть",
            "kill", "die", "hate", "stupid", "ugly", "death"));
    public List<String> blacklist = new ArrayList<>(List.of(
            "minecraft:wither", "minecraft:warden", "minecraft:elder_guardian"));
    public Map<String, Double> difficulty = new HashMap<>(Map.of(
            "minecraft:enderman", 0.5,
            "minecraft:ravager", 0.5,
            "minecraft:evoker", 0.6,
            "minecraft:vindicator", 0.7));

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static TalkConfig load() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("talkmobs.json");
        try {
            if (Files.exists(file)) {
                try (Reader r = Files.newBufferedReader(file)) {
                    TalkConfig c = GSON.fromJson(r, TalkConfig.class);
                    if (c != null) return c;
                }
            }
            TalkConfig c = new TalkConfig();
            Files.createDirectories(file.getParent());
            try (Writer w = Files.newBufferedWriter(file)) { GSON.toJson(c, w); }
            return c;
        } catch (Exception e) {
            TalkMobs.LOGGER.error("Не удалось загрузить конфиг, используются значения по умолчанию", e);
            return new TalkConfig();
        }
    }
}
