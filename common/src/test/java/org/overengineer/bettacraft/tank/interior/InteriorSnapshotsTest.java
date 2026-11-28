package org.overengineer.bettacraft.tank.interior;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.overengineer.bettacraft.entity.tankmate.FishAiThrottle;

/** M70 (S1, F3): the file format of the interior snapshots and the slot of the far-fish throttle, without Minecraft bootstrap. */
class InteriorSnapshotsTest {
    private static InteriorRegion region(int id, int size, long serial) {
        InteriorRegion r = new InteriorRegion(id, size, size, size, 16, ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("overworld")),
                BlockPos.ZERO, null, null);
        r.setSerial(serial);
        return r;
    }

    private static InteriorSnapshots.Data data(InteriorRegion r, int version) {
        Long2IntOpenHashMap counts = new Long2IntOpenHashMap(), crcs = new Long2IntOpenHashMap();
        counts.put(SectionPos.asLong(0, 0, 0), 300);
        counts.put(SectionPos.asLong(1, InteriorSnapshot.FLOOR_SY, 0), 12);
        crcs.put(SectionPos.asLong(0, 0, 0), 0x12345678);
        crcs.put(SectionPos.asLong(1, InteriorSnapshot.FLOOR_SY, 0), -7);
        return new InteriorSnapshots.Data(r.id(), r.serial(), r.sizeX(), r.sizeY(), r.sizeZ(), r.scale(), InteriorSnapshots.shapeCrc(r), version, false,
                262144, counts, crcs, List.of(new byte[]{1, 2, 3, 4, 5}, new byte[]{9, 8, 7}));
    }

    @Test
    void roundTrip() throws Exception {
        InteriorRegion r = region(7, 32, 42);
        InteriorSnapshots.Data d = data(r, 13);
        InteriorSnapshots.Data back = InteriorSnapshots.read(InteriorSnapshots.write(d));
        assertNotNull(back);
        assertEquals(d.regionId(), back.regionId());
        assertEquals(d.serial(), back.serial());
        assertEquals(13, back.version());
        assertEquals(d.counts(), back.counts());
        assertEquals(d.crcs(), back.crcs());
        assertEquals(2, back.parts().size());
        assertArrayEquals(d.parts().get(0), back.parts().get(0));
        assertArrayEquals(d.parts().get(1), back.parts().get(1));
        assertTrue(back.matches(r), "written for this region");
    }

    @Test
    void anotherRegionDoesNotMatch() throws Exception {
        InteriorRegion r = region(7, 32, 42);
        InteriorSnapshots.Data d = InteriorSnapshots.read(InteriorSnapshots.write(data(r, 3)));
        assertNotNull(d);
        assertFalse(d.matches(region(7, 32, 43)), "id handed out again (other serial)");
        assertFalse(d.matches(region(8, 32, 42)), "other id");
        assertFalse(d.matches(region(7, 48, 42)), "rebuilt bigger (other size)");
        InteriorRegion rescaled = new InteriorRegion(7, 32, 32, 32, 8, r.tankDimension(), BlockPos.ZERO, null, null);
        rescaled.setSerial(42);
        assertFalse(d.matches(rescaled), "other scale");
        byte[] notch = r.cells();
        notch[0] ^= 1;
        InteriorRegion reshaped = new InteriorRegion(7, 32, 32, 32, 16, r.tankDimension(), BlockPos.ZERO, null, null, notch);
        reshaped.setSerial(42);
        assertFalse(d.matches(reshaped), "other shape");
    }

    @Test
    void damagedFilesAreRefused() throws Exception {
        byte[] file = InteriorSnapshots.write(data(region(1, 16, 1), 2));
        // flip a byte of the deflated stream (not the zlib header, the padding of its last byte or its trailer): either it
        // does not inflate or the checksum fails
        int refused = 0;
        for (int i = 2; i < file.length - 5; i++) {
            byte[] bad = file.clone();
            bad[i] ^= 0x5A;
            try {
                if (InteriorSnapshots.read(bad) == null) refused++;
            } catch (Exception e) {
                refused++;
            }
        }
        assertEquals(file.length - 7, refused, "every damaged byte is noticed");
        assertNull(InteriorSnapshots.read(garbage()), "not one of ours");
    }

    private static byte[] garbage() throws Exception {
        java.io.ByteArrayOutputStream raw = new java.io.ByteArrayOutputStream();
        try (java.io.DataOutputStream out = new java.io.DataOutputStream(new java.util.zip.DeflaterOutputStream(raw))) {
            out.writeInt(8);
            out.writeLong(123456789L);
            java.util.zip.CRC32 c = new java.util.zip.CRC32();
            c.update(new byte[]{0, 0, 0, 0, 7, 91, -51, 21});
            out.writeInt((int) c.getValue());
        }
        return raw.toByteArray();
    }

    @Test
    void fileNames() {
        assertEquals(12, InteriorSnapshots.idOf("12.bin"));
        assertEquals(-1, InteriorSnapshots.idOf("12.tmp"));
        assertEquals(-1, InteriorSnapshots.idOf("meta.bin"));
        assertEquals(-1, InteriorSnapshots.idOf("session.lock"));
        assertEquals(-1, InteriorSnapshots.idOf("-3.bin"));
    }

    @Test
    void fishSlotsEveryFourTicks() {
        for (int id = 0; id < 8; id++) {
            int hits = 0;
            for (long t = 1000; t < 1040; t++) if (FishAiThrottle.slot(t, id)) hits++;
            assertEquals(10, hits, "one slot in four ticks for entity " + id);
        }
        // neighbours by id are on different ticks (the work spreads over the ticks)
        assertTrue(FishAiThrottle.slot(1000, 0) != FishAiThrottle.slot(1000, 1));
    }
}
