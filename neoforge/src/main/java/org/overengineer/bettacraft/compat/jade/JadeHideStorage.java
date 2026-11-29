package org.overengineer.bettacraft.compat.jade;

import java.util.List;
import net.minecraft.resources.Identifier;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.compat.info.InfoData;
import snownee.jade.api.Accessor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.view.ClientViewGroup;
import snownee.jade.api.view.IClientExtensionProvider;
import snownee.jade.api.view.IServerExtensionProvider;
import snownee.jade.api.view.ViewGroup;

/**
 * M69.5 (26.x): Jade's own fluid and energy views are hidden on every block of ours already where Jade collects them (water and
 * energy are our own lines, only while sneaking). On Jade 26.x taking the view out of the collected tooltip
 * ({@code addTooltipCollectedCallback}) left the bar on screen; an extension provider that answers first with no groups hides it
 * for good (other blocks: {@code null}, Jade's providers go on). Like Jade's {@code HideThingsExtensionProvider}, for our blocks only.
 */
final class JadeHideStorage<IN, OUT> implements IServerExtensionProvider<IN>, IClientExtensionProvider<IN, OUT> {
    static final Identifier UID = BettaCraft.id("hide_storage");

    @Override
    public List<ViewGroup<IN>> getGroups(Accessor<?> accessor) {
        return accessor instanceof BlockAccessor b && InfoData.ours(b.getBlockState()) ? List.of() : null;
    }

    @Override
    public List<ClientViewGroup<OUT>> getClientGroups(Accessor<?> accessor, List<ViewGroup<IN>> groups) {
        return List.of();
    }

    @Override
    public Identifier getUid() {
        return UID;
    }

    /** Before Jade's universal providers (9999). */
    @Override
    public int getDefaultPriority() {
        return -10000;
    }
}
