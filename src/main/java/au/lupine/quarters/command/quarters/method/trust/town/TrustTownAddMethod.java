package au.lupine.quarters.command.quarters.method.trust.town;

import au.lupine.quarters.api.QuartersMessaging;
import au.lupine.quarters.Quarters;
import au.lupine.quarters.api.manager.TownMetadataManager;
import au.lupine.quarters.object.base.CommandMethod;
import au.lupine.quarters.object.entity.Quarter;
import au.lupine.quarters.object.exception.CommandMethodException;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.palmergames.bukkit.towny.TownyAPI;
import com.palmergames.bukkit.towny.object.Resident;
import com.palmergames.bukkit.towny.object.Town;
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
        Resident actor = TownyAPI.getInstance().getResident(player);
        Town town = getCommandTown(player);
        if (town == null || !town.getMayor().getUUID().equals(player.getUniqueId())
                && !(actor != null && town.hasResident(actor) && player.hasPermission("quarters.landlord"))
                && !TownMetadataManager.getInstance().isQuarterTrusted(town, player.getUniqueId()))
            throw new CommandMethodException("quarters.command.feedback.no_action_permission");

        Resident resident = TownyAPI.getInstance().getResident(targetResidentName);
        if (resident == null || resident.isNPC()) throw new CommandMethodException("quarters.command.quarters.trust.feedback.player_not_found");

        if (Quarters.getInstance().config().quarters.townTrustResidentsOnly && !town.hasResident(resident))
            throw new CommandMethodException("quarters.command.quarters.trust.town.feedback.not_resident");
        TownMetadataManager manager = TownMetadataManager.getInstance();
        List<UUID> trusted = manager.getQuarterTrusted(town);
        if (trusted.contains(resident.getUUID())) throw new CommandMethodException("quarters.command.quarters.trust.town.feedback.already_trusted");
        trusted.add(resident.getUUID());
        manager.setQuarterTrusted(town, trusted);
        QuartersMessaging.sendSuccessMessage(player, "quarters.command.quarters.trust.town.feedback.added", Argument.string("player", resident.getName()));
        QuartersMessaging.sendCommandFeedbackToTown(town, player, "quarters.command.quarters.trust.town.add.feedback.town", player.getLocation(), Argument.string("player", resident.getName()));
    }
}
