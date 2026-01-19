package com.autodrop;

import net.fabricmc.api.ClientModInitializer;

public class AutoDropMod implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ConfigManager.loadConfig();
        CommandHandler.init();
        CommandSuggestions.register();
        InventoryMonitor.init();
        System.out.println("AutoDrop Mod initialized!");
    }
}
