package au.lupine.quarters.command.quarters.method.toggle;

import au.lupine.quarters.api.QuartersMessaging;
import au.lupine.quarters.object.base.CommandMethod;
import au.lupine.quarters.object.entity.Quarter;
import au.lupine.quarters.object.exception.CommandMethodException;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class ToggleEmbassyMethod extends CommandMethod {

    public ToggleEmbassyMethod() {
        super("embassy", "quarters.command.quarters.toggle.embassy", true);
    }

    @Override
    public void execute(@NotNull CommandSourceStack source) {
        Player player = getSenderAsPlayerOrThrow(source);
        Quarter quarter = getQuarterAtPlayerOrThrow(player);

        if (!quarter.canManageTownQuarters(player)) throw new CommandMethodException("quarters.command.feedback.quarter_not_part_of_your_town");

        quarter.setEmbassy(!quarter.isEmbassy());
        quarter.save();

        if (quarter.isEmbassy()) {
            QuartersMessaging.sendSuccessMessage(player, "quarters.command.quarters.toggle.embassy.feedback.enabled");
            QuartersMessaging.sendCommandFeedbackToTown(quarter.getTown(), player, "quarters.command.quarters.toggle.embassy.feedback.town.enabled", player.getLocation());
        } else {
            QuartersMessaging.sendSuccessMessage(player, "quarters.command.quarters.toggle.embassy.feedback.disabled");
            QuartersMessaging.sendCommandFeedbackToTown(quarter.getTown(), player, "quarters.command.quarters.toggle.embassy.feedback.town.disabled", player.getLocation());
        }
    }
}
