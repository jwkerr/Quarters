package au.lupine.quarters.command.quarters.method;

import au.lupine.quarters.api.QuartersMessaging;
import au.lupine.quarters.api.manager.QuarterManager;
import au.lupine.quarters.object.base.CommandMethod;
import au.lupine.quarters.object.entity.Quarter;
import au.lupine.quarters.object.exception.CommandMethodException;
import au.lupine.quarters.object.state.ListSortType;
import au.lupine.quarters.object.wrapper.Pair;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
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
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

public final class ListMethod extends CommandMethod {

    // TODO: Rewrite this whole class, it was made on a sloppy and quick way
    // Can be improved later on

    private static final int QUARTERS_PER_PAGE = 10;

    public ListMethod() {
        super("list", "quarters.command.quarters.list");
    }

    @Override
    public @NotNull LiteralArgumentBuilder<CommandSourceStack> build() {
        return super.build()
                .then(Commands.literal("by").then(suggestSortTypes()))
                .then(townArgument(context -> ListSortType.ALL));
    }

    @Override
    public void execute(@NotNull CommandSourceStack source) {
        show(source, ListSortType.ALL, null, 1);
    }

    private @NotNull RequiredArgumentBuilder<CommandSourceStack, String> suggestSortTypes() {
        return Commands.argument("filter", StringArgumentType.word())
                .suggests((context, builder) -> suggestFilters(builder))
                .executes(context -> run(context.getSource(), () ->
                        show(context.getSource(), getListSortType(context), null, 1)))
                .then(Commands.literal("page").then(Commands.argument("page", IntegerArgumentType.integer(1))
                        .executes(context -> run(context.getSource(), () ->
                                show(context.getSource(), getListSortType(context), null, IntegerArgumentType.getInteger(context, "page"))))))
                .then(townArgument(this::getListSortType));
    }

    private @NotNull RequiredArgumentBuilder<CommandSourceStack, String> townArgument(@NotNull Function<CommandContext<CommandSourceStack>, ListSortType> sort) {
        return Commands.argument("town", StringArgumentType.word())
                .suggests((context, builder) -> suggestTownNames(builder))
                .executes(context -> run(context.getSource(), () ->
                        show(context.getSource(), sort.apply(context), StringArgumentType.getString(context, "town"), 1)))
                .then(pageArgument(sort));
    }

    private @NotNull RequiredArgumentBuilder<CommandSourceStack, Integer> pageArgument(@NotNull Function<CommandContext<CommandSourceStack>, ListSortType> sort) {
        return Commands.argument("page", IntegerArgumentType.integer(1))
                .executes(context -> run(context.getSource(), () ->
                        show(context.getSource(), sort.apply(context), StringArgumentType.getString(context, "town"), IntegerArgumentType.getInteger(context, "page"))));
    }

    private @NotNull ListSortType getListSortType(@NotNull CommandContext<CommandSourceStack> context) {
        return ListSortType.parse(StringArgumentType.getString(context, "filter"));
    }

    private @NotNull CompletableFuture<Suggestions> suggestFilters(@NotNull SuggestionsBuilder builder) {
        return suggestStrings(builder, Arrays.stream(ListSortType.values()).map(ListSortType::getId).toArray(String[]::new));
    }

    private @NotNull CompletableFuture<Suggestions> suggestTownNames(@NotNull SuggestionsBuilder builder) {
        return suggestStrings(builder, TownyAPI.getInstance().getTowns().stream().map(Town::getName).toArray(String[]::new));
    }

    private void show(@NotNull CommandSourceStack source, @NotNull ListSortType sort, @Nullable String townName, int page) {
        Player player = getSenderAsPlayerOrThrow(source);
        Town town = sort == ListSortType.OWNED && townName == null ? null : resolveTown(player, townName);
        List<Quarter> quarters = getQuarters(player, town, sort);

        int pages = getPageCount(quarters.size());
        validatePage(page, pages);

        Component header = createHeader(town, sort, quarters.size(), page, pages);
        List<Pair<String, Component>> entries = new ArrayList<>();

        for (Quarter quarter : getPage(quarters, page)) {
            entries.add(Pair.of(null, createEntry(quarter, sort)));
        }

        if (pages > 1) {
            entries.add(Pair.of(null, createNavigation(town, sort, page, pages)));
        }

        QuartersMessaging.sendComponent(player, QuartersMessaging.getListComponent(header, entries, null));
    }

