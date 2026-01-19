package com.autodrop;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;

public class ConfigManager {
    private static final File CONFIG_FILE = FabricLoader.getInstance().getConfigDir().resolve("autodrop.json").toFile();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static AutoDropConfig config;

    public static void loadConfig() {
        if (CONFIG_FILE.exists()) {
            try (FileReader reader = new FileReader(CONFIG_FILE)) {
                config = GSON.fromJson(reader, AutoDropConfig.class);
            } catch (IOException e) {
                e.printStackTrace();
                config = new AutoDropConfig();
            }
        } else {
            config = new AutoDropConfig();
            saveConfig();
        }
    }

    public static void saveConfig() {
        try (FileWriter writer = new FileWriter(CONFIG_FILE)) {
            GSON.toJson(config, writer);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static AutoDropConfig getConfig() {
        if (config == null) {
            loadConfig();
        }
        return config;
    }
}
