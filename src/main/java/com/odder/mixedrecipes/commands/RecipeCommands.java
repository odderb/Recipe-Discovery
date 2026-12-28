package com.odder.mixedrecipes.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.odder.mixedrecipes.attachment.Attachments;
import com.odder.mixedrecipes.recipe.RecipeUtilities;
import com.odder.mixedrecipes.recipe.index.ServerIndex;
import com.odder.mixedrecipes.unlocks.UnlockTracker;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.item.ItemArgument;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.ToIntBiFunction;
import java.util.stream.Collectors;

public class RecipeCommands {
    /** How many alternatives of one input {@code /recipe check} names before summarizing the rest. */
    private static final int MAX_LISTED_ALTERNATIVES = 3;

    private static final DynamicCommandExceptionType UNKNOWN_RECIPE = new DynamicCommandExceptionType(
            id -> Component.translatable("mixedrecipes.command.unknown_recipe", String.valueOf(id)));
    private static final DynamicCommandExceptionType NO_RECIPES_FOR_ITEM = new DynamicCommandExceptionType(
            item -> Component.translatable("mixedrecipes.command.no_recipes_for_item", item));

    private static final SuggestionProvider<CommandSourceStack> RECIPE_IDS =
            (ctx, builder) -> SharedSuggestionProvider.suggestResource(index().getRecipeIds(), builder);

    @SubscribeEvent
    private static void onRegisterCommands(RegisterCommandsEvent ev) {
        registerCommands(ev.getDispatcher(), ev.getBuildContext());
    }

