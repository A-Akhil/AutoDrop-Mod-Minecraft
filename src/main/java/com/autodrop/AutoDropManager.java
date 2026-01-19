package com.autodrop;

import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.Set;

public class AutoDropManager {
    private static final AutoDropManager INSTANCE = new AutoDropManager();
    private long lastDropTime = 0;
    private static final long COOLDOWN_MS = 2000; // 2 seconds cooldown

    private AutoDropManager() {}

    public static AutoDropManager getInstance() {
        return INSTANCE;
    }

    public boolean isEnabled() {
        return ConfigManager.getConfig().enabled;
    }

    public void setEnabled(boolean enabled) {
        ConfigManager.getConfig().enabled = enabled;
        ConfigManager.saveConfig();
    }

    public void addItem(String itemId) {
        ConfigManager.getConfig().dropList.add(itemId);
        ConfigManager.saveConfig();
    }

    public void removeItem(String itemId) {
        ConfigManager.getConfig().dropList.remove(itemId);
        ConfigManager.saveConfig();
    }

    public void clearItems() {
        ConfigManager.getConfig().dropList.clear();
        ConfigManager.saveConfig();
    }

    public Set<String> getDropList() {
        return ConfigManager.getConfig().dropList;
    }

    public boolean shouldDrop(ItemStack stack) {
        if (!isEnabled() || stack.isEmpty()) return false;
        
        // Cooldown check to prevent re-pickup loops if needed immediately after drop
        if (System.currentTimeMillis() - lastDropTime < 100) return false;

        String itemId = Registries.ITEM.getId(stack.getItem()).toString();
        return ConfigManager.getConfig().dropList.contains(itemId);
    }

    public void onDrop() {
        lastDropTime = System.currentTimeMillis();
    }
    
    // Check if an item is recently dropped to prevent pickup (optional logic)
    public boolean isCooldownActive() {
        return System.currentTimeMillis() - lastDropTime < COOLDOWN_MS;
    }
}
