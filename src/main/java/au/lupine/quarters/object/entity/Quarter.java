package au.lupine.quarters.object.entity;

import au.lupine.quarters.Quarters;
import au.lupine.quarters.api.QuartersMessaging;
import au.lupine.quarters.api.event.lifecycle.QuarterDeleteEvent;
import au.lupine.quarters.api.event.lifecycle.QuarterPreDeleteEvent;
import au.lupine.quarters.api.manager.*;
import au.lupine.quarters.object.state.ActionType;
import au.lupine.quarters.object.state.FlagType;
import au.lupine.quarters.object.state.QuarterDeleteCause;
import au.lupine.quarters.object.wrapper.QuarterPermissions;
import com.palmergames.bukkit.towny.TownyAPI;
import com.palmergames.bukkit.towny.object.Nation;
import com.palmergames.bukkit.towny.object.Resident;
import com.palmergames.bukkit.towny.object.Town;
import com.palmergames.bukkit.towny.object.TownyObject;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.awt.*;
import java.util.*;
import java.util.List;

public class Quarter extends TownyObject {

    private Town town;
    private List<Cuboid> cuboids;
    private final UUID creator;
    private UUID uuid = UUID.randomUUID();
    private long registered = System.currentTimeMillis();
    private UUID owner;
    private List<UUID> trusted = new ArrayList<>();
    private Double price;
    private Double rentPrice;
    private UUID unclaimedRentOwner;
    private Double unclaimedRentPrice;
    private Double unclaimedRentTax;
    private boolean isEmbassy = false;
    // Defaults to false so quarters saved before this setting was added remain glow-visible.
    private boolean hideFromGlow;
    private Long claimedAt;
    private Color colour = createInitialColour();
    private final QuarterPermissions permissions = new QuarterPermissions();
    private Location anchor;
    private Set<FlagType> flags = EnumSet.noneOf(FlagType.class);

    public Quarter(@NotNull Town town, @NotNull List<Cuboid> cuboids, @Nullable UUID creator) {
        super(createRandomName());

        this.town = town;
        this.cuboids = cuboids;
        this.creator = creator;

        Resident resident = getCreatorResident();
        if (resident == null) return;

        if (Quarters.getInstance().config().quarters.defaultQuarterColour.enabled && resident.hasPermissionNode("quarters.bypass_default_colour")) colour = createRandomColour();

        for (Map.Entry<FlagType, Boolean> entry : Quarters.getInstance().config().quarters.defaultFlags.entrySet()) {
            if (Boolean.TRUE.equals(entry.getValue()) && isFlagAllowed(entry.getKey())) flags.add(entry.getKey());
        }
    }

    /**
     * This constructor is EXCLUSIVELY for internal use when porting legacy quarters
     */
    @ApiStatus.Internal
    public Quarter(Town town, List<Cuboid> cuboids, UUID uuid, long registered, UUID owner, List<UUID> trusted, Double price, boolean isEmbassy, Long claimedAt, Color colour) {
        super(createRandomName());

        this.town = town;
        this.cuboids = cuboids;
        this.creator = null;
        this.uuid = uuid;
        this.registered = registered;
        this.owner = owner;
        this.trusted = trusted;
        this.price = price;
        this.isEmbassy = isEmbassy;
        this.claimedAt = claimedAt;
        this.colour = colour;
    }

    /**
     * This method must be called to save the quarter's instance to metadata after any change
     * The only exception is when using the {@link #delete(CommandSender, QuarterDeleteCause)} method, that will save itself
     */
    @Override
    public void save() {
        QuarterManager qm = QuarterManager.getInstance();

        List<Quarter> quarters = qm.getQuarters(town);
        quarters.remove(this);
        quarters.add(this);

        qm.setQuarters(town, quarters);
    }

