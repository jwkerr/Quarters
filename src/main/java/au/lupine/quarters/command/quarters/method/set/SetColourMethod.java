package au.lupine.quarters.command.quarters.method.set;

import au.lupine.quarters.api.QuartersMessaging;
import au.lupine.quarters.api.QuarterColours;
import au.lupine.quarters.object.base.CommandMethod;
import au.lupine.quarters.object.entity.Quarter;
import au.lupine.quarters.object.exception.CommandMethodException;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.awt.Color;
import java.util.Locale;

public final class SetColourMethod extends CommandMethod {
    public SetColourMethod() {
        super("colour", "quarters.command.quarters.set.colour");
    }

    @Override
    public @NotNull LiteralArgumentBuilder<CommandSourceStack> build() {
        return super.build()
                .then(Commands.argument("colour", StringArgumentType.word())
                        .suggests((context, builder) -> suggestStrings(builder, QuarterColours.COLOURS.keySet().toArray(String[]::new)))
                        .executes(context -> run(context.getSource(), () -> execute(context.getSource(), context.getArgument("colour", String.class)))));
    }

    @Override
    public void execute(@NotNull CommandSourceStack source) {
        throw new CommandMethodException("quarters.command.feedback.required_argument_missing");
    }

    private void execute(@NotNull CommandSourceStack source, @NotNull String colourName) {
        Color colour = QuarterColours.COLOURS.get(colourName.toLowerCase(Locale.ROOT));
        if (colour == null) throw new CommandMethodException("quarters.command.feedback.invalid_argument");

        setColour(source, colour);
    }

    private void setColour(@NotNull CommandSourceStack source, @NotNull Color colour) {
        Player player = getSenderAsPlayerOrThrow(source);
        Quarter quarter = getQuarterAtPlayerOrThrow(player);

        if (!quarter.hasBasicCommandPermissions(player)) throw new CommandMethodException("quarters.command.feedback.no_action_permission");

        quarter.setColour(colour);
        quarter.save();

        QuartersMessaging.sendSuccessMessage(player, "quarters.command.quarters.set.colour.feedback.success");
    }
}
