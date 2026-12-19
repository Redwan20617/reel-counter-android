package com.reelcounter;

import static org.junit.Assert.assertEquals;
import java.util.HashMap;
import java.util.Map;
import org.junit.Test;

public class CountsTest {
    @Test public void daysNewestFirstAndIgnoresOtherKeys() {
        Map<String, Object> all = new HashMap<>();
        all.put("2026-12-18:fb", 5);
        all.put("2026-12-19:fb", 2);
        all.put("2026-12-19:yt", 7);
        all.put("total:fb", 7);
        all.put("log", "x");
        assertEquals("[{\"d\":\"2026-12-19\",\"fb\":2,\"yt\":7,\"ig\":0,\"tt\":0},"
                + "{\"d\":\"2026-12-18\",\"fb\":5,\"yt\":0,\"ig\":0,\"tt\":0}]", Counts.days(all, 60));
        assertEquals(1, Counts.days(all, 1).split("\\{").length - 1);
    }
}
