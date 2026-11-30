package org.overengineer.bettacraft.gametest;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import org.overengineer.bettacraft.gametest.framework.GameTestFailure;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;

/**
 * M72: the parallel registry loading of 26.x decodes our biome modifiers on several threads; their composite holder sets
 * ({@code neoforge:and} / {@code neoforge:or}) register invalidation listeners on shared tag holder sets, whose list
 * {@code HolderSetNamedMixin} makes thread-safe. NeoForge only (the listeners are NeoForge's patch).
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RegistryLoadGameTests {
    private static final String EMPTY = "empty_32x10x32";

    private RegistryLoadGameTests() {}

    private static void check(boolean ok, String what) {
        if (!ok) throw new GameTestFailure(what);
    }

    /** Every biome modifier file of ours is in the registry (a failed decode only logs and leaves it out). */
    @GameTest(template = EMPTY, timeoutTicks = 40)
    public static void everyBiomeModifierLoaded(GameTestHelper h) {
        var reg = h.getLevel().registryAccess().lookupOrThrow(NeoForgeRegistries.Keys.BIOME_MODIFIERS);
        var files = h.getLevel().getServer().getResourceManager()
                .listResources("neoforge/biome_modifier", id -> id.getNamespace().equals(BettaCraft.MOD_ID) && id.getPath().endsWith(".json"));
        List<String> missing = new ArrayList<>();
        for (Identifier file : files.keySet()) {
            String path = file.getPath();
            Identifier id = BettaCraft.id(path.substring("neoforge/biome_modifier/".length(), path.length() - ".json".length()));
            if (reg.get(net.minecraft.resources.ResourceKey.create(NeoForgeRegistries.Keys.BIOME_MODIFIERS, id)).isEmpty()) missing.add(id.toString());
        }
        check(files.size() >= 3, "only " + files.size() + " biome modifier files");
        check(missing.isEmpty(), "biome modifiers not loaded: " + missing);
        h.succeed();
    }

    /** Eight threads add invalidation listeners to one tag holder set at once: none is lost, nothing throws. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    @SuppressWarnings("deprecation")
    public static void tagInvalidationListenersAreThreadSafe(GameTestHelper h) {
        var biomes = h.getLevel().registryAccess().lookupOrThrow(Registries.BIOME);
        HolderSet.Named<Biome> named = HolderSet.emptyNamed(biomes, TagKey.create(Registries.BIOME, BettaCraft.id("registry_race_probe")));
        int threads = 8, each = 2000;
        var start = new CountDownLatch(1);
        var errors = new ConcurrentLinkedQueue<Throwable>();
        List<Thread> workers = new ArrayList<>();
        for (int t = 0; t < threads; t++) {
            Thread w = new Thread(() -> {
                try {
                    start.await();
                    for (int i = 0; i < each; i++) named.addInvalidationListener(() -> {});
                } catch (Throwable e) {
                    errors.add(e);
                }
            }, "bettacraft-registry-race-" + t);
            workers.add(w);
            w.start();
        }
        start.countDown();
        int n;
        try {
            for (Thread w : workers) w.join(10_000);
            Field f = HolderSet.Named.class.getDeclaredField("invalidationCallbacks");
            f.setAccessible(true);
            n = ((List<?>) f.get(named)).size();
        } catch (InterruptedException | ReflectiveOperationException e) {
            throw new GameTestFailure("probe failed: " + e);
        }
        check(errors.isEmpty(), "adding listeners threw: " + errors.peek());
        check(n == threads * each, n + " of " + threads * each + " listeners kept");
        h.succeed();
    }
}
