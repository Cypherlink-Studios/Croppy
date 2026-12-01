package dev.darkblade.croppy.integration.decorate;

import dev.darkblade.croppy.api.logging.CroppyLogger;
import dev.darkblade.croppy.api.logging.JulCroppyLogger;
import dev.darkblade.croppy.api.logging.LogChannel;
import dev.darkblade.croppy.integration.common.CroppyIntegration;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import java.nio.file.Path;
import java.util.Objects;
import java.util.logging.Logger;

/**
 * Lifecycle coordinator for optional DecorAte 3D surface placement integration.
 */
public class DecorAteIntegration implements CroppyIntegration {

    private static final String DECORATE_PLUGIN_NAME = "DecorAte";

    private final CroppyLogger logger;
    private final Path resourcePackDirectory;
    private final boolean enabledInConfig;
    private boolean registered;

    public DecorAteIntegration(CroppyLogger logger, Path resourcePackDirectory, boolean enabledInConfig) {
        this.logger = Objects.requireNonNull(logger, "logger cannot be null");
        this.resourcePackDirectory = resourcePackDirectory;
        this.enabledInConfig = enabledInConfig;
    }

    public DecorAteIntegration(Logger logger, Path resourcePackDirectory, boolean enabledInConfig) {
        this(new JulCroppyLogger(Objects.requireNonNull(logger, "logger cannot be null")),
                resourcePackDirectory, enabledInConfig);
    }

    @Override
    public String id() {
        return "decorate";
    }

    @Override
    public boolean isAvailable() {
        if (!enabledInConfig) {
            return false;
        }
        if (Bukkit.getServer() == null || Bukkit.getPluginManager() == null) {
            return false;
        }
        Plugin plugin = Bukkit.getPluginManager().getPlugin(DECORATE_PLUGIN_NAME);
        if (plugin == null || !plugin.isEnabled()) {
            return false;
        }
        try {
            Class.forName("dev.decorate.api.DecorAteApi");
            return true;
        } catch (ClassNotFoundException | NoClassDefFoundError e) {
            return false;
        }
    }

    @Override
    public void onEnable() {
        if (registered || !isAvailable()) {
            return;
        }
        DecorAteHookRegistrar.registerAll(resourcePackDirectory);
        registered = true;
        logger.debug(LogChannel.INTEGRATION, () -> "Hooked DecorAte 3D placement profiles for Croppy serving plates.");
    }

    @Override
    public void onDisable() {
        registered = false;
    }
}
