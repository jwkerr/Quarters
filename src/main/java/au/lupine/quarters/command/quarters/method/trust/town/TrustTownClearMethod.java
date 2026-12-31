package au.lupine.quarters.command.quarters.method.trust.town;

import au.lupine.quarters.api.QuartersMessaging;
import au.lupine.quarters.api.manager.TownMetadataManager;
import au.lupine.quarters.object.base.CommandMethod;
import au.lupine.quarters.object.exception.CommandMethodException;
import com.palmergames.bukkit.towny.TownyAPI;
import com.palmergames.bukkit.towny.object.Resident;
import com.palmergames.bukkit.towny.object.Town;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public final class TrustTownClearMethod extends CommandMethod {
    public TrustTownClearMethod() { super("clear", "quarters.command.quarters.trust.town.clear"); }

    @Override
    public void execute(@NotNull CommandSourceStack source) {
        Player player = getSenderAsPlayerOrThrow(source);
        Resident actor = TownyAPI.getInstance().getResident(player);
        Town town = getCommandTown(player);
        if (town == null || !town.getMayor().getUUID().equals(player.getUniqueId())
                && !(actor != null && town.hasResident(actor) && player.hasPermission("quarters.landlord"))
                && !TownMetadataManager.getInstance().isQuarterTrusted(town, player.getUniqueId()))
            throw new CommandMethodException("quarters.command.feedback.no_action_permission");
        TownMetadataManager.getInstance().setQuarterTrusted(town, List.of());
        QuartersMessaging.sendSuccessMessage(player, "quarters.command.quarters.trust.town.feedback.cleared");
        QuartersMessaging.sendCommandFeedbackToTown(town, player, "quarters.command.quarters.trust.town.clear.feedback.town", player.getLocation());
    }
}
