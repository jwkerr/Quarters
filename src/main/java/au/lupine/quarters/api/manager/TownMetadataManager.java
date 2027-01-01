package au.lupine.quarters.api.manager;

import au.lupine.quarters.object.base.MetadataManager;
import au.lupine.quarters.Quarters;
import au.lupine.quarters.object.entity.Quarter;
import au.lupine.quarters.object.metadata.QuarterListDataField;
import com.palmergames.bukkit.towny.TownyAPI;
import com.palmergames.bukkit.towny.object.Resident;
import com.palmergames.bukkit.towny.object.Town;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

public final class TownMetadataManager extends MetadataManager<Town> {

    private static TownMetadataManager instance;

    public static final String QUARTER_LIST_KEY = METADATA_PREFIX + "quarter_list";
    public static final String DEFAULT_SELL_PRICE_KEY = METADATA_PREFIX + "default_sell_price";
    public static final String DEFAULT_RENT_PRICE_KEY = METADATA_PREFIX + "default_rent_price";
    public static final String SELL_ON_DELETE_KEY = METADATA_PREFIX + "sell_on_delete";
    public static final String RESIDENT_PERMISSION_DELAY_ENABLED_KEY = METADATA_PREFIX + "resident_permission_delay_enabled";
    public static final String QUARTER_TRUSTED_KEY = METADATA_PREFIX + "quarter_trusted";

    private TownMetadataManager() {}

    public static TownMetadataManager getInstance() {
        if (instance == null) instance = new TownMetadataManager();
        return instance;
    }

    public void setQuarterList(@NotNull Town town, List<Quarter> value) {
        setMetadataAsQuarterList(town, QUARTER_LIST_KEY, value);
    }

    public List<Quarter> getQuarterList(@NotNull Town town) {
        return getMetadataAsQuarterList(town, QUARTER_LIST_KEY);
    }

    public void setDefaultSellPrice(@NotNull Town town, Double value) {
        setMetadataAsDecimal(town, DEFAULT_SELL_PRICE_KEY, value);
    }

    public Double getDefaultSellPrice(@NotNull Town town) {
        return getMetadataAsDecimal(town, DEFAULT_SELL_PRICE_KEY, 0.0D);
    }

    public void setDefaultRentPrice(@NotNull Town town, Double value) {
        setMetadataAsDecimal(town, DEFAULT_RENT_PRICE_KEY, value);
    }

    public Double getDefaultRentPrice(@NotNull Town town) {
        return getMetadataAsDecimal(town, DEFAULT_RENT_PRICE_KEY, 0.0D);
    }

    public void setSellOnDelete(@NotNull Town town, boolean value) {
        setMetadataAsBoolean(town, SELL_ON_DELETE_KEY, value);
    }

    public Boolean getSellOnDelete(@NotNull Town town) {
        return getMetadataAsBoolean(town, SELL_ON_DELETE_KEY);
    }

    public void setResidentPermissionDelayEnabled(@NotNull Town town, boolean value) {
        setMetadataAsBoolean(town, RESIDENT_PERMISSION_DELAY_ENABLED_KEY, value);
    }

    public boolean isResidentPermissionDelayEnabled(@NotNull Town town) {
        return getMetadataAsBoolean(town, RESIDENT_PERMISSION_DELAY_ENABLED_KEY);
    }

    public @NotNull List<UUID> getQuarterTrusted(@NotNull Town town) {
        String value = getMetadataAsString(town, QUARTER_TRUSTED_KEY, "");
        if (value.isEmpty()) return new ArrayList<>();
        return new ArrayList<>(Arrays.stream(value.split(",")).map(UUID::fromString).toList());
    }

    public void setQuarterTrusted(@NotNull Town town, @NotNull List<UUID> trusted) {
        setMetadataAsString(town, QUARTER_TRUSTED_KEY,
                String.join(",", trusted.stream().map(UUID::toString).toList()));
    }

    public boolean isQuarterTrusted(@NotNull Town town, @NotNull UUID uuid) {
        if (Quarters.getInstance().config().quarters.townTrustResidentsOnly) {
            Resident resident = TownyAPI.getInstance().getResident(uuid);
            if (resident == null || !town.hasResident(resident)) return false;
        }
        return getQuarterTrusted(town).contains(uuid);
    }

    private void setMetadataAsQuarterList(@NotNull Town town, @NotNull String key, List<Quarter> value) {
        QuarterListDataField qldf = new QuarterListDataField(key, value);
        town.addMetaData(qldf);
    }

    private @NotNull List<Quarter> getMetadataAsQuarterList(@NotNull Town town, @NotNull String key) {
        QuarterListDataField qldf = (QuarterListDataField) town.getMetadata(key);
        if (qldf == null) return new CopyOnWriteArrayList<>();

        List<Quarter> quarters = qldf.getValue();
        return quarters == null ? new CopyOnWriteArrayList<>() : quarters;
    }
}
