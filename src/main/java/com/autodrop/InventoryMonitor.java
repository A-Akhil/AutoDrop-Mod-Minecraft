package com.autodrop;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;

public class InventoryMonitor {

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(InventoryMonitor::onTick);
    }

    private static void onTick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null) return;

        AutoDropManager manager = AutoDropManager.getInstance();
        if (!manager.isEnabled()) return;

        PlayerInventory inventory = player.getInventory();

        // Iterate through player inventory main slots (hotbar + storage)
        for (int i = 0; i < PlayerInventory.MAIN_SIZE; i++) {
            ItemStack stack = inventory.getStack(i);
            if (!stack.isEmpty() && manager.shouldDrop(stack)) {
                dropItem(client, i);
            }
        }
    }

    private static void dropItem(MinecraftClient client, int slotId) {
        if (client.interactionManager == null || client.player == null) return;
        
        // Use window click to drop item
        // 0 = standard click, 1 = shift-click, 2 = number key, 3 = middle click, 4 = drop, 5 = drag, 6 = double click
        // button: 0 = drop single, 1 = drop stack (when mode is 4)
        
        int button = ConfigManager.getConfig().dropFullStack ? 1 : 0;
        
        // Handle inventory slot mapping if needed. 
        // Player inventory slots in container 0 are: 9-35 (main), 0-8 (hotbar)
        // Check standard mapping for player container
        
        int packetSlotId;
        if (slotId < 9) {
            packetSlotId = 36 + slotId; // Hotbar
        } else {
            packetSlotId = slotId; // Main inventory
        }

        // Drop the item
        client.interactionManager.clickSlot(
            0,              // Player inventory sync id is always 0
            packetSlotId,   // Slot index
            button,         // 1 = Drop all, 0 = Drop single
            net.minecraft.screen.slot.SlotActionType.THROW,
            client.player
        );
        
        AutoDropManager.getInstance().onDrop();
    }
}
