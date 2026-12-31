package au.lupine.quarters.command.quarters.method;

import au.lupine.quarters.api.QuartersMessaging;
import au.lupine.quarters.api.manager.QuarterManager;
import au.lupine.quarters.object.base.CommandMethod;
import au.lupine.quarters.object.entity.Quarter;
import au.lupine.quarters.object.exception.CommandMethodException;
import au.lupine.quarters.object.wrapper.Pair;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.palmergames.bukkit.towny.TownyAPI;
import com.palmergames.bukkit.towny.TownyEconomyHandler;
import com.palmergames.bukkit.towny.object.Town;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.translation.Argument;
import org.bukkit.entity.Player;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class ListMethod extends CommandMethod {
    private static final int QUARTERS_PER_PAGE = 10;

    public enum Sort {
        ALL, FORSALE, EMBASSY, CREATED, NAME, RENT, CUBOIDS, VOLUME
    }

    public ListMethod() {
        super("list", "quarters.command.quarters.list");
    }

    @Override
    public @NotNull LiteralArgumentBuilder<CommandSourceStack> build() {
        return super.build()
                .then(Commands.literal("by").then(Commands.argument("filter", StringArgumentType.word())
                        .suggests((context, builder) -> suggestStrings(builder, java.util.Arrays.stream(Sort.values())
                                .map(value -> value.name().toLowerCase(java.util.Locale.ROOT)).toArray(String[]::new)))
                        .executes(context -> run(context.getSource(), () -> show(context.getSource(),
                                parseSort(context.getArgument("filter", String.class)), null, 1)))
                        .then(Commands.argument("town", StringArgumentType.word())
                                .suggests((context, builder) -> suggestTownNames(builder))
                                .executes(context -> run(context.getSource(), () -> show(context.getSource(),
                                        parseSort(context.getArgument("filter", String.class)), context.getArgument("town", String.class), 1)))
                                .then(Commands.argument("page", IntegerArgumentType.integer(1))
                                        .executes(context -> run(context.getSource(), () -> show(context.getSource(),
                                                parseSort(context.getArgument("filter", String.class)), context.getArgument("town", String.class),
                                                IntegerArgumentType.getInteger(context, "page"))))))))
                .then(Commands.argument("town", StringArgumentType.word())
                .suggests((context, builder) -> suggestTownNames(builder))
                .executes(context -> run(context.getSource(), () -> show(context.getSource(), Sort.ALL, context.getArgument("town", String.class), 1)))
                .then(Commands.argument("page", IntegerArgumentType.integer(1))
                        .executes(context -> run(context.getSource(), () -> show(context.getSource(),
                                Sort.ALL, context.getArgument("town", String.class), IntegerArgumentType.getInteger(context, "page"))))));
    }

    @Override
    public void execute(@NotNull CommandSourceStack source) {
        show(source, Sort.ALL, null, 1);
    }

    public void show(@NotNull CommandSourceStack source, @NotNull Sort sort, @Nullable String townName, int page) {
        Player player = getSenderAsPlayerOrThrow(source);
        Town town = townName == null ? TownyAPI.getInstance().getTown(player.getLocation()) : TownyAPI.getInstance().getTown(townName);
        if (town == null) {
            if (townName == null) throw new CommandMethodException("quarters.command.quarters.list.not_standing_in_town");
            throw new CommandMethodException("quarters.command.quarters.list.town_not_found", Argument.string("name", townName));
        }

        List<Quarter> quarters = QuarterManager.getInstance().getQuarters(town).stream()
                .filter(quarter -> switch (sort) {
                    case FORSALE -> quarter.isForSale();
                    case EMBASSY -> quarter.isEmbassy();
                    case RENT -> quarter.isForRent();
                    default -> true;
                })
                .sorted(comparator(sort))
                .toList();
        if (quarters.isEmpty()) throw new CommandMethodException("quarters.command.quarters.list.no_quarters",
                Argument.string("town", town.getName()), Argument.string("filter", sort.name().toLowerCase(java.util.Locale.ROOT)));

        int pages = (quarters.size() + QUARTERS_PER_PAGE - 1) / QUARTERS_PER_PAGE;
        if (page > pages) throw new CommandMethodException("quarters.command.quarters.list.exceeded_pages",
                Argument.numeric("current_page", page), Argument.numeric("max_page", pages));

        Component header = Component.translatable("quarters.command.quarters.list.title",
                        TextColor.color(QuartersMessaging.PLUGIN_COLOUR.getRGB()), Argument.string("town", town.getName()),
                        Argument.string("filter", sort.name().toLowerCase(java.util.Locale.ROOT)))
                .append(Component.text(" (" + quarters.size() + ")", NamedTextColor.GRAY))
                .appendSpace().append(Component.translatable("quarters.command.quarters.list.page", NamedTextColor.GRAY,
                        Argument.numeric("current_page", page), Argument.numeric("max_page", pages)));

        List<Pair<String, Component>> entries = new ArrayList<>();
        int first = (page - 1) * QUARTERS_PER_PAGE;
        for (Quarter quarter : quarters.subList(first, Math.min(first + QUARTERS_PER_PAGE, quarters.size()))) {
            Location location = quarter.getAnchor() == null ? quarter.getFirstCornerOfFirstCuboid() : quarter.getAnchor();
            Component entry = Component.text(quarter.getName(), TextColor.color(quarter.getDisplayColour().getRGB()))
                    .hoverEvent(Component.translatable("quarters.command.quarters.list.quarter.hover", NamedTextColor.GRAY))
                    .clickEvent(ClickEvent.runCommand("/quarters:q here " + quarter.getUUID()));
            if (quarter.isEmbassy()) entry = entry.appendSpace()
                    .append(Component.text("[", NamedTextColor.DARK_GRAY))
                    .append(Component.translatable("quarters.command.quarters.here.label.embassy", NamedTextColor.AQUA))
                    .append(Component.text("]", NamedTextColor.DARK_GRAY));
            Component metric = metric(sort, quarter);
            if (!metric.equals(Component.empty())) entry = entry.append(Component.text(" - ", NamedTextColor.DARK_GRAY)).append(metric);
            entry = entry.append(Component.text(" [", NamedTextColor.DARK_GRAY))
                    .append(QuartersMessaging.getLocationComponent(location)
                            .hoverEvent(Component.translatable("quarters.command.quarters.list.location.hover", NamedTextColor.GRAY))
                            .clickEvent(ClickEvent.copyToClipboard(location.getBlockX() + " " + location.getBlockY() + " " + location.getBlockZ())))
                    .append(Component.text("]", NamedTextColor.DARK_GRAY));
            entries.add(Pair.of(null, entry));
        }

        String path = sort == Sort.ALL ? "/quarters:q list " : "/quarters:q list by " + sort.name().toLowerCase(java.util.Locale.ROOT) + " ";
        Component navigation = Component.empty();
        if (page > 1) navigation = navigation.append(Component.translatable("quarters.command.quarters.list.previous", NamedTextColor.YELLOW)
                .clickEvent(ClickEvent.runCommand(path + town.getName() + " " + (page - 1))));
        if (page > 1 && page < pages) navigation = navigation.append(Component.text(" | ", NamedTextColor.DARK_GRAY));
        if (page < pages) navigation = navigation.append(Component.translatable("quarters.command.quarters.list.next", NamedTextColor.YELLOW)
                .clickEvent(ClickEvent.runCommand(path + town.getName() + " " + (page + 1))));
        if (!navigation.equals(Component.empty())) entries.add(Pair.of(null, navigation));

        QuartersMessaging.sendComponent(player, QuartersMessaging.getListComponent(header, entries, null));
    }

    private Sort parseSort(String value) {
        try {
            return Sort.valueOf(value.toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new CommandMethodException("quarters.command.quarters.list.invalid_filter");
        }
    }

    private java.util.concurrent.CompletableFuture<com.mojang.brigadier.suggestion.Suggestions> suggestTownNames(
            com.mojang.brigadier.suggestion.SuggestionsBuilder builder) {
        return suggestStrings(builder, TownyAPI.getInstance().getTowns().stream().map(Town::getName).toArray(String[]::new));
    }

    private Comparator<Quarter> comparator(Sort sort) {
        Comparator<Quarter> byName = Comparator.comparing(Quarter::getName, String.CASE_INSENSITIVE_ORDER);
        Comparator<Quarter> primary = switch (sort) {
            case FORSALE -> Comparator.comparingDouble(Quarter::getPrice);
            case RENT -> Comparator.comparingDouble(Quarter::getRentPrice);
            case CREATED -> Comparator.comparingLong(Quarter::getRegistered);
            case CUBOIDS -> Comparator.comparingInt(quarter -> quarter.getCuboids().size());
            case VOLUME -> Comparator.comparingInt(Quarter::getVolume);
            default -> byName;
        };
        return primary.thenComparing(byName).thenComparing(Quarter::getUUID);
    }

    private Component metric(Sort sort, Quarter quarter) {
        return switch (sort) {
            case FORSALE -> price(quarter.getPrice())
                    .hoverEvent(Component.translatable("quarters.command.quarters.list.price.hover", NamedTextColor.GRAY))
                    .clickEvent(ClickEvent.runCommand("/quarters:q claim " + quarter.getUUID()));
            case RENT -> price(quarter.getRentPrice());
            case CUBOIDS -> Component.translatable("quarters.command.quarters.here.stats.cuboids", NamedTextColor.GRAY)
                    .append(Component.text(": " + quarter.getCuboids().size(), NamedTextColor.GRAY));
            case VOLUME -> Component.translatable("quarters.command.quarters.here.stats.volume", NamedTextColor.GRAY)
                    .append(Component.text(": ", NamedTextColor.GRAY))
                    .append(Component.translatable("quarters.command.quarters.here.stats.volume.value", NamedTextColor.GRAY,
                            Argument.string("volume", Integer.toString(quarter.getVolume()))));
            case CREATED -> Component.text(new java.text.SimpleDateFormat("yyyy-MM-dd").format(new java.util.Date(quarter.getRegistered())), NamedTextColor.GRAY);
            default -> Component.empty();
        };
    }

    private Component price(double amount) {
        return amount == 0
                ? Component.translatable("quarters.command.quarters.here.price.free", NamedTextColor.GREEN)
                : Component.text(TownyEconomyHandler.getFormattedBalance(amount), NamedTextColor.GREEN);
    }
}
