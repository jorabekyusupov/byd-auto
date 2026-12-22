package uz.bydauto.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.json.JSONObject;
import org.junit.Test;

public class OfflineTilesTest {
    @Test
    public void parsesTilePath() {
        assertEquals(new OfflineTiles.Request(true, 14, 11344, 6123), OfflineTiles.parse("dark/14/11344/6123"));
        assertEquals(new OfflineTiles.Request(false, 0, 0, 0), OfflineTiles.parse("light/0/0/0"));
    }

    @Test
    public void rejectsAnythingButATile() {
        for (String path : new String[]{"", "dark", "blue/14/1/1", "dark/14/1", "dark/14/1/1/1", "dark/14/-1/1",
                "dark/14/1/1.webp", "dark/../../offline", "dark/14/1/1 OR 1=1", "dark/14/9999999/1"}) {
            assertNull(path, OfflineTiles.parse(path));
        }
    }

    @Test
    public void rejectsTilesOutsideTheZoomGrid() {
        assertNull(OfflineTiles.parse("dark/19/1/1"));
        assertNull(OfflineTiles.parse("dark/2/4/0"));
        assertNull(OfflineTiles.parse("dark/2/0/4"));
    }

    @Test
    public void rowsCountFromTheSouth() {
        assertEquals(0, OfflineTiles.tmsRow(0, 0));
        assertEquals(3, OfflineTiles.tmsRow(2, 0));
        assertEquals(10260, OfflineTiles.tmsRow(14, 6123));
    }

    @Test
    public void sameTileNeedsNoCrop() {
        assertEquals(new OfflineTiles.Crop(17, 5, 6, 0, 0, 256), OfflineTiles.ancestor(17, 5, 6, 0));
    }

    @Test
    public void missingTileIsCutFromItsAncestor() {
        assertEquals(new OfflineTiles.Crop(17, 2, 3, 128, 0, 128), OfflineTiles.ancestor(18, 5, 6, 1));
        assertEquals(new OfflineTiles.Crop(14, 1, 0, 80, 240, 16), OfflineTiles.ancestor(18, 21, 15, 4));
    }

    @Test
    public void describesCoverage() throws Exception {
        JSONObject info = new JSONObject(OfflineTiles.describe("69.1,41.16,69.45,41.42", "11", "17", "2026-12-22"));
        assertEquals(true, info.getBoolean("available"));
        assertEquals(41.42, info.getJSONArray("bounds").getDouble(3), 0);
        assertEquals(17, info.getInt("maxZoom"));
    }

    @Test
    public void unusableMetadataMeansNoMap() {
        assertNull(OfflineTiles.describe(null, "11", "17", null));
        assertNull(OfflineTiles.describe("69.1,41.16,69.45", "11", "17", null));
        assertNull(OfflineTiles.describe("69.45,41.16,69.1,41.42", "11", "17", null));
        assertNull(OfflineTiles.describe("NaN,41.16,69.1,41.42", "11", "17", null));
        assertNull(OfflineTiles.describe("a,b,c,d", "11", "17", null));
        assertNull(OfflineTiles.describe("69.1,41.16,69.45,41.42", "17", "11", null));
    }
}
