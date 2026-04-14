package com.autodrop;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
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
                                String remaining = builder.getRemaining();
                                int lastSpaceIndex = remaining.lastIndexOf(' ');
                                String query;
                                final com.mojang.brigadier.suggestion.SuggestionsBuilder finalBuilder;
                                
                                if (lastSpaceIndex >= 0) {
                                    // multiple items, suggest for the last word
                                    query = remaining.substring(lastSpaceIndex + 1).toLowerCase();
                                    finalBuilder = builder.createOffset(builder.getStart() + lastSpaceIndex + 1);
                                } else {
                                    // first item
                                    query = remaining.toLowerCase();
                                    finalBuilder = builder;
                                }
                                
                                final String finalQuery = query;

                                Registries.ITEM.getIds().stream()
                                    .map(id -> new ItemSuggestion(id.toString()))
                                    .filter(s -> s.matches(finalQuery))
                                    .sorted((a, b) -> compareSuggestions(a, b, finalQuery))
                                    .forEach(s -> {
                                        finalBuilder.suggest(s.fullId);
                                        if (!s.simpleName.equals(s.fullId)) {
                                            finalBuilder.suggest(s.simpleName);
                                        }
                                    });
                                
                                return finalBuilder.buildFuture();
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
                                         ", DropFullStack=" + ConfigManager.getConfig().dropFullStack +
                                         ", Humanizer=" + ConfigManager.getConfig().humanizerEnabled +
                                         ", HumanizerDelayMs=" + ConfigManager.getConfig().humanizerDelayMs));
                            return 1;
                        })
                        .then(ClientCommandManager.literal("timing")
                            .then(ClientCommandManager.literal("immediate")
                                .executes(ctx -> {
                                    ConfigManager.getConfig().timing = AutoDropConfig.DropTiming.IMMEDIATE;
                                    ConfigManager.saveConfig();
                                    ctx.getSource().sendFeedback(Text.of("§6[AutoDrop] §rTiming set to IMMEDIATE"));
                                    return 1;
                                }))
                            .then(ClientCommandManager.literal("next_tick")
                                .executes(ctx -> {
                                    ConfigManager.getConfig().timing = AutoDropConfig.DropTiming.NEXT_TICK;
                                    ConfigManager.saveConfig();
                                    ctx.getSource().sendFeedback(Text.of("§6[AutoDrop] §rTiming set to NEXT_TICK"));
                                    return 1;
                                }))
                            .then(ClientCommandManager.literal("delayed")
                                .executes(ctx -> {
                                    ConfigManager.getConfig().timing = AutoDropConfig.DropTiming.DELAYED;
                                    ConfigManager.saveConfig();
                                    ctx.getSource().sendFeedback(Text.of("§6[AutoDrop] §rTiming set to DELAYED"));
                                    return 1;
                                })))
                        .then(ClientCommandManager.literal("fullstack")
                            .then(ClientCommandManager.argument("value", BoolArgumentType.bool())
                                .executes(ctx -> {
                                    boolean val = BoolArgumentType.getBool(ctx, "value");
                                    ConfigManager.getConfig().dropFullStack = val;
                                    ConfigManager.saveConfig();
                                    ctx.getSource().sendFeedback(Text.of("§6[AutoDrop] §rDrop Full Stack: " + val));
                                    return 1;
                                })))
                        .then(ClientCommandManager.literal("humanizer")
                            .then(ClientCommandManager.argument("value", BoolArgumentType.bool())
                                .executes(ctx -> {
                                    boolean val = BoolArgumentType.getBool(ctx, "value");
                                    ConfigManager.getConfig().humanizerEnabled = val;
                                    ConfigManager.saveConfig();
                                    ctx.getSource().sendFeedback(Text.of("§6[AutoDrop] §rHumanizer: " + val));
                                    return 1;
                                })))
                        .then(ClientCommandManager.literal("humanizer_delay")
                            .then(ClientCommandManager.argument("ms", IntegerArgumentType.integer(0, 5000))
                                .executes(ctx -> {
                                    int ms = IntegerArgumentType.getInteger(ctx, "ms");
                                    ConfigManager.getConfig().humanizerDelayMs = ms;
                                    ConfigManager.saveConfig();
                                    ctx.getSource().sendFeedback(Text.of("§6[AutoDrop] §rHumanizer Delay: " + ms + "ms"));
                                    return 1;
                                })))
                        .then(ClientCommandManager.literal("direction")
                            .then(ClientCommandManager.literal("front")
                                .executes(ctx -> {
                                    ConfigManager.getConfig().direction = AutoDropConfig.DropDirection.FRONT;
                                    ConfigManager.saveConfig();
                                    ctx.getSource().sendFeedback(Text.of("§6[AutoDrop] §rDrop Direction: FRONT"));
                                    return 1;
                                }))
                            .then(ClientCommandManager.literal("back")
                                .executes(ctx -> {
                                    ConfigManager.getConfig().direction = AutoDropConfig.DropDirection.BACK;
                                    ConfigManager.saveConfig();
                                    ctx.getSource().sendFeedback(Text.of("§6[AutoDrop] §rDrop Direction: BACK"));
                                    return 1;
                                }))
                            .then(ClientCommandManager.literal("left")
                                .executes(ctx -> {
                                    ConfigManager.getConfig().direction = AutoDropConfig.DropDirection.LEFT;
                                    ConfigManager.saveConfig();
                                    ctx.getSource().sendFeedback(Text.of("§6[AutoDrop] §rDrop Direction: LEFT"));
                                    return 1;
                                }))
                            .then(ClientCommandManager.literal("right")
                                .executes(ctx -> {
                                    ConfigManager.getConfig().direction = AutoDropConfig.DropDirection.RIGHT;
                                    ConfigManager.saveConfig();
                                    ctx.getSource().sendFeedback(Text.of("§6[AutoDrop] §rDrop Direction: RIGHT"));
                                    return 1;
                                }))))
            );
        });
    }

    private static int compareSuggestions(ItemSuggestion a, ItemSuggestion b, String query) {
        String q = query.toLowerCase();

        boolean aExact = a.lowerSimple.equals(q);
        boolean bExact = b.lowerSimple.equals(q);
        if (aExact != bExact) return aExact ? -1 : 1;

        boolean aStarts = a.lowerSimple.startsWith(q);
        boolean bStarts = b.lowerSimple.startsWith(q);
        if (aStarts != bStarts) return aStarts ? -1 : 1;

        int underscoreCompare = Integer.compare(a.underscoreCount(), b.underscoreCount());
        if (underscoreCompare != 0) return underscoreCompare;

        return Integer.compare(a.simpleName.length(), b.simpleName.length());
    }

    private static class ItemSuggestion {
        final String fullId;
        final String simpleName;
        final String lowerFull;
        final String lowerSimple;

        ItemSuggestion(String fullId) {
            this.fullId = fullId;
            this.simpleName = fullId.contains(":") ? fullId.substring(fullId.indexOf(":") + 1) : fullId;
            this.lowerFull = this.fullId.toLowerCase();
            this.lowerSimple = this.simpleName.toLowerCase();
        }

        boolean matches(String query) {
            if (query.isEmpty()) return true;
            return lowerFull.contains(query) || lowerSimple.contains(query) || lowerSimple.startsWith(query);
        }

        int underscoreCount() {
            return (int) this.simpleName.chars().filter(c -> c == '_').count();
        }
    }
}