    /**
     * Permanently delete this quarter from the town's metadata
     * @param sender The person who caused/requested to delete the quarter. Null if no person was involved, e.g. unclaiming the plot.
     * @param cause The cause of deleting the quarter.
     * @return True if the deletion was successful.
     */
    public boolean delete(@Nullable CommandSender sender, @NotNull QuarterDeleteCause cause) {
        QuarterManager qm = QuarterManager.getInstance();

        List<Quarter> quarters = qm.getQuarters(town);
        if (!quarters.contains(this)) return false;

        QuarterPreDeleteEvent preDeleteEvent = new QuarterPreDeleteEvent(sender, this, cause);
        preDeleteEvent.callEvent();
        if (preDeleteEvent.isCancelled()) {
            String cancelMessage = preDeleteEvent.getCancelMessage();
            if (sender != null && cancelMessage != null) QuartersMessaging.sendErrorMessage(sender, cancelMessage);
            return false;
        }

        quarters.remove(this);
        qm.setQuarters(town, quarters);

        QuarterDeleteEvent postDeleteEvent = new QuarterDeleteEvent(sender, cause, owner, getOwnerResident(), town);
        postDeleteEvent.callEvent();
        return true;
    }

    /**
     * @return An int representing the total number of blocks inside this quarter
     */
    public int getVolume() {
        int volume = 0;

        for (Cuboid cuboid : cuboids) {
            volume = volume + cuboid.getVolume();
        }

        return volume;
    }

    /**
     * @return True if the specified player is in this quarter's town and is established enough to receive Quarters resident permissions
     */
    public boolean isPlayerInTown(@NotNull Player player) {
        if (!town.hasResident(player)) return false;

        TownMetadataManager townMetadata = TownMetadataManager.getInstance();
        long delaySeconds = Math.max(Quarters.getInstance().config().quarters.residentPermissionDelaySeconds, 0);
        if (!townMetadata.isResidentPermissionDelayEnabled(town) || delaySeconds == 0) return true;

        Resident resident = TownyAPI.getInstance().getResident(player);
        if (resident == null) return false;

        long delayMillis = delaySeconds * 1000L;
        long joinedTownAt = resident.getJoinedTownAt();
        return joinedTownAt <= System.currentTimeMillis() - delayMillis;
    }

    /**
     * @return True if the player has town-level Quarters editing access
     */
    public boolean canManageTownQuarters(@NotNull Player player) {
        return TownMetadataManager.getInstance().isQuarterTrusted(town, player.getUniqueId()) || isPlayerInTown(player);
    }

    /**
     * @return True if the specified location is within this quarter's {@link org.bukkit.util.BoundingBox}
     */
    public boolean isLocationInsideBounds(@NotNull Location location) {
        for (Cuboid cuboid : cuboids) {
            if (cuboid.isLocationInsideBounds(location)) return true;
        }

        return false;
    }

    public List<Player> getPlayersInsideBounds() {
        List<Player> players = new ArrayList<>();

        for (Cuboid cuboid : cuboids) {
            players.addAll(cuboid.getPlayersInsideBounds());
        }

        return players;
    }

    /**
     * @return True if the specified player owns this quarter or has {@link #isLandlord(Player) landlord} permissions
     */
    public boolean hasBasicCommandPermissions(@NotNull Player player) {
        if (isPlayerOwner(player)) return true;

        return isLandlord(player);
    }

    /**
     * @return True if the specified player is in this quarter's town and is a mayor or has the landlord permission node
     */
    public boolean isLandlord(@NotNull Player player) {
        UUID uuid = player.getUniqueId();

        if (TownMetadataManager.getInstance().isQuarterTrusted(town, uuid)) return true;

        if (town.getMayor().getUUID().equals(uuid)) return true;

        Resident resident = TownyAPI.getInstance().getResident(player);
        if (!town.hasResident(resident)) return false;

        return player.hasPermission("quarters.landlord");
    }

    /**
     * @return True if the quarter's price is not null
     */
    public boolean isForSale() {
        return price != null;
    }

    /**
     * @return True if the quarter has a rent price set
     */
    public boolean isForRent() {
        return rentPrice != null;
    }

    public @NotNull Location getFirstCornerOfFirstCuboid() {
        return cuboids.getFirst().getCornerOne();
    }

