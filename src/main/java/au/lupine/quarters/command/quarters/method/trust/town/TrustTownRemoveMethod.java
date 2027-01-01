package au.lupine.quarters.command.quarters.method.trust.town;

import au.lupine.quarters.api.QuartersMessaging;
import au.lupine.quarters.api.manager.TownMetadataManager;
import au.lupine.quarters.object.base.CommandMethod;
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

public final class TrustTownRemoveMethod extends CommandMethod {
    public TrustTownRemoveMethod() { super("remove", "quarters.command.quarters.trust.town.remove"); }

    @Override
    public @NotNull LiteralArgumentBuilder<CommandSourceStack> build() {
        return super.build().then(Commands.argument("player", StringArgumentType.word())
                .suggests((context, builder) -> suggestStrings(builder, Bukkit.getOnlinePlayers().stream().map(Player::getName).toArray(String[]::new)))
                .executes(context -> run(context.getSource(), () -> execute(context.getSource(), context.getArgument("player", String.class)))));
    }

    @Override
    public void execute(@NotNull CommandSourceStack source) { throw new CommandMethodException("quarters.command.feedback.no_player_name"); }

    private void execute(@NotNull CommandSourceStack source, @NotNull String name) {
        Player player = getSenderAsPlayerOrThrow(source);
        Resident actor = TownyAPI.getInstance().getResident(player);
        Town town = getCommandTown(player);
        if (town == null || !town.getMayor().getUUID().equals(player.getUniqueId())
                && !(actor != null && town.hasResident(actor) && player.hasPermission("quarters.landlord"))
                && !TownMetadataManager.getInstance().isQuarterTrusted(town, player.getUniqueId()))
            throw new CommandMethodException("quarters.command.feedback.no_action_permission");
        Resident resident = TownyAPI.getInstance().getResident(name);
        if (resident == null || resident.isNPC()) throw new CommandMethodException("quarters.command.quarters.trust.feedback.player_not_found");
        TownMetadataManager manager = TownMetadataManager.getInstance();
        List<UUID> trusted = manager.getQuarterTrusted(town);
        if (!trusted.remove(resident.getUUID())) throw new CommandMethodException("quarters.command.quarters.trust.town.feedback.not_trusted");
        manager.setQuarterTrusted(town, trusted);
        QuartersMessaging.sendSuccessMessage(player, "quarters.command.quarters.trust.town.feedback.removed", Argument.string("player", resident.getName()));
        QuartersMessaging.sendCommandFeedbackToTown(town, player, "quarters.command.quarters.trust.town.remove.feedback.town", player.getLocation(), Argument.string("player", resident.getName()));
    }
}
