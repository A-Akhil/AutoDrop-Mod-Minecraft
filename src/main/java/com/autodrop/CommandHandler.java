package com.autodrop;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.Optional;

public class CommandHandler {

    public static void init() {
        ClientSendMessageEvents.ALLOW_CHAT.register(CommandHandler::handleMessage);
    }

    private static boolean handleMessage(String message) {
        if (!message.startsWith("#dropitem")) {
            return true; // Let other mods or chat handle it
        }

        String[] args = message.split("\\s+");
        if (args.length < 2) {
            sendFeedback("Usage: #dropitem <on|off|settings|list|clear|item_id...>");
            return false; // Cancel message sending
        }

        String action = args[1].toLowerCase();
        AutoDropManager manager = AutoDropManager.getInstance();

        switch (action) {
            case "on":
                manager.setEnabled(true);
                sendFeedback("AutoDrop Enabled");
                break;
            case "off":
                manager.setEnabled(false);
                sendFeedback("AutoDrop Disabled");
                break;
            case "list":
                sendFeedback("Drop List: " + String.join(", ", manager.getDropList()));
                break;
            case "clear":
                manager.clearItems();
                sendFeedback("Drop List Cleared");
                break;
            case "settings":
                sendFeedback("Settings: Timing=" + ConfigManager.getConfig().timing + 
                             ", DropFullStack=" + ConfigManager.getConfig().dropFullStack);
                break;
            default:
                // Assume items
                for (int i = 1; i < args.length; i++) {
                    String itemId = args[i];
                    if (!itemId.contains(":")) {
                        itemId = "minecraft:" + itemId;
                    }
                    
                    if (Registries.ITEM.containsId(Identifier.of(itemId))) {
                        if (manager.getDropList().contains(itemId)) {
                             manager.removeItem(itemId);
                             sendFeedback("Removed " + itemId);
                        } else {
                             manager.addItem(itemId);
                             sendFeedback("Added " + itemId);
                        }
                    } else {
                        sendFeedback("Invalid Item ID: " + itemId);
                    }
                }
                break;
        }

        return false; // Cancel message sending 
    }

    private static void sendFeedback(String message) {
        if (MinecraftClient.getInstance().player != null) {
            MinecraftClient.getInstance().player.sendMessage(Text.of("§6[AutoDrop] §r" + message), false);
        }
    }
}