    private static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext buildContext) {
        dispatcher.register(Commands.literal("recipe")
                .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("wipe").then(Commands.argument("players", EntityArgument.players()).executes(RecipeCommands::wipe)))
                .then(Commands.literal("unlock").then(selection(buildContext, UnlockTracker.INSTANCE::unlock, "mixedrecipes.command.unlocked")))
                .then(Commands.literal("lock").then(selection(buildContext, UnlockTracker.INSTANCE::lock, "mixedrecipes.command.locked")))
                .then(Commands.literal("info").then(Commands.argument("player", EntityArgument.player()).executes(RecipeCommands::info)))
                .then(Commands.literal("check").then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("recipe", ResourceLocationArgument.id()).suggests(RECIPE_IDS).executes(RecipeCommands::check))))
        );
    }

    private interface RecipeSelector {
        Collection<ResourceLocation> select(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException;
    }

    /** {@code <players> (recipe <id> | item <item> | all)}, applying {@code action} to each player. */
    private static ArgumentBuilder<CommandSourceStack, ?> selection(
            CommandBuildContext buildContext, ToIntBiFunction<ServerPlayer, Collection<ResourceLocation>> action, String resultKey) {
        return Commands.argument("players", EntityArgument.players())
                .then(Commands.literal("recipe").then(Commands.argument("recipe", ResourceLocationArgument.id()).suggests(RECIPE_IDS)
                        .executes(ctx -> apply(ctx, RecipeCommands::selectRecipe, action, resultKey))))
                .then(Commands.literal("item").then(Commands.argument("item", ItemArgument.item(buildContext))
                        .executes(ctx -> apply(ctx, RecipeCommands::selectItem, action, resultKey))))
                .then(Commands.literal("all")
                        .executes(ctx -> apply(ctx, c -> index().getRecipeIds(), action, resultKey)));
    }

    private static int apply(CommandContext<CommandSourceStack> ctx, RecipeSelector selector,
                             ToIntBiFunction<ServerPlayer, Collection<ResourceLocation>> action, String resultKey) throws CommandSyntaxException {
        Collection<ServerPlayer> targets = EntityArgument.getPlayers(ctx, "players");
        Collection<ResourceLocation> recipes = selector.select(ctx);

        int total = 0;
        for (ServerPlayer player : targets) {
            total += action.applyAsInt(player, recipes);
        }

        int changed = total;
        ctx.getSource().sendSuccess(() -> Component.translatable(resultKey, changed, targets.size()), true);
        return changed;
    }

    private static Collection<ResourceLocation> selectRecipe(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ResourceLocation id = ResourceLocationArgument.getId(ctx, "recipe");
        if (!index().contains(id)) throw UNKNOWN_RECIPE.create(id);
        return List.of(id);
    }

    /** Every recipe that makes the item. */
    private static Collection<ResourceLocation> selectItem(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Item item = ItemArgument.getItem(ctx, "item").getItem();
        ServerIndex index = index();
        List<ResourceLocation> recipes = index.getRecipeIds().stream()
                .filter(id -> index.getOutputs(id).contains(item))
                .toList();
        if (recipes.isEmpty()) throw NO_RECIPES_FOR_ITEM.create(item.getDescription());
        return recipes;
    }

    private static int wipe(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Collection<ServerPlayer> targets = EntityArgument.getPlayers(ctx, "players");

        for (ServerPlayer player : targets) {
            var recipes = RecipeUtilities.getRecipes(player.server.getRecipeManager(), player.recipeBook.known);
            player.resetRecipes(recipes);

            player.setData(Attachments.UNLOCKED_RECIPES, new HashSet<>());
            player.setData(Attachments.SEEN_ITEMS, new HashSet<>());
            player.setData(Attachments.UNVIEWED_RECIPES, new HashSet<>());

            UnlockTracker.INSTANCE.initializeForPlayer(player);
        }

        ctx.getSource().sendSuccess(() -> Component.translatable("mixedrecipes.command.wiped", targets.size()), true);

        return targets.size();
    }

    private static int info(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(ctx, "player");
        Set<ResourceLocation> known = index().getRecipeIds();
        long unlocked = player.getData(Attachments.UNLOCKED_RECIPES).stream().filter(known::contains).count();
        int unviewed = player.getData(Attachments.UNVIEWED_RECIPES).size();
        int seen = player.getData(Attachments.SEEN_ITEMS).size();

        ctx.getSource().sendSuccess(() -> Component.translatable("mixedrecipes.command.info",
                player.getDisplayName(), unlocked, known.size(), unviewed, seen), false);
        return (int) unlocked;
    }

    private static int check(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(ctx, "player");
        ResourceLocation id = ResourceLocationArgument.getId(ctx, "recipe");
        ServerIndex index = index();
        if (!index.contains(id)) throw UNKNOWN_RECIPE.create(id);

        boolean unlocked = player.getData(Attachments.UNLOCKED_RECIPES).contains(id);
        String stateKey = index.getDefaultUnlocks().contains(id) ? "mixedrecipes.command.check.default"
                : unlocked ? "mixedrecipes.command.check.unlocked"
                : "mixedrecipes.command.check.locked";

        Set<Item> seen = player.getData(Attachments.SEEN_ITEMS).stream().map(Holder::value).collect(Collectors.toSet());
        List<List<Item>> inputs = index.getInputs(id);
        long discovered = inputs.stream().filter(oneOf -> oneOf.stream().anyMatch(seen::contains)).count();

        MutableComponent message = Component.translatable("mixedrecipes.command.check", id.toString(), player.getDisplayName(),
                Component.translatable(stateKey).withStyle(unlocked ? ChatFormatting.GREEN : ChatFormatting.RED));
        message.append("\n").append(Component.translatable("mixedrecipes.command.check.inputs", discovered, inputs.size()));
        for (List<Item> oneOf : inputs) {
            boolean met = oneOf.stream().anyMatch(seen::contains);
            message.append("\n ")
                    .append(Component.literal(met ? "\u2714 " : "\u2718 ").withStyle(met ? ChatFormatting.GREEN : ChatFormatting.RED))
                    .append(describe(oneOf, seen));
        }

        ctx.getSource().sendSuccess(() -> message, false);
        return unlocked ? 1 : 0;
    }

    /** Names an input's items, seen ones first, summarizing past {@link #MAX_LISTED_ALTERNATIVES}. */
    private static Component describe(List<Item> oneOf, Set<Item> seen) {
        List<Item> ordered = oneOf.stream().sorted((a, b) -> Boolean.compare(seen.contains(b), seen.contains(a))).toList();
        MutableComponent text = Component.empty();
        for (int i = 0; i < Math.min(ordered.size(), MAX_LISTED_ALTERNATIVES); i++) {
            if (i > 0) text.append(", ");
            Item item = ordered.get(i);
            text.append(item.getDescription().copy().withStyle(seen.contains(item) ? ChatFormatting.WHITE : ChatFormatting.GRAY));
        }
        if (ordered.size() > MAX_LISTED_ALTERNATIVES) {
            text.append(Component.translatable("mixedrecipes.command.check.more", ordered.size() - MAX_LISTED_ALTERNATIVES).withStyle(ChatFormatting.GRAY));
        }
        return text;
    }

    private static ServerIndex index() {
        return UnlockTracker.INSTANCE.index();
    }
}
