package fr.gaetan.pompes

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    @Test
    fun unSnapshotIncompatibleNeModifiePasLesPreferences() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val prefs = context.getSharedPreferences("progression_import_test", Context.MODE_PRIVATE)
        try {
            prefs.edit().clear().commit()
            val store = ProgressionStore(prefs)
            store.marquerJourFait("tractions", 1, 1)
            store.setModeSombre(true)
            val snapshot = store.exporterJson()
            val avant = prefs.all.toMap()
            val incompatibles = listOf(
                JSONObject(snapshot).put("app", "Autre application"),
                JSONObject(snapshot).put("version", 4),
                JSONObject(snapshot).put("joursFaits", "absent"),
                JSONObject(snapshot).put("dernierExoId", "pompes"),
                JSONObject(snapshot).put("derniereSeanceComplete", JSONObject().put("niveau", 99).put("jour", 1))
            )
            incompatibles.forEach {
                assertFalse(store.importerJson(it.toString()))
                assertEquals(avant, prefs.all)
            }
            assertFalse(store.importerJson("$snapshot\n{}"))
            assertEquals(avant, prefs.all)
            assertFalse(store.importerJson("$snapshot\ntexte"))
            assertEquals(avant, prefs.all)
        } finally {
            prefs.edit().clear().commit()
        }
    }

    @Test
    fun litEncoreLAgendaHistoriqueEtConserveLaPonctuationDansLeNouveauFormat() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val prefs = context.getSharedPreferences("progression_agenda_test", Context.MODE_PRIVATE)
        try {
            prefs.edit().clear().putString("agenda_sessions", "2026-07-30|pompes|Pompes|1|1|S5: 14").commit()
            val store = ProgressionStore(prefs)
            assertEquals("S5: 14", store.getSessions().single().detailReps)
            val detail = "S5 : 14 | propre\nRepos : 60 s"
            store.marquerJourFait("pompes", 1, 2, detail)
            assertEquals(listOf("S5: 14", detail), ProgressionStore(prefs).getSessions().map { it.detailReps })
            val snapshot = store.exporterJson()
            assertTrue(store.importerJson(snapshot))
            assertEquals(listOf("S5: 14", detail), ProgressionStore(prefs).getSessions().map { it.detailReps })
        } finally {
            prefs.edit().clear().commit()
        }
    }
}
