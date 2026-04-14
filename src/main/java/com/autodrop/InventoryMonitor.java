package com.autodrop;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;

import java.lang.reflect.Constructor;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.stream.Collectors;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;

public class InventoryMonitor {

    private static final boolean DEBUG = false;
    private static final int ROTATION_HOLD_TICKS = 2;
    private static boolean rotationLocked = false;
    private static int rotationHoldCounter = 0;
    private static float storedYaw = 0f;
    private static float storedPitch = 0f;
    private static final LinkedHashSet<Integer> humanizerQueue = new LinkedHashSet<>();
    private static long lastHumanizerDropAt = 0L;

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(InventoryMonitor::onTick);
    }

    private static void onTick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null) return;

        AutoDropManager manager = AutoDropManager.getInstance();
        if (!manager.isEnabled()) {
            humanizerQueue.clear();
            return;
        }

        PlayerInventory inventory = player.getInventory();
        AutoDropConfig config = ConfigManager.getConfig();
        boolean isDirectional = config.direction != AutoDropConfig.DropDirection.FRONT;
        boolean humanizerEnabled = config.humanizerEnabled;
        float originalYaw = player.getYaw();
        float originalPitch = player.getPitch();
        float targetYaw = getTargetYaw(originalYaw, config.direction);
        boolean directionalDropThisTick = false;

        debug("Tick start: directional=" + isDirectional +
              ", humanizer=" + humanizerEnabled +
              ", rotationLocked=" + rotationLocked +
              ", hold=" + rotationHoldCounter +
              ", dropFullStack=" + config.dropFullStack +
              ", dir=" + config.direction);

        if (humanizerEnabled) {
            collectHumanizerCandidates(inventory, manager);

            if (isPlayerMoving(client, player)) {
                debug("Humanizer: player is moving. Queue size=" + humanizerQueue.size() + ", waiting.");
                handleRotationRelease(client, config.direction);
                return;
            }

            long now = System.currentTimeMillis();
            if (now - lastHumanizerDropAt < Math.max(0, config.humanizerDelayMs)) {
                debug("Humanizer: waiting for delay. Remaining=" +
                    (Math.max(0, config.humanizerDelayMs) - (now - lastHumanizerDropAt)) + "ms");
                handleRotationRelease(client, config.direction);
                return;
            }

            Integer slotToDrop = getNextValidQueuedSlot(inventory, manager);
            if (slotToDrop == null) {
                debug("Humanizer: queue empty.");
                handleRotationRelease(client, config.direction);
                return;
            }

            if (isDirectional) {
                directionalDropThisTick = ensureRotationLocked(client, originalYaw, originalPitch, targetYaw, originalPitch);
            }

            ItemStack stack = inventory.getStack(slotToDrop);
            debug("Humanizer dropping slot=" + slotToDrop + " item=" + describeItem(stack) + " stack-by-stack");
            // Humanizer always drops full stack (stack-by-stack behavior)
            dropItem(client, slotToDrop, true);
            lastHumanizerDropAt = now;

            if (directionalDropThisTick) {
                rotationHoldCounter = ROTATION_HOLD_TICKS;
                debug("Directional drop occurred. Hold counter reset to " + rotationHoldCounter);
            } else {
                handleRotationRelease(client, config.direction);
            }
            return;
        }

        // Iterate through player inventory main slots (hotbar + storage)
        for (int i = 0; i < PlayerInventory.MAIN_SIZE; i++) {
            ItemStack stack = inventory.getStack(i);
            if (!stack.isEmpty() && manager.shouldDrop(stack)) {
                if (isDirectional) {
                    directionalDropThisTick |= ensureRotationLocked(client, originalYaw, originalPitch, targetYaw, originalPitch);
                }
                debug("Dropping slot=" + i + " item=" + describeItem(stack) +
                      ", rotationLocked=" + rotationLocked +
                      ", hold=" + rotationHoldCounter);
                dropItem(client, i, config.dropFullStack);
            }
        }

        if (directionalDropThisTick) {
            rotationHoldCounter = ROTATION_HOLD_TICKS;
            debug("Directional drop occurred. Hold counter reset to " + rotationHoldCounter);
        } else {
            handleRotationRelease(client, config.direction);
        }
    }

    private static void collectHumanizerCandidates(PlayerInventory inventory, AutoDropManager manager) {
        for (int i = 0; i < PlayerInventory.MAIN_SIZE; i++) {
            ItemStack stack = inventory.getStack(i);
            if (!stack.isEmpty() && manager.shouldDrop(stack)) {
                humanizerQueue.add(i);
            }
        }
    }

    private static Integer getNextValidQueuedSlot(PlayerInventory inventory, AutoDropManager manager) {
        while (!humanizerQueue.isEmpty()) {
            Integer first = humanizerQueue.iterator().next();
            humanizerQueue.remove(first);
            ItemStack stack = inventory.getStack(first);
            if (!stack.isEmpty() && manager.shouldDrop(stack)) {
                return first;
            }
        }
        return null;
    }

    private static boolean isPlayerMoving(MinecraftClient client, ClientPlayerEntity player) {
        boolean inputMoving = Math.abs(player.forwardSpeed) > 0.01f || Math.abs(player.sidewaysSpeed) > 0.01f;
        boolean movementKeyPressed = false;
        if (client.options != null) {
            movementKeyPressed = client.options.forwardKey.isPressed()
                || client.options.backKey.isPressed()
                || client.options.leftKey.isPressed()
                || client.options.rightKey.isPressed();
        }
        double horizontalVelocitySq = player.getVelocity().x * player.getVelocity().x + player.getVelocity().z * player.getVelocity().z;
        return inputMoving || movementKeyPressed || horizontalVelocitySq > 0.0009;
    }

    private static void dropItem(MinecraftClient client, int slotId, boolean dropFullStack) {
        if (client.interactionManager == null || client.player == null) return;
        
        // Use window click to drop item
        // 0 = standard click, 1 = shift-click, 2 = number key, 3 = middle click, 4 = drop, 5 = drag, 6 = double click
        // button: 0 = drop single, 1 = drop stack (when mode is 4)
        
        int button = dropFullStack ? 1 : 0;
        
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

    private static boolean ensureRotationLocked(MinecraftClient client, float originalYaw, float originalPitch, float targetYaw, float targetPitch) {
        if (rotationLocked) {
            debug("Rotation already locked. hold=" + rotationHoldCounter);
            return true;
        }

        storedYaw = originalYaw;
        storedPitch = originalPitch;

        debug("Locking rotation: originalYaw=" + originalYaw + ", targetYaw=" + targetYaw +
              ", targetPitch=" + targetPitch);
        if (applyRotation(client, targetYaw, targetPitch)) {
            rotationLocked = true;
            debug("Rotation lock successful.");
            return true;
        }

        debug("Rotation lock failed.");
        return false;
    }

    private static void handleRotationRelease(MinecraftClient client, AutoDropConfig.DropDirection direction) {
        if (!rotationLocked) {
            debug("handleRotationRelease: rotation not locked.");
            return;
        }

        if (direction == AutoDropConfig.DropDirection.FRONT) {
            debug("Direction is FRONT, releasing immediately.");
            releaseRotation(client);
            return;
        }

        if (rotationHoldCounter > 0) {
            debug("Hold counter active: " + rotationHoldCounter + ". Waiting before release.");
            rotationHoldCounter--;
            return;
        }

        debug("Hold counter expired, releasing rotation.");
        releaseRotation(client);
    }

    private static void releaseRotation(MinecraftClient client) {
        if (!rotationLocked) {
            debug("releaseRotation called but rotation not locked.");
            return;
        }

        debug("Releasing rotation back to yaw=" + storedYaw + ", pitch=" + storedPitch);
        if (applyRotation(client, storedYaw, storedPitch)) {
            rotationLocked = false;
            debug("Rotation successfully released.");
        }
    }

    private static boolean applyRotation(MinecraftClient client, float yaw, float pitch) {
        if (client.player == null || client.getNetworkHandler() == null) {
            debug("applyRotation aborted: missing player or network handler");
            return false;
        }

        debug("applyRotation sending packet yaw=" + yaw + ", pitch=" + pitch);
        Packet<?> packet = createRotationPacket(
            client.player.getX(),
            client.player.getY(),
            client.player.getZ(),
            yaw,
            pitch,
            client.player.isOnGround()
        );

        if (packet == null) {
            debug("applyRotation failed: packet creation returned null");
            return false;
        }

        client.getNetworkHandler().sendPacket(packet);
        debug("applyRotation packet sent successfully");
        return true;
    }

    private static float getTargetYaw(float originalYaw, AutoDropConfig.DropDirection direction) {
        return switch (direction) {
            case BACK -> originalYaw + 180f;
            case LEFT -> originalYaw - 90f;
            case RIGHT -> originalYaw + 90f;
            default -> originalYaw;
        };
    }

    private static Packet<?> createRotationPacket(double x, double y, double z, float yaw, float pitch, boolean onGround) {
        Class<?>[] candidates = new Class<?>[] {
            PlayerMoveC2SPacket.Full.class,
            PlayerMoveC2SPacket.LookAndOnGround.class
        };

        Exception lastFailure = null;

        for (Class<?> candidate : candidates) {
            try {
                debug("Attempting packet candidate: " + candidate.getName());
                Packet<?> packet = tryInstantiateMovePacket(candidate, x, y, z, yaw, pitch, onGround);
                if (packet != null) {
                    debug("Packet created using " + candidate.getSimpleName());
                    return packet;
                }
            } catch (Exception e) {
                debug("Candidate failed: " + candidate.getSimpleName() + " -> " + e);
                lastFailure = e;
            }
        }

        String constructorDetails = describeConstructors(candidates);
        throw new RuntimeException(
            "AutoDrop critical failure: Could not create rotation packet. Constructors: " + constructorDetails,
            lastFailure
        );
    }

    private static Packet<?> tryInstantiateMovePacket(Class<?> packetClass, double x, double y, double z, float yaw, float pitch, boolean onGround) throws Exception {
        Exception lastFailure = null;
        for (Constructor<?> ctor : packetClass.getDeclaredConstructors()) {
            try {
                ctor.setAccessible(true);
                debug("Trying ctor: " + packetClass.getSimpleName() + "(" + Arrays.stream(ctor.getParameterTypes())
                    .map(Class::getSimpleName).collect(Collectors.joining(",")) + ")");
                Object[] args = buildConstructorArgs(ctor.getParameterTypes(), x, y, z, yaw, pitch, onGround);
                if (args == null) {
                    debug("Skipping ctor due to unsupported parameter types.");
                    continue;
                }
                return (Packet<?>) ctor.newInstance(args);
            } catch (Exception e) {
                debug("Ctor invocation failed: " + e);
                lastFailure = e;
            }
        }
        if (lastFailure != null) {
            throw lastFailure;
        }
        return null;
    }

    private static Object[] buildConstructorArgs(Class<?>[] parameterTypes, double x, double y, double z, float yaw, float pitch, boolean onGround) {
        Object[] args = new Object[parameterTypes.length];
        double[] doubleValues = new double[] {x, y, z, y, z};
        float[] floatValues = new float[] {yaw, pitch, yaw};
        boolean[] booleanValues = new boolean[] {onGround, false};
        int doubleIndex = 0;
        int floatIndex = 0;
        int booleanIndex = 0;

        for (int i = 0; i < parameterTypes.length; i++) {
            Class<?> type = parameterTypes[i];
            if (type == double.class || type == Double.class) {
                args[i] = doubleValues[Math.min(doubleIndex, doubleValues.length - 1)];
                doubleIndex++;
            } else if (type == float.class || type == Float.class) {
                args[i] = floatValues[Math.min(floatIndex, floatValues.length - 1)];
                floatIndex++;
            } else if (type == boolean.class || type == Boolean.class) {
                args[i] = booleanValues[Math.min(booleanIndex, booleanValues.length - 1)];
                booleanIndex++;
            } else if (type == int.class || type == Integer.class) {
                args[i] = 0;
            } else if (type == long.class || type == Long.class) {
                args[i] = 0L;
            } else if (!type.isPrimitive()) {
                args[i] = null;
            } else {
                return null; // Unknown primitive type, give up on this constructor
            }
        }
        return args;
    }

    private static String describeConstructors(Class<?>[] candidates) {
        return Arrays.stream(candidates)
            .map(clazz -> clazz.getSimpleName() + Arrays.stream(clazz.getDeclaredConstructors())
                .map(ctor -> "[" + ctor.getParameterCount() + ": " + Arrays.stream(ctor.getParameterTypes())
                    .map(Class::getSimpleName)
                    .collect(Collectors.joining(",")) + "]")
                .collect(Collectors.joining(" ")))
            .collect(Collectors.joining(" | "));
    }

    private static void debug(String message) {
        if (DEBUG) {
            System.out.println("[AutoDropDebug] " + message);
        }
    }

    private static String describeItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return "empty";
        }
        return Registries.ITEM.getId(stack.getItem()) + " x" + stack.getCount();
    }
}
