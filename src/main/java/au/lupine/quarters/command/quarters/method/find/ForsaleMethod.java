package au.lupine.quarters.command.quarters.method.find;

import au.lupine.quarters.command.quarters.method.ListMethod;
import au.lupine.quarters.object.base.CommandMethod;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.palmergames.bukkit.towny.TownyAPI;
import com.palmergames.bukkit.towny.object.Town;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import org.jetbrains.annotations.NotNull;

/** Compatibility alias for /q list by forsale. */
public final class ForsaleMethod extends CommandMethod {
    public ForsaleMethod() {
        super("forsale", "quarters.command.quarters.find.forsale");
    }

    @Override
    public @NotNull LiteralArgumentBuilder<CommandSourceStack> build() {
        return super.build().then(Commands.argument("town", StringArgumentType.word())
                .suggests((context, builder) -> suggestStrings(builder, TownyAPI.getInstance().getTowns().stream()
                        .map(Town::getName).toArray(String[]::new)))
                .executes(context -> run(context.getSource(), () -> new ListMethod().show(context.getSource(),
                        ListMethod.Sort.FORSALE, context.getArgument("town", String.class), 1)))
                .then(Commands.argument("page", IntegerArgumentType.integer(1))
                        .executes(context -> run(context.getSource(), () -> new ListMethod().show(context.getSource(),
                                ListMethod.Sort.FORSALE, context.getArgument("town", String.class),
                                IntegerArgumentType.getInteger(context, "page"))))));
    }

    @Override
    public void execute(@NotNull CommandSourceStack source) {
        new ListMethod().show(source, ListMethod.Sort.FORSALE, null, 1);
    }
}