    /**
     * @return The distance from the specified location, first from the {@link #anchor} if it is available, or else {@link #getFirstCornerOfFirstCuboid()}
     */
    public double getDistanceFrom(@NotNull Location location) {
        return anchor != null ? location.distance(anchor) : location.distance(getFirstCornerOfFirstCuboid());
    }

    public @Nullable Nation getNation() {
        return town.getNationOrNull();
    }

    /**
     * @return True if the quarter's owner is not null
     */
    public boolean hasOwner() {
        return getOwner() != null;
    }

    /**
     * Convenience method as resident equality check has quirks
     * @return True if the specified resident owns this quarter
     */
    public boolean isResidentOwner(@NotNull Resident resident) {
        return isOwner(resident.getUUID());
    }

    public boolean isPlayerOwner(@NotNull OfflinePlayer player) {
        return isOwner(player.getUniqueId());
    }

    public boolean isOwner(@NotNull UUID uuid) {
        if (owner == null) return false;
        return owner.equals(uuid);
    }

    /**
     * @param type The Towny action type to check
     * @param resident The resident you would like to test permissions of
     * @return True if the resident can perform the specified action
     */
    public boolean testPermission(@NotNull ActionType type, @NotNull Resident resident) {
        if (isResidentOwner(resident)) return true;

        boolean hasPermission = getPermissions().testPermission(type, resident, this);

        boolean isQuarterTrusted = getTrustedResidents().contains(resident);
        boolean isTownTrusted = town.hasTrustedResident(resident);

        if (!hasFlag(FlagType.VAULT)) {
            return hasPermission || isQuarterTrusted || isTownTrusted;
        }

        if (!hasPermission) return false;

        ConfigManager config = Quarters.getInstance().config();

        return resident.hasPermissionNode("quarters.access_vaults")
                || (config.quarters.vaultSettings.mayorsCanAccess && town.getMayor().equals(resident))
                || (config.quarters.vaultSettings.quarterTrustedCanAccess && isQuarterTrusted)
                || (config.quarters.vaultSettings.townTrustedCanAccess && isTownTrusted);
    }

    public boolean intersectsWith(@NotNull BoundingBox bounding) {
        for (Cuboid cuboid : cuboids) {
            if (cuboid.intersectsWith(bounding)) return true;
        }

        return false;
    }

    /**
     * Evicts the owner of the quarter.
     */
    public void evictOwner() {
        setOwner(null);
        save();
    }

    /**
     * Removes the owner while retaining their rent obligation until the next Towny new-day cycle.
     */
    public void unclaimOwner() {
        if (owner != null && rentPrice != null && rentPrice > 0) {
            unclaimedRentOwner = owner;
            unclaimedRentPrice = rentPrice;
            unclaimedRentTax = null;
        }

        evictOwner();
    }

    public boolean hasUnclaimedRent() {
        return unclaimedRentOwner != null && unclaimedRentPrice != null && unclaimedRentPrice > 0;
    }

    public boolean hasUnclaimedRentFor(@NotNull Resident resident) {
        return hasUnclaimedRent() && unclaimedRentOwner.equals(resident.getUUID());
    }

    public @Nullable Resident getUnclaimedRentOwner() {
        return unclaimedRentOwner == null ? null : TownyAPI.getInstance().getResident(unclaimedRentOwner);
    }

    public double getUnclaimedRentPrice() {
        return unclaimedRentPrice == null ? 0 : unclaimedRentPrice;
    }

    public double getUnclaimedRentTax() {
        return unclaimedRentTax == null ? 0 : unclaimedRentTax;
    }

    public boolean hasUnclaimedRentDebt() {
        return hasUnclaimedRent() && unclaimedRentTax != null;
    }

    public void markUnclaimedRentDue(double tax) {
        unclaimedRentTax = tax;
        save();
    }

    public void clearUnclaimedRent() {
        unclaimedRentOwner = null;
        unclaimedRentPrice = null;
        unclaimedRentTax = null;
    }

