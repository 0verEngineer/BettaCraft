package org.overengineer.bettacraft.util;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.overengineer.bettacraft.tank.TankBlockEntity;

/**
 * M69.5: how a chat message names a place, the same in every message (devices, tanks, aquarists; every language):
 * {@code "Name" (x, y, z)} for a named tank, {@code (x, y, z)} without a name.
 */
public final class Places {
    private Places() {}

    /** {@code (x, y, z)}. */
    public static String coords(int x, int y, int z) {
        return "(" + x + ", " + y + ", " + z + ")";
    }

    /** {@code "Name" (x, y, z)}, or {@code (x, y, z)} when the name is empty. */
    public static String label(@Nullable String name, int x, int y, int z) {
        String c = coords(x, y, z);
        return name == null || name.isBlank() ? c : "\"" + name.strip() + "\" " + c;
    }

    public static Component of(@Nullable String name, BlockPos pos) {
        return Component.literal(label(name, pos.getX(), pos.getY(), pos.getZ()));
    }

    public static Component of(BlockPos pos) {
        return of(null, pos);
    }

    /** A tank by its name and the position of its controller. */
    public static Component tank(TankBlockEntity c) {
        return of(c.getTank().name(), c.getBlockPos());
    }

    /** Several places in one line: {@code "Riff" (1, 2, 3), (4, 5, 6)}. */
    public static String join(List<String> labels) {
        return String.join(", ", labels);
    }

    public static Component tanks(List<TankBlockEntity> tanks) {
        List<String> out = new ArrayList<>();
        for (TankBlockEntity c : tanks) out.add(label(c.getTank().name(), c.getBlockPos().getX(), c.getBlockPos().getY(), c.getBlockPos().getZ()));
        return Component.literal(join(out));
    }
}
