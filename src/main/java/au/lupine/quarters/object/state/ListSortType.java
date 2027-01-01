package au.lupine.quarters.object.state;

import au.lupine.quarters.object.entity.Quarter;
import au.lupine.quarters.object.exception.CommandMethodException;
import org.jetbrains.annotations.NotNull;

import java.util.Comparator;
import java.util.Locale;
import java.util.function.Predicate;

public enum ListSortType {

    ALL(),
    OWNED(),
    FORSALE(Quarter::isForSale, Comparator.comparing(Quarter::getPrice, Comparator.nullsLast(Comparator.naturalOrder()))),
    EMBASSY(Quarter::isEmbassy),
    CREATED(Comparator.comparingLong(Quarter::getRegistered)),
    RENT(Quarter::isForRent, Comparator.comparing(Quarter::getRentPrice, Comparator.nullsLast(Comparator.naturalOrder()))),
    CUBOIDS(Comparator.comparingInt(quarter -> quarter.getCuboids().size())),
    VOLUME(Comparator.comparingInt(Quarter::getVolume));

    private final Predicate<Quarter> filter;
    private final Comparator<Quarter> comparator;

    /**
     * Lists all quarters sorted alphabetically by name.
     */
    ListSortType() {
        this(quarter -> true, Comparator.comparing(Quarter::getName, String.CASE_INSENSITIVE_ORDER));
    }

    /**
     * Lists quarters matching the provided filter, sorted alphabetically by name.
     * @param filter the predicate used to filter quarters
     */
    ListSortType(@NotNull Predicate<Quarter> filter) {
        this(filter, Comparator.comparing(Quarter::getName, String.CASE_INSENSITIVE_ORDER));
    }

    /**
     * Lists all quarters sorted using the provided comparator.
     * @param comparator the comparator used to sort quarters
     */
    ListSortType(@NotNull Comparator<Quarter> comparator) {
        this(quarter -> true, comparator);
    }

    /**
     * Lists quarters matching the provided filter, sorted using the provided comparator.
     * Quarters with equal comparison values are further sorted by name and UUID.
     * @param filter the predicate used to filter quarters
     * @param comparator the primary comparator used to sort quarters
     */
    ListSortType(@NotNull Predicate<Quarter> filter, @NotNull Comparator<Quarter> comparator) {
        this.filter = filter;
        this.comparator = comparator
                .thenComparing(Quarter::getName, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(Quarter::getUUID);
    }

    public @NotNull String getId() {
        return name().toLowerCase(Locale.ROOT);
    }

    public @NotNull Predicate<Quarter> getFilter() {
        return filter;
    }

    public @NotNull Comparator<Quarter> getComparator() {
        return comparator;
    }

    public static @NotNull ListSortType parse(@NotNull String value) {
        try {
            return valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new CommandMethodException("quarters.command.quarters.list.invalid_filter");
        }
    }

}
