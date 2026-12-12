package fr.gaetan.pompes

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProgressionStoreAndroidTest {
    @Test
    fun restaurerLeSnapshotSansConserverLesPositionsOuJoursAbsents() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val prefs = context.getSharedPreferences("progression_test", Context.MODE_PRIVATE)
        try {
            prefs.edit().clear().commit()
            val store = ProgressionStore(prefs)
            store.sauverPositionExo("pompes", 1, 2)
            store.sauverPositionExo("tractions", 1, 3)
            val snapshot = store.exporterJson()
            store.marquerJourFait("tractions", 1, 1)
            store.sauverDerniereSeanceComplete(1, 1)
            store.setModeSombre(true)
            assertTrue(store.importerJson(snapshot))
            assertEquals("tractions", store.getDernierePositionExo()?.exerciceId)
            assertEquals(3, store.getDernierePositionExo()?.jour)
            assertTrue(store.getJoursFaits("tractions", 1).isEmpty())
            assertTrue(store.getSessions().isEmpty())
            assertNull(store.getDerniereSeanceComplete())
            assertTrue(store.getModeSombre())
        } finally {
            prefs.edit().clear().commit()
        }
    }
}
