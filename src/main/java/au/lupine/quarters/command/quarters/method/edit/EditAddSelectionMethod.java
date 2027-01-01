package au.lupine.quarters.command.quarters.method.edit;

import au.lupine.quarters.Quarters;
import au.lupine.quarters.api.QuartersMessaging;
import au.lupine.quarters.api.manager.SelectionManager;
import au.lupine.quarters.object.base.CommandMethod;
import au.lupine.quarters.object.entity.Cuboid;
import au.lupine.quarters.object.entity.Quarter;
import au.lupine.quarters.object.exception.CommandMethodException;
import au.lupine.quarters.object.exception.MultiCommandMethodException;
import au.lupine.quarters.object.state.CuboidValidity;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.kyori.adventure.text.minimessage.tag.resolver.Formatter;
import net.kyori.adventure.text.minimessage.translation.Argument;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

public final class EditAddSelectionMethod extends CommandMethod {

    public EditAddSelectionMethod() {
        super("addselection", "quarters.command.quarters.edit.addselection", true);
    }

    @Override
    public void execute(@NotNull CommandSourceStack source) {
        Player player = getSenderAsPlayerOrThrow(source);
        Quarter quarter = getQuarterAtPlayerOrThrow(player);

        if (!quarter.canManageTownQuarters(player)) throw new CommandMethodException("quarters.command.feedback.quarter_not_part_of_your_town");

        SelectionManager sm = SelectionManager.getInstance();

        List<Cuboid> cuboids = sm.getCuboidsOrSelectionAsCuboid(player);
        if (cuboids.isEmpty()) throw new CommandMethodException("quarters.command.quarters.selection.feedback.none");

        List<CommandMethodException> validationErrors = new ArrayList<>();
        for (Cuboid cuboid : cuboids) {
            for (CuboidValidity validity : cuboid.checkValidity()) {
                switch (validity) {
                    case CONTAINS_WILDERNESS -> validationErrors.add(new CommandMethodException("quarters.command.quarters.edit.addselection.feedback.contains_wilderness"));
                    case INTERSECTS -> validationErrors.add(new CommandMethodException("quarters.command.quarters.edit.addselection.feedback.intersects"));
                    case SPANS_MULTIPLE_TOWNS -> validationErrors.add(new CommandMethodException("quarters.command.quarters.edit.addselection.feedback.spans_multiple_towns"));
                    case OUTSIDE_WORLD_BOUNDS -> validationErrors.add(new CommandMethodException("quarters.command.quarters.edit.addselection.feedback.outside_world_bounds"));
                    case TOO_LARGE -> validationErrors.add(new CommandMethodException("quarters.command.quarters.edit.addselection.feedback.too_large_cuboid"));
                    case VALID -> { }
                }
            }
        }

        List<Cuboid> currentCuboids = quarter.getCuboids();

        int maxCuboids = Quarters.getInstance().config().quarters.maxCuboidsPerQuarter;
        if (maxCuboids > -1 && cuboids.size() + currentCuboids.size() >= maxCuboids) {
            validationErrors.add(new CommandMethodException(
                    "quarters.command.quarters.edit.addselection.feedback.cuboid_limit",
                    Argument.string("max", Integer.toString(maxCuboids))
            ));
        }

        if (!validationErrors.isEmpty()) throw new MultiCommandMethodException(validationErrors);

        int addedCuboids = cuboids.size();
        cuboids.addAll(currentCuboids);
        quarter.setCuboids(cuboids);
        quarter.save();

        sm.clearSelection(player);
        sm.clearCuboids(player);

        QuartersMessaging.sendSuccessMessage(player, "quarters.command.quarters.edit.addselection.feedback.success");
        QuartersMessaging.sendCommandFeedbackToTown(
                quarter.getTown(),
                player,
                "quarters.command.quarters.edit.addselection.feedback.town",
                quarter.getFirstCornerOfFirstCuboid(),
                Argument.string("amount", Integer.toString(addedCuboids)),
                Argument.tagResolver(Formatter.booleanChoice("plural", addedCuboids == 1))
        );
    }
}
