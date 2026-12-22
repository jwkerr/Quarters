package au.lupine.quarters.command.quarters.method.trust;

import au.lupine.quarters.command.quarters.method.trust.town.TrustTownAddMethod;
import au.lupine.quarters.command.quarters.method.trust.town.TrustTownClearMethod;
import au.lupine.quarters.command.quarters.method.trust.town.TrustTownRemoveMethod;
import au.lupine.quarters.object.base.CommandArgument;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.jetbrains.annotations.NotNull;

public class TrustTownArgument extends CommandArgument {

    public TrustTownArgument() {
        super("town", "quarters.command.quarters.trust.town");
    }

    @Override
    public @NotNull LiteralArgumentBuilder<CommandSourceStack> build() {
        return super.build()
                .then(new TrustTownAddMethod().build())
                .then(new TrustTownClearMethod().build())
                .then(new TrustTownRemoveMethod().build());
    }
}
