package com.skysquid.utils;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.file.Files;
import java.nio.file.Path;

/** config/skysquidutils.json: ajustes del duelo y del contador. */
public class Config {
    public boolean downedEnabled = true;
    public boolean downedInvulnerable = true;
    public int rounds = 10;
    public int slotTicks = 24;            // tiempo por tecla (20 ticks = 1 segundo)
    public float reviveHealth = 0.75f;    // fracción de la vida máxima al liberarse
    public float attackerDamage = 2.0f;   // 2 = 1 corazón

    public boolean hudVisible = true;
    public int dead = 0;
    public int limit = 5;
    public String corner = "top_right";
    public int hudX = 6;
    public int hudY = 6;
    public float hudScale = 1.5f;
    public String hudFormat = "{muertos}/{limite}";
    public int hudColor = 0xFFFFFF;
    public boolean hudBackground = true;
    public boolean autoCount = true;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static Path path() {
        return FMLPaths.CONFIGDIR.get().resolve("skysquidutils.json");
    }

    public static Config load() {
        try {
            if (Files.exists(path())) {
                Config c = GSON.fromJson(Files.readString(path()), Config.class);
                if (c != null) return c;
            }
        } catch (Exception e) {
            SkySquidMod.LOG.error("Config inválida, uso la de fábrica (no la sobrescribo)", e);
            return new Config();
        }
        Config c = new Config();
        c.save();
        return c;
    }

    public void save() {
        try {
            Files.writeString(path(), GSON.toJson(this));
        } catch (Exception e) {
            SkySquidMod.LOG.error("No pude guardar la config", e);
        }
    }
}
