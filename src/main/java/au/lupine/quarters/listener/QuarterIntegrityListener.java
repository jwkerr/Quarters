package au.lupine.quarters.listener;

import au.lupine.quarters.Quarters;
import au.lupine.quarters.api.manager.QuarterManager;
import au.lupine.quarters.api.manager.TownMetadataManager;
import au.lupine.quarters.object.entity.Quarter;
import au.lupine.quarters.object.state.QuarterDeleteCause;
import com.palmergames.bukkit.towny.TownyMessaging;
import com.palmergames.bukkit.towny.event.TownRemoveResidentEvent;
import com.palmergames.bukkit.towny.event.DeletePlayerEvent;
import com.palmergames.bukkit.towny.TownyAPI;
import com.palmergames.bukkit.towny.event.plot.changeowner.PlotPreClaimEvent;
import com.palmergames.bukkit.towny.event.resident.NewResidentEvent;
import com.palmergames.bukkit.towny.event.town.TownUnclaimEvent;
import com.palmergames.bukkit.towny.object.Resident;
import com.palmergames.bukkit.towny.object.Town;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

/**
 * This class listens to events to clean up and maintain the integrity of quarters' internal state
 */
public class QuarterIntegrityListener implements Listener {

    @EventHandler
    public void onTownRemoveResident(@NotNull TownRemoveResidentEvent event) {
        Town town = event.getTown();
        Resident resident = event.getResident();

        if (Quarters.getInstance().config().quarters.townTrustResidentsOnly) {
            removeTownTrust(town, resident.getUUID());
        }

        for (Quarter quarter : QuarterManager.getInstance().getQuarters(town)) {
            if (quarter.isResidentOwner(resident) && !quarter.isEmbassy()) {
                // Remove their ownership if it's not an embassy
                quarter.evictOwner();
            }
        }
    }

    @EventHandler
    public void onResidentPurge(@NotNull DeletePlayerEvent event) {
        // TODO: This could possibly be a config later to let the server choose if they also want to purge quarter-town trusts.
        if (!Quarters.getInstance().config().quarters.townTrustResidentsOnly) return;
        for (Town town : TownyAPI.getInstance().getTowns()) removeTownTrust(town, event.getPlayerUUID());
    }

    private void removeTownTrust(@NotNull Town town, @NotNull UUID uuid) {
        TownMetadataManager manager = TownMetadataManager.getInstance();
        List<UUID> trusted = manager.getQuarterTrusted(town);
        if (trusted.remove(uuid)) manager.setQuarterTrusted(town, trusted);
    }

    @EventHandler
    public void onTownUnclaimTownBlock(@NotNull TownUnclaimEvent event) {
        Town town = event.getTown();
        if (town == null) return;

        for (Quarter quarter : QuarterManager.getInstance().getQuarters(event.getWorldCoord())) {
            quarter.delete(null, QuarterDeleteCause.PLOT_UNCLAIM); // The quarter now contains wilderness and should not exist
        }
    }

    @EventHandler
    public void onNewResident(@NotNull NewResidentEvent event) {
        UUID uuid = event.getResident().getUUID();

        for (Quarter quarter : QuarterManager.getInstance().getAllQuarters()) {
            boolean wasChanged = false;

            if (quarter.isOwner(uuid)) {
                quarter.setOwner(null);
                quarter.setPriceToDefaultIfApplicable();
                wasChanged = true;
            }

            List<UUID> trusted = quarter.getTrusted();
            if (trusted.remove(uuid)) {
                quarter.setTrusted(trusted);
                wasChanged = true;
            }

            if (wasChanged) quarter.save();
        }
    }

    @EventHandler
    public void onPlotPurchasedByPlayer(@NotNull PlotPreClaimEvent event) {
        Town town = event.getTownBlock().getTownOrNull();
        if (town == null) return;

        if (!QuarterManager.getInstance().hasQuarter(event.getTownBlock())) return;

        Resident resident = event.getNewResident();
        if (resident == null) return;

        TownyMessaging.sendErrorMsg(
                resident.getPlayer(),
                "The plot you are claiming contains regions from the plugin Quarters that may allow others to alter the plot"
        );
    }
}
