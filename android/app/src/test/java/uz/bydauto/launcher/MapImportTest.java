package uz.bydauto.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class MapImportTest {
    @Rule public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void onlyMapFilesAreRecognised() {
        MapImport.Found dated = MapImport.describe(new File("/storage/A/offline-dark-2026-12-22.mbtiles"), 371_228_672L);
        assertTrue(dated.dark());
        assertEquals("2026-12-22", dated.version());
        assertNull(MapImport.describe(new File("/storage/A/offline-light.mbtiles"), 5).version());
        assertNull(MapImport.describe(new File("/storage/A/offline-light.mbtiles.part"), 5));
        assertNull(MapImport.describe(new File("/storage/A/photos.mbtiles"), 5));
        assertNull(MapImport.describe(new File("/storage/A/offline-light.mbtiles"), 0));
    }

    @Test
    public void shellListingIsParsedAndNewestChosen() {
        List<MapImport.Found> all = MapImport.parseListing(
                "471826432 /storage/1A2B-3C4D/offline-light-2026-12-22.mbtiles\n"
                + "400000000 /storage/1A2B-3C4D/maps/offline-light-2026-11-01.mbtiles\n"
                + "371228672 /storage/1A2B-3C4D/My Maps/offline-dark.mbtiles\n"
                + "stat: No such file\n12 /storage/1A2B-3C4D/readme.txt\n");
        assertEquals(3, all.size());
        List<MapImport.Found> chosen = MapImport.newest(all);
        assertEquals(2, chosen.size());
        assertEquals("2026-12-22", chosen.get(0).version());
        assertEquals("/storage/1A2B-3C4D/My Maps/offline-dark.mbtiles", chosen.get(1).file().getPath());
    }

    @Test
    public void commandsQuoteEveryPath() {
        String list = MapImport.listCommand(new File("/storage/A B"));
        assertTrue(list.startsWith("for d in '/storage/A B' '/storage/A B/maps'"));
        String copy = MapImport.copyCommand(new File("/storage/A's/offline-dark.mbtiles"), new File("/x/p.part"),
                new File("/x/p.part.rc"));
        assertTrue(copy.contains("$NOHUP sh -c 'cp '\\''/storage/A'\\''\\'\\'''\\''s/offline-dark.mbtiles'\\'' "));
        assertTrue(copy.endsWith(">/dev/null 2>&1 & echo STARTED"));
    }

    @Test
    public void directCopyAndChecksumAgree() throws Exception {
        File from = folder.newFile("offline-light.mbtiles");
        Files.write(from.toPath(), "tiles".getBytes(StandardCharsets.UTF_8));
        File part = new File(folder.getRoot(), "import-light.mbtiles.part");
        long[] seen = {0};
        MapImport.copyDirectly(from, part, done -> seen[0] = done, () -> false);
        assertEquals(5, seen[0]);
        assertEquals(MapPackage.sha256Of(from, () -> false), MapPackage.sha256Of(part, () -> false));
        assertEquals(1, MapImport.listDirectly(folder.getRoot()).size());
    }

    @Test
    public void manifestChecksumIsUsedOnlyForTheSameFile() {
        String sha = "7652add4" + "0".repeat(56);
        String manifest = "{\"files\":[{\"theme\":\"light\",\"version\":\"2026-12-22\","
                + "\"file\":\"offline-light-2026-12-22.mbtiles\",\"size\":471826432,\"sha256\":\"" + sha + "\"}]}";
        assertEquals(sha, MapImport.publishedSha256(manifest, "offline-light-2026-12-22.mbtiles"));
        assertNull(MapImport.publishedSha256(manifest, "offline-light.mbtiles"));
        assertNull(MapImport.publishedSha256("not json", "offline-light.mbtiles"));
        assertNull(MapImport.publishedSha256(null, "offline-light.mbtiles"));
    }
}
