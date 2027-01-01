package au.lupine.quarters.listener;

import au.lupine.quarters.Quarters;
import au.lupine.quarters.api.QuartersMessaging;
import au.lupine.quarters.api.event.notification.QuarterPreNotificationEvent;
import au.lupine.quarters.api.event.player.QuarterEnterEvent;
import au.lupine.quarters.api.event.player.QuarterExitEvent;
import au.lupine.quarters.api.manager.ConfigManager;
import au.lupine.quarters.api.manager.QuarterManager;
import au.lupine.quarters.api.manager.PvpGracePeriodManager;
import au.lupine.quarters.api.manager.ResidentMetadataManager;
import au.lupine.quarters.object.entity.Quarter;
import au.lupine.quarters.object.state.EntryNotificationType;
import au.lupine.quarters.object.state.FlagType;
import com.palmergames.bukkit.towny.TownyAPI;
import com.palmergames.bukkit.towny.TownyEconomyHandler;
import com.palmergames.bukkit.towny.object.Resident;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * This class handles the notifications that may appear when entering a quarter
 */
public class QuarterEntryListener implements Listener {

    private static final Map<UUID, Optional<Quarter>> QUARTER_PLAYER_IS_IN = new ConcurrentHashMap<>();

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        if (!event.hasChangedBlock()) return;

        Player player = event.getPlayer();

        Resident resident = TownyAPI.getInstance().getResident(player);
        if (resident == null) return;

        Location to = event.getTo();

        Quarter quarter = QuarterManager.getInstance().getQuarter(to);

        Optional<Quarter> previousQuarter = QUARTER_PLAYER_IS_IN.getOrDefault(player.getUniqueId(), Optional.empty());
        if (previousQuarter.isPresent() && !previousQuarter.get().equals(quarter)) {
            new QuarterExitEvent(player, resident, previousQuarter.get(), quarter, false).callEvent();
            PvpGracePeriodManager.getInstance().clear(player);
        }

        if (quarter != null && (previousQuarter.isEmpty() || !previousQuarter.get().equals(quarter))) {
            new QuarterEnterEvent(player, resident, quarter, previousQuarter.orElse(null), false).callEvent();
            startPvpGracePeriodIfApplicable(player, quarter);
            onQuarterEntry(quarter, resident);
        }

        QUARTER_PLAYER_IS_IN.put(player.getUniqueId(), Optional.ofNullable(quarter));
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) { // This listener is to prevent an alert when connecting inside a quarter
        Player player = event.getPlayer();
        Resident resident = TownyAPI.getInstance().getResident(player);
        if (resident == null) return;

        Quarter quarter = QuarterManager.getInstance().getQuarter(player.getLocation());

        if (quarter != null) {
            new QuarterEnterEvent(player, resident, quarter, null, true).callEvent();
            startPvpGracePeriodIfApplicable(player, quarter);
        }

        QUARTER_PLAYER_IS_IN.put(player.getUniqueId(), Optional.ofNullable(quarter));
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        Resident resident = TownyAPI.getInstance().getResident(player);
        if (resident == null) {
            QUARTER_PLAYER_IS_IN.remove(player.getUniqueId());
            return;
        }

        Optional<Quarter> quarter = QUARTER_PLAYER_IS_IN.getOrDefault(player.getUniqueId(), Optional.empty());
        if (quarter.isEmpty()) quarter = Optional.ofNullable(QuarterManager.getInstance().getQuarter(player.getLocation()));

        quarter.ifPresent(value -> new QuarterExitEvent(player, resident, value, null, true).callEvent());
        PvpGracePeriodManager.getInstance().clear(player);

        QUARTER_PLAYER_IS_IN.remove(player.getUniqueId());
    }

    private void startPvpGracePeriodIfApplicable(@NotNull Player player, @NotNull Quarter quarter) {
        if (!quarter.hasFlag(FlagType.PVP)) return;
        PvpGracePeriodManager.getInstance().start(player, quarter);
    }

    private void onQuarterEntry(@NotNull Quarter quarter, @NotNull Resident resident) {
        ConfigManager config = Quarters.getInstance().config();

        if (ResidentMetadataManager.getInstance().hasEntryNotifications(resident) && config.quarters.allowQuarterEntryNotifications)
            sendEntryNotification(quarter, resident);

    }

    private void sendEntryNotification(@NotNull Quarter quarter, @NotNull Resident resident) {
        List<Component> components = new ArrayList<>();

        Component name = Component.text(quarter.getName(), TextColor.color(quarter.getDisplayColour().getRGB())).clickEvent(ClickEvent.runCommand("/quarters:q here " + quarter.getUUID()));
        Component owner = quarter.hasOwner() ? ConfigManager.getFormattedName(quarter.getOwner(), Component.empty()) : Component.translatable("quarters.quarter.owner.unowned", NamedTextColor.GRAY);
        components.add(name);

        // Only show the name when the player has this enabled
        if (!ResidentMetadataManager.getInstance().hasEntryOnlyName(resident)) {
            components.add(owner);

            if (quarter.isForSale()) {
                Component price = QuartersMessaging.OPEN_SQUARE_BRACKET
                        .append(Component.text(TownyEconomyHandler.getFormattedBalance(quarter.getPrice()), NamedTextColor.GRAY))
                        .append(QuartersMessaging.CLOSED_SQUARE_BRACKET)
                        .hoverEvent(Component.translatable("quarters.quarter.price.hover.claim", NamedTextColor.GRAY))
                        .clickEvent(ClickEvent.runCommand("/quarters:q claim " + quarter.getUUID()));

                components.add(price);
            }

            if (quarter.hasFlag(FlagType.PVP)) components.add(Component.text("[" + FlagType.PVP.getCommonName() + "]", NamedTextColor.RED));
        }

        Player player = resident.getPlayer();
        if (player == null) return;

        EntryNotificationType notificationType = ResidentMetadataManager.getInstance().getEntryNotificationType(resident);

        QuarterPreNotificationEvent event = new QuarterPreNotificationEvent(player, resident, quarter, components, notificationType);
        event.callEvent();
        if (event.isCancelled()) {
            String cancelMessage = event.getCancelMessage();
            if (cancelMessage != null) player.sendMessage(Component.text(cancelMessage));
            return;
        }
        components = event.getNotifications();

        JoinConfiguration jc = JoinConfiguration.separator(Component.text(" - ", TextColor.color(QuartersMessaging.PLUGIN_COLOUR.getRGB())));
        Component notification = Component.join(jc, components);

        switch (event.getNotificationType()) {
            case ACTION_BAR -> player.sendActionBar(notification);
            case CHAT -> QuartersMessaging.sendMessage(player, notification);
        }
    }
}