    private @NotNull Town resolveTown(@NotNull Player player, @Nullable String townName) {
        TownyAPI api = TownyAPI.getInstance();
        Town town = townName == null ? api.getTown(player.getLocation()) : api.getTown(townName);

        if (town != null) return town;
        if (townName == null) throw new CommandMethodException("quarters.command.quarters.list.not_standing_in_town");

        throw new CommandMethodException("quarters.command.quarters.list.town_not_found", Argument.string("name", townName));
    }

    private @NotNull List<Quarter> getQuarters(@NotNull Player player, @Nullable Town town, @NotNull ListSortType sort) {
        List<Quarter> source = sort == ListSortType.OWNED
                ? QuarterManager.getInstance().getQuarters(player)
                : QuarterManager.getInstance().getQuarters(java.util.Objects.requireNonNull(town));
        List<Quarter> quarters = source
                .stream()
                .filter(quarter -> town == null || quarter.getTown().equals(town))
                .filter(sort.getFilter())
                .sorted(sort.getComparator())
                .toList();

        if (quarters.isEmpty()) {
            if (town == null) throw new CommandMethodException("quarters.command.quarters.list.no_owned_quarters");
            throw new CommandMethodException("quarters.command.quarters.list.no_quarters", Argument.string("town", town.getName()), Argument.string("filter", sort.getId()));
        }

        return quarters;
    }

    private int getPageCount(int size) {
        return (size + QUARTERS_PER_PAGE - 1) / QUARTERS_PER_PAGE;
    }

    private void validatePage(int page, int pages) {
        if (page < 1 || page > pages) {
            throw new CommandMethodException("quarters.command.quarters.list.exceeded_pages", Argument.numeric("current_page", page), Argument.numeric("max_page", pages));
        }
    }

    private @NotNull List<Quarter> getPage(@NotNull List<Quarter> quarters, int page) {
        int first = (page - 1) * QUARTERS_PER_PAGE;
        int last = Math.min(first + QUARTERS_PER_PAGE, quarters.size());

        return quarters.subList(first, last);
    }

    private @NotNull Component createHeader(@Nullable Town town, @NotNull ListSortType sort, int total, int page, int pages) {
        Component title = sort == ListSortType.OWNED
                ? Component.translatable("quarters.command.quarters.list.owned.title",
                        TextColor.color(QuartersMessaging.PLUGIN_COLOUR.getRGB()))
                        .append(town == null ? Component.empty() : Component.text(" - " + town.getName(), NamedTextColor.GRAY))
                : Component.translatable("quarters.command.quarters.list.title",
                        TextColor.color(QuartersMessaging.PLUGIN_COLOUR.getRGB()),
                        Argument.string("town", town.getName()),
                        Argument.string("filter", sort.getId())
                );

        // Don't need to add the count of quarters if there is only 1
        if (total > 1) title = title.append(Component.text(" (" + total + ")", NamedTextColor.GRAY));

        // Don't need to add page count if there is only 1 page
        if (pages > 1) title = title
                .appendSpace()
                .append(Component.translatable("quarters.command.quarters.list.page",
                        NamedTextColor.GRAY,
                        Argument.numeric("current_page", page),
                        Argument.numeric("max_page", pages)
                ));

        return title;
    }

    private @NotNull Component createEntry(@NotNull Quarter quarter, @NotNull ListSortType sort) {
        Component entry = Component.text(quarter.getName(), TextColor.color(quarter.getDisplayColour().getRGB()))
                .hoverEvent(translate("quarter.hover", NamedTextColor.GRAY))
                .clickEvent(ClickEvent.runCommand("/quarters:q here " + quarter.getUUID()));

        if (quarter.isEmbassy())
            entry = entry.appendSpace().append(bracket(Component.translatable(
                    "quarters.command.quarters.here.label.embassy",
                    NamedTextColor.AQUA
            )));

        if (sort == ListSortType.OWNED) {
            entry = entry.append(Component.text(" - ", NamedTextColor.DARK_GRAY))
                    .append(Component.text(quarter.getTown().getName(), NamedTextColor.GRAY)
                            .clickEvent(ClickEvent.runCommand("/towny:town " + quarter.getTown().getName())));
        }

        Component metric = createMetric(quarter, sort);

        if (!metric.equals(Component.empty()))
            entry = entry.append(Component.text(" - ", NamedTextColor.DARK_GRAY)).append(metric);

        return entry.appendSpace().append(createLocation(quarter));
    }

