package au.lupine.quarters.listener;

import au.lupine.quarters.api.manager.QuarterManager;
import au.lupine.quarters.api.manager.TownMetadataManager;
import au.lupine.quarters.api.manager.ConfigManager;
import au.lupine.quarters.object.entity.Quarter;
import au.lupine.quarters.object.state.FlagType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.event.ClickEvent;
import com.palmergames.bukkit.towny.event.statusscreen.ResidentStatusScreenEvent;
import com.palmergames.bukkit.towny.event.statusscreen.TownStatusScreenEvent;
import com.palmergames.bukkit.towny.object.Town;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * This class listens for Towny status screen events to add info about Quarters to them
 */
public class StatusScreenListener implements Listener {

    @EventHandler
    public void onResidentStatusScreen(ResidentStatusScreenEvent event) {
        QuarterManager qm = QuarterManager.getInstance();
        Player player = event.getResident().getPlayer();
        if (player == null) return;

        List<Quarter> quarters = qm.getQuarters(player);
        if (quarters.isEmpty()) return;

        TextComponent.Builder builder = Component.text();
        builder.append(Component.text("Quarters: ", NamedTextColor.DARK_GREEN));
        builder.append(Component.text(quarters.size(), NamedTextColor.GREEN));

        event.getStatusScreen().addComponentOf("Quarters_resident_quarter_count", builder.build());
    }

    @EventHandler
    public void onTownStatusScreen(TownStatusScreenEvent event) {
        Town town = event.getTown();

        List<Quarter> quarters = QuarterManager.getInstance().getQuarters(town);
        Map<String, Integer> numOfQuarters = new HashMap<>();
        numOfQuarters.put("Total", quarters.size());
        numOfQuarters.put("Embassies", (int) quarters.stream().filter(Quarter::isEmbassy).count());

        TextComponent.Builder builder = Component.text();
        builder.append(Component.text("[", NamedTextColor.GRAY));
        builder.append(Component.text("Quarters", NamedTextColor.GREEN));
        builder.append(Component.text("]", NamedTextColor.GRAY));

        List<Component> hoverComponents = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : numOfQuarters.entrySet()) {
            hoverComponents.add(Component.text(
                    entry.getKey() + ": ", NamedTextColor.DARK_GREEN)
                    .append(Component.text(entry.getValue(), NamedTextColor.GREEN))
            );
        }

        List<Component> trustedNames = new ArrayList<>();
        for (UUID uuid : TownMetadataManager.getInstance().getQuarterTrusted(town)) {
            trustedNames.add(ConfigManager.getFormattedName(uuid, Component.text(uuid.toString(), NamedTextColor.GRAY)));
        }
        hoverComponents.add(Component.text("Quarter trusted: ", NamedTextColor.DARK_GREEN)
                .append(trustedNames.isEmpty() ? Component.text("None", NamedTextColor.GRAY)
                        : Component.join(JoinConfiguration.separator(Component.text(", ", NamedTextColor.GRAY)), trustedNames)));

        Component hover = Component.join(JoinConfiguration.newlines(), hoverComponents);

        builder.hoverEvent(hover);
        builder.clickEvent(ClickEvent.runCommand("/quarters:q list " + town.getName()));

        event.getStatusScreen().addComponentOf("Quarters_town_quarter_counts", builder.build());
    }
}
