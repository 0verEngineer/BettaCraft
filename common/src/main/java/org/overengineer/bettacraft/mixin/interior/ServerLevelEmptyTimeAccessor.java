package org.overengineer.bettacraft.mixin.interior;

import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * M79.5: how long a level has had no players. A level without players (and without forced chunks) stops ticking its
 * entities and block entities after 300 ticks; {@code VisitedTankCare} needs to know whether that happened.
 */
@Mixin(ServerLevel.class)
public interface ServerLevelEmptyTimeAccessor {
    @Accessor("emptyTime")
    int bettacraft$emptyTime();

    /** For GameTests: makes a level count as empty for that long (the 15 seconds without players have passed). */
    @Accessor("emptyTime")
    void bettacraft$setEmptyTime(int ticks);
}
