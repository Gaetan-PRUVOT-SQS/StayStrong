package fr.gaetan.pompes

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
@Config(sdk = [28])
class ProgressionStockageTest {
    private val contexte: Context get() = ApplicationProvider.getApplicationContext()
    private val prefs get() = contexte.getSharedPreferences("stockage_test", Context.MODE_PRIVATE)

    @Before
    fun repartirSansDonnees() {
        prefs.edit().clear().commit()
    }

    @Test
    fun progressionPersistanteEtSuggestionParExercice() {
        val store = ProgressionStore(prefs)
        assertEquals(1, store.getJourSuggere("pompes", 1))
        assertNull(store.getPositionExo("pompes"))
        assertNull(store.getDernierePositionExo())
        assertNull(store.getDerniereSeanceComplete())
        assertFalse(store.getModeSombre())

        store.marquerJourFait("pompes", 1, 1, "S5 : 14 | propre\nRepos : 60 s")
        store.marquerJourFait("pompes", 1, 2)
        store.marquerJourFait("squats", 5, 3)
        store.sauverDerniereSeanceComplete(1, 2)
        store.setModeSombre(true)
        val recharge = ProgressionStore(prefs)
        assertEquals(setOf(1, 2), recharge.getJoursFaits("pompes", 1))
        assertEquals(3, recharge.getJourSuggere("pompes", 1))
        assertEquals(3, recharge.getJourSuggere("squats", 5))
        assertEquals(1, recharge.getJourSuggere("tractions", 1))
        assertEquals(PositionExo("squats", 5, 3), recharge.getDernierePositionExo())
        assertEquals(PositionSeanceComplete(1, 2), recharge.getDerniereSeanceComplete())
        assertEquals(setOf(LocalDate.now().toString()), recharge.getDatesEntrainement())
        assertEquals("S5 : 14 | propre\nRepos : 60 s", recharge.getSessions().first().detailReps)
        assertEquals(1L, recharge.verifierPause("pompes", 1)?.joursRestants)
        assertTrue(recharge.getModeSombre())
    }

    @Test
    fun restaureUnExportAvecLesSessionsEtRemplaceSeulementLaProgression() {
        val store = ProgressionStore(prefs)
        store.marquerJourFait("tractions", 1, 1, "S5: 7")
        store.sauverDerniereSeanceComplete(1, 2)
        val snapshot = store.exporterJson()
        val sessions = store.getSessions()

        store.marquerJourFait("pompes", 1, 2)
        store.sauverDerniereSeanceComplete(1, 1)
        store.setModeSombre(true)
        store.noterExportFait()
        val avant = prefs.all.toMap()
        assertFalse(store.importerJson("""{"app":"Journal","version":3,"sessions":[]}"""))
        assertEquals(avant, prefs.all)

        assertTrue(store.importerJson(snapshot))
        assertEquals(sessions, store.getSessions())
        assertTrue(store.getJoursFaits("pompes", 1).isEmpty())
        assertEquals(PositionExo("tractions", 1, 1), store.getDernierePositionExo())
        assertEquals(PositionSeanceComplete(1, 2), store.getDerniereSeanceComplete())
        assertTrue(store.getModeSombre())
        assertFalse(store.fautRappelerExport())
    }

    @Test
    fun litEncoreLAncienAgendaEtEnregistreLaProchaineSeanceSansAmbiguite() {
        prefs.edit().putString("agenda_sessions", "2026-07-30|pompes|Pompes|1|1|S5: 14\nligne incomplète").commit()
        val store = ProgressionStore(prefs)
        assertEquals(SessionAgenda("2026-07-30", "pompes", "Pompes", 1, 1, "S5: 14"), store.getSessions().single())
        store.marquerJourFait("pompes", 1, 2, "S5: 15 | propre\nRepos : 60 s")
        val relu = ProgressionStore(prefs).getSessions()
        assertEquals(2, relu.size)
        assertEquals("S5: 14", relu[0].detailReps)
        assertEquals("S5: 15 | propre\nRepos : 60 s", relu[1].detailReps)
    }

    @Test
    fun passageDeNiveauEtRappelRespectentLeurEtatPersistant() {
        val store = ProgressionStore(prefs)
        assertFalse(store.fautRappelerExport())
        assertNull(store.verifierPause("pompes", 1))
        assertEquals(1, store.getNiveauDebloque("pompes"))
        assertFalse(store.validerTestPassage("pompes", 2))
        assertFalse(store.validerTestPassage("pompes", 999))
        assertTrue(store.validerTestPassage("pompes", 1))
        assertTrue(store.validerTestPassage("pompes", 1))
        assertEquals(2, ProgressionStore(prefs).getNiveauDebloque("pompes"))

        store.marquerJourFait("pompes", 1, 1)
        assertTrue(store.fautRappelerExport())
        store.noterExportFait()
        assertFalse(store.fautRappelerExport())
        prefs.edit().putString("date_dernier_export", LocalDate.now().minusDays(13).toString()).commit()
        assertFalse(store.fautRappelerExport())
        prefs.edit().putString("date_dernier_export", LocalDate.now().minusDays(14).toString()).commit()
        assertTrue(store.fautRappelerExport())
    }
}
