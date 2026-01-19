package com.autodrop;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.minecraft.command.CommandSource;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public class CommandSuggestions {

    public static void register() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(
                ClientCommandManager.literal("dropitem")
                    .then(ClientCommandManager.literal("mode")
                        .then(ClientCommandManager.literal("on")
                            .executes(ctx -> {
                                AutoDropManager.getInstance().setEnabled(true);
                                ctx.getSource().sendFeedback(Text.of("§6[AutoDrop] §rEnabled"));
                                return 1;
                            }))
                        .then(ClientCommandManager.literal("off")
                            .executes(ctx -> {
                                AutoDropManager.getInstance().setEnabled(false);
                                ctx.getSource().sendFeedback(Text.of("§6[AutoDrop] §rDisabled"));
                                return 1;
                            })))
                    .then(ClientCommandManager.literal("items")
                        .executes(ctx -> {
                            ctx.getSource().sendFeedback(Text.of("§6[AutoDrop] §rDrop List: " + String.join(", ", AutoDropManager.getInstance().getDropList())));
                            return 1;
                        })
                        .then(ClientCommandManager.argument("item", StringArgumentType.greedyString())
                            .suggests((ctx, builder) -> {
                                String remaining = builder.getRemaining().toLowerCase();
                                return CommandSource.suggestMatching(
                                    Registries.ITEM.getIds().stream()
                                        .map(Identifier::toString)
                                        .filter(id -> id.contains(remaining)),
                                    builder
                                );
                            })
                            .executes(ctx -> {
                                String itemInput = StringArgumentType.getString(ctx, "item");
                                String[] items = itemInput.split("\\s+");
                                
                                for (String itemId : items) {
                                    if (!itemId.contains(":")) {
                                        itemId = "minecraft:" + itemId;
                                    }
                                    
                                    if (Registries.ITEM.containsId(Identifier.of(itemId))) {
                                        AutoDropManager manager = AutoDropManager.getInstance();
                                        if (manager.getDropList().contains(itemId)) {
                                            manager.removeItem(itemId);
                                            ctx.getSource().sendFeedback(Text.of("§6[AutoDrop] §rRemoved " + itemId));
                                        } else {
                                            manager.addItem(itemId);
                                            ctx.getSource().sendFeedback(Text.of("§6[AutoDrop] §rAdded " + itemId));
                                        }
                                    } else {
                                        ctx.getSource().sendFeedback(Text.of("§6[AutoDrop] §rInvalid Item ID: " + itemId));
                                    }
                                }
                                return 1;
                            })))
                    .then(ClientCommandManager.literal("clear")
                        .executes(ctx -> {
                            AutoDropManager.getInstance().clearItems();
                            ctx.getSource().sendFeedback(Text.of("§6[AutoDrop] §rDrop List Cleared"));
                            return 1;
                        }))
                    .then(ClientCommandManager.literal("settings")
                        .executes(ctx -> {
                            ctx.getSource().sendFeedback(Text.of("§6[AutoDrop] §rSettings: Enabled=" + AutoDropManager.getInstance().isEnabled() +
                                         ", Timing=" + ConfigManager.getConfig().timing + 
                                         ", DropFullStack=" + ConfigManager.getConfig().dropFullStack));
                            return 1;
                        }))
            );
        });
    }
}
