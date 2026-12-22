package au.lupine.quarters.command.quarters.method.trust.town;

import au.lupine.quarters.api.QuartersMessaging;
import au.lupine.quarters.object.base.CommandMethod;
import au.lupine.quarters.object.entity.Quarter;
import au.lupine.quarters.object.exception.CommandMethodException;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.palmergames.bukkit.towny.TownyAPI;
import com.palmergames.bukkit.towny.object.Resident;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.minimessage.translation.Argument;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

public class TrustTownAddMethod extends CommandMethod {

    public TrustTownAddMethod() {
        super("add", "quarters.command.quarters.trust.town.add");
    }

    @Override
    public @NotNull LiteralArgumentBuilder<CommandSourceStack> build() {
        return super.build()
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests((context, builder) -> suggestStrings(builder, Bukkit.getOnlinePlayers().stream().map(Player::getName).toArray(String[]::new)))
                        .executes(context -> run(context.getSource(), () -> execute(context.getSource(), context.getArgument("player", String.class)))));
    }

    @Override
    public void execute(@NotNull CommandSourceStack source) {
        throw new CommandMethodException("quarters.command.feedback.no_player_name");
    }

    private void execute(@NotNull CommandSourceStack source, @NotNull String targetResidentName) {
        Player player = getSenderAsPlayerOrThrow(source);
        Quarter quarter = getQuarterAtPlayerOrThrow(player);

        if (!quarter.hasBasicCommandPermissions(player)) throw new CommandMethodException("quarters.command.feedback.no_action_permission");

        Resident resident = TownyAPI.getInstance().getResident(targetResidentName);
        if (resident == null || resident.isNPC()) throw new CommandMethodException("quarters.command.quarters.trust.feedback.player_not_found");

        UUID uuid = resident.getUUID();
        List<UUID> trusted = quarter.getTrusted();
        if (!trusted.contains(uuid)) {
            trusted.add(resident.getUUID());

            quarter.setTrusted(trusted);
            quarter.save();

            QuartersMessaging.sendSuccessMessage(player, "quarters.command.quarters.trust.feedback.added");
            QuartersMessaging.sendCommandFeedbackToTown(
                    quarter.getTown(),
                    player,
                    "quarters.command.quarters.trust.add.feedback.town",
                    player.getLocation(),
                    Argument.string("player", resident.getName())
            );
            if (resident.getPlayer() != null) {
                QuartersMessaging.sendInfoMessage(
                        resident.getPlayer(),
                        "quarters.command.quarters.trust.add.feedback.target",
                        null,
                        Argument.string("player", player.getName()),
                        Argument.string("x", String.valueOf(player.getLocation().getBlockX())),
                        Argument.string("y", String.valueOf(player.getLocation().getBlockY())),
                        Argument.string("z", String.valueOf(player.getLocation().getBlockZ())),
                        Argument.string("town", quarter.getTown().getName())
                );
            }
        } else {
            QuartersMessaging.sendErrorMessage(player, "quarters.command.quarters.trust.feedback.already_trusted");
        }
    }
}