    public @Nullable Cuboid getCuboidAtPlayer(@NotNull Player player) {
        for (Cuboid cuboid : cuboids) {
            if (cuboid.getPlayersInsideBounds().contains(player)) return cuboid;
        }

        return null;
    }

    /**
     * Method used to set this quarter's price to the default if both the town has sell on delete enabled, and it is not already for sale
     */
    public void setPriceToDefaultIfApplicable() {
        TownMetadataManager tmm = TownMetadataManager.getInstance();
        if (tmm.getSellOnDelete(town) && price == null) setPrice(tmm.getDefaultSellPrice(town));
    }

    /**
     * @return The town that this quarter is located in
     */
    public @NotNull Town getTown() {
        return town;
    }

    /**
     * Moves this quarter to another town. Used when Towny merges the quarter's town into another town.
     */
    public void moveToTown(@NotNull Town town) {
        this.town = town;
    }

    public void setCuboids(List<Cuboid> cuboids) {
        this.cuboids = cuboids;
    }

    /**
     * @return A list of the cuboids within this quarter
     */
    public List<Cuboid> getCuboids() {
        return this.cuboids;
    }

    public UUID getCreator() {
        return creator;
    }

    public @Nullable Resident getCreatorResident() {
        if (creator == null) return null;
        return TownyAPI.getInstance().getResident(creator);
    }

    /**
     * @return A unique ID for this quarter, this will not change across restarts
     */
    public @NotNull UUID getUUID() {
        return uuid;
    }

    /**
     * @return A long representing when the quarter was created
     */
    public long getRegistered() {
        return registered;
    }

    public void setOwner(@Nullable UUID uuid) {
        this.owner = uuid;

        if (owner == null) {
            this.claimedAt = null;
        } else {
            this.claimedAt = System.currentTimeMillis();
        }
    }

    /**
     * @return The quarter owner's UUID
     */
    public @Nullable UUID getOwner() {
        if (owner != null && getOwnerResident() == null) {
            // Owner is no longer a resident, delete them from the quarter's data
            setPriceToDefaultIfApplicable();
            evictOwner();
        }

        return owner;
    }

    /**
     * @return Gets the quarter owner as a {@link Resident}, if you want to change the owner use the {@link #setOwner(UUID)} method
     */
    public @Nullable Resident getOwnerResident() {
        if (owner == null) return null;
        return TownyAPI.getInstance().getResident(owner);
    }

    public void setTrusted(@NotNull List<UUID> trusted) {
        this.trusted = trusted;
    }

    /**
     * @return A list of trusted residents' UUIDs
     */
    public List<UUID> getTrusted() {
        if (trusted.removeIf(uuid -> TownyAPI.getInstance().getResident(uuid) == null)) // Delete any trusted that may no longer exist to prevent invalid state
            save();

        return trusted;
    }

    /**
     * @return A list of all the trusted residents in this quarter
     */
    public List<Resident> getTrustedResidents() {
        List<Resident> trustedResidents = new ArrayList<>();

        for (UUID trustedUUID : getTrusted()) {
            trustedResidents.add(TownyAPI.getInstance().getResident(trustedUUID));
        }

        return trustedResidents;
    }

    public void setPrice(@Nullable Double price) {
        this.price = price;
    }

    /**
     * @return The current sale price or null if it is not for sale
     */
    public @Nullable Double getPrice() {
        return price;
    }

    public void setRentPrice(@Nullable Double rentPrice) {
        this.rentPrice = rentPrice;
    }

    /**
     * @return The current rent price or null if rent is not set
     */
    public @Nullable Double getRentPrice() {
        return rentPrice;
    }

    /**
     * Changing this to false will remove the current owner if they are not part of the quarter's town
     *
     * @param isEmbassy A boolean representing the state you want the embassy status to be in
     */
    public void setEmbassy(boolean isEmbassy) {
        this.isEmbassy = isEmbassy;

        Resident owner = getOwnerResident();
        if (owner != null && owner.getTownOrNull() != town) setOwner(null);
    }

