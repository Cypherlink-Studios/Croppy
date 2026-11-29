package dev.darkblade.croppy.platform.paper.display;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.manager.server.ServerManager;
import com.github.retrooper.packetevents.manager.server.ServerVersion;

/**
 * Resolves server-protocol entity metadata indices for virtual Display and Interaction entities
 * across Minecraft 1.21.4 through 1.21.11.
 * <p>
 * Outbound packets dispatched through PacketEvents are encoded against the active
 * {@link ServerVersion} so upstream protocol translators (such as ViaVersion/ViaBackwards)
 * translate indices accurately for mixed client versions without double-translation.
 */
public record DisplayMetadataLayout(
        int interpolationStart,
        int interpolationDuration,
        int posRotInterpolationDuration,
        int translation,
        int scale,
        int rotationLeft,
        int rotationRight,
        int billboard,
        int brightness,
        int itemStack,
        int itemTransform,
        int blockState,
        int text,
        int lineWidth,
        int backgroundColor,
        int textOpacity,
        int textFlags,
        int interactionWidth,
        int interactionHeight,
        int interactionResponse
) {

    /**
     * Canonical Display and Interaction entity metadata layout for Minecraft 1.21.4 through 1.21.11.
     */
    public static final DisplayMetadataLayout V_1_21_4_TO_1_21_11 = new DisplayMetadataLayout(
            8, 9, 10, 11, 12, 13, 14, 15, 16,
            23, 24,
            23,
            23, 24, 25, 26, 27,
            8, 9, 10
    );

    /**
     * Resolves the metadata index layout matching the given PacketEvents {@link ServerVersion}.
     *
     * @param version active server protocol version (nullable in offline tests)
     * @return corresponding {@link DisplayMetadataLayout}
     */
    public static DisplayMetadataLayout forServerVersion(ServerVersion version) {
        if (version == null || version == ServerVersion.ERROR) {
            return V_1_21_4_TO_1_21_11;
        }
        return switch (version) {
            case V_1_21_4, V_1_21_5, V_1_21_6, V_1_21_7, V_1_21_8, V_1_21_9, V_1_21_10, V_1_21_11 ->
                    V_1_21_4_TO_1_21_11;
            default -> V_1_21_4_TO_1_21_11;
        };
    }

    /**
     * Resolves the metadata index layout for the currently running PacketEvents server version,
     * falling back safely to {@link #V_1_21_4_TO_1_21_11} when PacketEvents is uninitialized.
     */
    public static DisplayMetadataLayout current() {
        try {
            PacketEventsAPI<?> api = PacketEvents.getAPI();
            if (api == null) {
                return V_1_21_4_TO_1_21_11;
            }
            ServerManager serverManager = api.getServerManager();
            if (serverManager == null) {
                return V_1_21_4_TO_1_21_11;
            }
            return forServerVersion(serverManager.getVersion());
        } catch (Throwable ignored) {
            return V_1_21_4_TO_1_21_11;
        }
    }
}
