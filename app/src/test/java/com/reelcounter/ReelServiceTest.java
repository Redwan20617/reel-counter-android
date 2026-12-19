package com.reelcounter;

import static org.junit.Assert.*;
import org.junit.Test;

public class ReelServiceTest {
    @Test public void platforms() {
        assertEquals("fb", ReelService.platform("com.facebook.katana"));
        assertEquals("yt", ReelService.platform("com.google.android.youtube"));
        assertEquals("ig", ReelService.platform("com.instagram.android"));
        assertEquals("tt", ReelService.platform("com.zhiliaoapp.musically"));
        assertEquals("tt", ReelService.platform("com.ss.android.ugc.trill"));
        assertNull(ReelService.platform("com.whatsapp"));
    }

    @Test public void reelViews() {
        assertTrue(ReelService.reelView("yt", "com.google.android.youtube:id/reel_recycler", 1500, 2400));
        assertTrue(ReelService.reelView("ig", "com.instagram.android:id/clips_viewer_view_pager", 1500, 2400));
        assertTrue(ReelService.reelView("yt", null, 2300, 2400));   // full-screen player, no name
        assertFalse(ReelService.reelView("yt", "com.google.android.youtube:id/results", 1900, 2400)); // home feed
        assertTrue(ReelService.reelView("tt", null, 100, 2400));
    }
}