    private @NotNull Component createLocation(@NotNull Quarter quarter) {
        Location location = quarter.getAnchor() == null ? quarter.getFirstCornerOfFirstCuboid() : quarter.getAnchor();
        String coordinates = String.format("%d %d %d", location.getBlockX(), location.getBlockY(), location.getBlockZ());

        return bracket(QuartersMessaging.getLocationComponent(location)
                .hoverEvent(translate("location.hover", NamedTextColor.GRAY))
                .clickEvent(ClickEvent.copyToClipboard(coordinates))
        );
    }

    private @NotNull Component createMetric(@NotNull Quarter quarter, @NotNull ListSortType sort) {
        return switch (sort) {
            case FORSALE -> createPrice(quarter.getPrice())
                    .hoverEvent(translate("price.hover", NamedTextColor.GRAY))
                    .clickEvent(ClickEvent.runCommand("/quarters:q claim " + quarter.getUUID()));
            case RENT -> createPrice(quarter.getRentPrice());
            case CUBOIDS -> Component.translatable("quarters.command.quarters.here.stats.cuboids", NamedTextColor.GRAY)
                    .append(Component.text(": " + quarter.getCuboids().size(), NamedTextColor.GRAY));
            case VOLUME -> Component.translatable("quarters.command.quarters.here.stats.volume", NamedTextColor.GRAY)
                    .append(Component.text(": ", NamedTextColor.GRAY))
                    .append(Component.translatable(
                            "quarters.command.quarters.here.stats.volume.value",
                            NamedTextColor.GRAY,
                            Argument.string("volume", Integer.toString(quarter.getVolume()))
                    ));
            case CREATED -> Component.text(
                    DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(quarter.getRegistered())),
                    NamedTextColor.GRAY
            );

            default -> Component.empty();
        };
    }

    private @NotNull Component createPrice(@Nullable Double amount) {
        if (amount == null) return Component.empty();

        return amount == 0
                ? Component.translatable(
                "quarters.command.quarters.here.price.free",
                NamedTextColor.GREEN
        )
                : Component.text(
                TownyEconomyHandler.getFormattedBalance(amount),
                NamedTextColor.GREEN
        );
    }

    private @NotNull Component createNavigation(@Nullable Town town, @NotNull ListSortType sort, int page, int pages) {
        Component navigation = Component.empty();

        if (page > 1) {
            navigation = navigation.append(
                    createNavigationButton("previous", town, sort, page - 1)
            );
        }

        if (page > 1 && page < pages) {
            navigation = navigation.append(
                    Component.text(" | ", NamedTextColor.DARK_GRAY)
            );
        }

        if (page < pages) {
            navigation = navigation.append(
                    createNavigationButton("next", town, sort, page + 1)
            );
        }

        return navigation;
    }

    private @NotNull Component createNavigationButton(@NotNull String key, @Nullable Town town, @NotNull ListSortType sort, int page) {
        String path = "/quarters:q list" + (sort == ListSortType.ALL ? "" : " by " + sort.getId());
        String command = town == null ? path + " page " + page : path + " " + town.getName() + " " + page;
        return translate(key, NamedTextColor.YELLOW).clickEvent(ClickEvent.runCommand(command));
    }

    private @NotNull Component translate(@NotNull String key, @NotNull TextColor color) {
        return Component.translatable("quarters.command.quarters.list." + key, color);
    }

    private @NotNull Component bracket(@NotNull Component component) {
        return Component.text("[", NamedTextColor.DARK_GRAY).append(component).append(Component.text("]", NamedTextColor.DARK_GRAY));
    }
}