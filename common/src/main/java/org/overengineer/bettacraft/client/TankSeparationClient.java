package org.overengineer.bettacraft.client;

import com.mojang.blaze3d.platform.InputConstants;
import javax.annotation.Nullable;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import org.overengineer.bettacraft.network.TankSeparatePayload;
import org.overengineer.bettacraft.platform.client.ClientEvents;
import org.overengineer.bettacraft.platform.network.PacketDistributor;

/**
 * M80: the key "Do not join tanks" (default left Alt, category Bettacraft in Controls). Held while a tank block is placed, the
 * block joins none of the tank blocks next to it ({@link org.overengineer.bettacraft.tank.TankSeparation}). The client tells the
 * server when the key goes down or up ({@link TankSeparatePayload}, at the end of a client tick, before the next click is sent).
 */
public final class TankSeparationClient {
    public static final KeyMapping KEY = new KeyMapping("key.bettacraft.separate_tanks", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_ALT,
            "key.categories.bettacraft");
    /** What the server was told last (null: nothing yet in this connection). */
    @Nullable
    private static Boolean sent;
    /** Dev smoke scenes: holds the key without a keyboard (null: the real key). */
    @Nullable
    public static volatile Boolean heldForTest;

    private TankSeparationClient() {}

    public static void init() {
        ClientEvents.TICK_POST.add(TankSeparationClient::tick);
    }

    public static boolean held() {
        Boolean t = heldForTest;
        return t != null ? t : KEY.isDown();
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null) {
            sent = null;
            return;
        }
        boolean held = held();
        if (sent == null || sent != held) {
            PacketDistributor.sendToServer(new TankSeparatePayload(held));
            sent = held;
        }
    }
}
