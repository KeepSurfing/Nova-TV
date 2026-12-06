package dev.plume

import android.os.Looper
import android.view.View
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 0.12.0: the Discover preview is synthetic, switched off by default, and keeps each member to their own events. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NovaDiscoverPreviewTest {
    @Test fun theRowsNameSyntheticMembersAndKeepEachToTheirOwnTaste() {
        val rows=DiscoverPreview.rows(true).toMap()
        assertTrue(rows.getValue("Nature des données").contains("Synthétiques"))
        assertTrue("member A is offered science fiction first: ${rows["Membre A"]}",rows.getValue("Membre A").startsWith("Titre synthétique SF"))
        assertTrue("member B is offered drama first: ${rows["Membre B"]}",rows.getValue("Membre B").startsWith("Titre synthétique Drame"))
        assertNotNull(rows["Ensemble"])
        assertTrue(DiscoverPreview.rows(false).toMap().getValue("Privacy").contains("own events"))
        assertTrue("no real name or address leaves the fixtures",DiscoverPreview.rows(true).none {"@" in it.second || "http" in it.second})
    }

    @Test fun theDiagnosticTabIsAbsentUntilThePreviewIsSwitchedOn() {
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try {
            val a=ctrl.get();val clock=shadowOf(Looper.getMainLooper());clock.idleFor(Duration.ofMillis(500))
            assertFalse("off by default",a.prefs.getBoolean("discover_preview",false))
            a.go("diag:watch");clock.idleFor(Duration.ofMillis(500))
            assertNull(a.ui.findViewWithTag<View>("diag:discover"))
            a.prefs.edit().putBoolean("discover_preview",true).commit()
            a.go("diag:discover");clock.idleFor(Duration.ofMillis(500))
            assertNotNull(a.ui.findViewWithTag<View>("diag:discover"))
            assertEquals("diag:discover",a.page)
        } finally {ctrl.pause().stop().destroy()}
    }
}