    /**
     * Gets this quarter's embassy status
     * As opposed to how Towny handles embassies, embassy is a separate setting.
     * Being an embassy allows for certain conditions outside just ownership when not in the quarter's town
     *
     * @return A boolean representing whether the quarter is an embassy
     */
    public boolean isEmbassy() {
        return isEmbassy;
    }

    /**
     * Sets whether this quarter is hidden from players using selection glow. Hidden quarters still
     * render as normal outlines when they are in a player's line of sight.
     *
     * @param hideFromGlow whether selection glow should be disabled for this quarter
     */
    public void setHideFromGlow(boolean hideFromGlow) {
        this.hideFromGlow = hideFromGlow;
    }

    /**
     * @return True if this quarter may be rendered with a player's selection glow enabled
     */
    public boolean isGlowVisible() {
        return !hideFromGlow;
    }

    public void setClaimedAt(@Nullable Long claimedAt) {
        this.claimedAt = claimedAt;
    }

    /**
     * @return A Long representing when ownership of a quarter last changed
     */
    public @Nullable Long getClaimedAt() {
        return claimedAt;
    }

    public void setColour(@NotNull Color colour) {
        this.colour = colour;
    }

    public @NotNull Color getColour() {
        return colour;
    }

    public @NotNull Color getDisplayColour() {
        ConfigManager.PvpQuarterColour pvpColour = Quarters.getInstance().config().quarters.pvpSettings.pvpQuarterColour;
        if (hasFlag(FlagType.PVP) && pvpColour.enabled) return new Color(pvpColour.red, pvpColour.green, pvpColour.blue);
        return getColour();
    }

    public @NotNull QuarterPermissions getPermissions() {
        return permissions;
    }

    public void setAnchor(Location anchor) {
        this.anchor = anchor;
    }

    public @Nullable Location getAnchor() {
        return anchor;
    }

    public void setFlag(@NotNull FlagType flag, boolean enabled) {
        if (enabled) {
            ensureFlags().add(flag);
        } else {
            ensureFlags().remove(flag);
        }
    }

    /**
     * @return If a quarter contains a flag and if the flag is allowed to be functional or toggled
     */
    public boolean hasFlag(@NotNull FlagType flag) {
        return ensureFlags().contains(flag) && isFlagAllowed(flag);
    }

    public boolean hasStoredFlag(@NotNull FlagType flag) {
        return ensureFlags().contains(flag);
    }

    /**
     * @return If a flag is allowed to be functional or toggled
     */
    public boolean isFlagAllowed(@NotNull FlagType flag) {
        return Boolean.TRUE.equals(Quarters.getInstance().config().quarters.allowedFlags.get(flag));
    }

    private @NotNull Set<FlagType> ensureFlags() {
        if (flags == null) flags = EnumSet.noneOf(FlagType.class);
        return flags;
    }

    // Constructor methods

    private static @NotNull Color createRandomColour() {
        Random random = new Random();
        return new Color(random.nextInt(256), random.nextInt(256), random.nextInt(256));
    }

    private static @NotNull Color createInitialColour() {
        ConfigManager.QuarterColour colour = Quarters.getInstance().config().quarters.defaultQuarterColour;
        if (!colour.enabled) return createRandomColour();
        return new Color(colour.red, colour.green, colour.blue);
    }

    private static @NotNull String createRandomName() {
        List<String> adjectives = Quarters.getInstance().config().quarters.nameAdjectives;
        List<String> nouns = Quarters.getInstance().config().quarters.nameNouns;

        Random random = new Random();
        String adjective = adjectives.get(random.nextInt(adjectives.size()));
        String noun = nouns.get(random.nextInt(nouns.size()));

        return adjective + " " + noun;
    }

    // Object implementation

    /**
     * @return True if the specified quarter's UUID is equal to this quarter's UUID
     */
    @Override
    public boolean equals(Object object) {
        if (!(object instanceof Quarter quarter)) return false;
        return uuid.equals(quarter.getUUID());
    }

    // TownyObject implementation

    @Override
    public boolean exists() {
        return false;
    }

    @Override
    public String getFormattedName() {
        return getName();
    }
}
