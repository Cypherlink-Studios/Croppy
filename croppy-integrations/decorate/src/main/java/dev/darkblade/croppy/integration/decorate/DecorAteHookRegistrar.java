package dev.darkblade.croppy.integration.decorate;

import dev.decorate.api.DecorAteApi;
import dev.decorate.api.DecorAteProvider;
import org.bukkit.Bukkit;

import java.nio.file.Path;

/**
 * Isolated class referencing {@code dev.decorate.api.*}, loaded only after verifying DecorAte is active.
 */
final class DecorAteHookRegistrar {

    private DecorAteHookRegistrar() {
    }

    static void registerAll(Path resourcePackDirectory) {
        DecorAteApi api = resolveApi();
        api.profileResolver().registerSource(new CroppyDecorAteProfileSource());
        api.registerDisplayItemTransformer(new CroppyDisplayItemTransformer(resourcePackDirectory));
    }

    private static DecorAteApi resolveApi() {
        var registration = Bukkit.getServicesManager().getRegistration(DecorAteApi.class);
        if (registration != null) {
            return registration.getProvider();
        }
        return DecorAteProvider.get();
    }
}
