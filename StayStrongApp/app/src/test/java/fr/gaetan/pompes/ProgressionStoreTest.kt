package fr.gaetan.pompes

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressionStoreTest {

    @Test
    fun sansHistoriqueSuggereJour1() {
        val store = ProgressionMemoire()
        assertEquals(1, store.getJourSuggere("pompes", 1))
        assertTrue(store.getJoursFaits("pompes", 1).isEmpty())
    }

    @Test
    fun progressionSepareeParExercice() {
        val store = ProgressionMemoire()
        store.marquerJourFait("pompes", 1, 3)
        store.marquerJourFait("squats", 1, 1)
        assertEquals(4, store.getJourSuggere("pompes", 1))
        assertEquals(2, store.getJourSuggere("squats", 1))
    }

    @Test
    fun progressionSepareeParNiveau() {
        val store = ProgressionMemoire()
        store.marquerJourFait("squats", 1, 6)
        store.marquerJourFait("squats", 2, 1)
        assertEquals(6, store.getJourSuggere("squats", 1))
        assertEquals(2, store.getJourSuggere("squats", 2))
    }

    @Test
    fun squatsNiveau5PlafonneATroisJours() {
        val store = ProgressionMemoire()
        store.marquerJourFait("squats", 5, 3)
        assertEquals(3, store.getJourSuggere("squats", 5))
    }

    @Test
    fun agendaEnregistreLesSeances() {
        val store = ProgressionMemoire()
        store.dateTest = "2026-07-30"
        store.marquerJourFait("pompes", 1, 1)
        store.marquerJourFait("tractions", 2, 3)
        val sessions = store.getSessions()
        assertEquals(2, sessions.size)
        assertEquals(setOf("2026-07-30"), store.getDatesEntrainement())
        assertEquals("Pompes", sessions[0].exerciceNom)
        assertEquals(1, sessions[0].jourProgramme)
        assertEquals("Tractions", sessions[1].exerciceNom)
    }

    @Test
    fun alertePauseSiTropTot() {
        val store = ProgressionMemoire()
        // jour 1 pompes a 1 jour de pause min
        store.dateTest = "2026-07-30"
        store.marquerJourFait("pompes", 1, 1)
        store.dateTest = "2026-07-30" // même jour
        val alerte = store.verifierPause("pompes", 1)
        assertTrue(alerte != null)
        assertTrue(alerte!!.joursRestants >= 1)
    }

    @Test
    fun pasDAlerteApresPause() {
        val store = ProgressionMemoire()
        store.dateTest = "2026-07-28"
        store.marquerJourFait("pompes", 1, 1)
        store.dateTest = "2026-07-30"
        val alerte = store.verifierPause("pompes", 1)
        assertNull(alerte)
    }

    @Test
    fun mémorisePositionExoEtSeanceComplete() {
        val store = ProgressionMemoire()
        store.sauverPositionExo("pompes", 2, 4)
        store.sauverDerniereSeanceComplete(3, 2)
        val pos = store.getPositionExo("pompes")
        assertTrue(pos != null)
        assertEquals(2, pos!!.niveau)
        assertEquals(4, pos.jour)
        val derniere = store.getDernierePositionExo()
        assertEquals("pompes", derniere!!.exerciceId)
        val sc = store.getDerniereSeanceComplete()
        assertEquals(3, sc!!.niveau)
        assertEquals(2, sc.jour)
    }

    @Test
    fun exportImportConservePositions() {
        val store = ProgressionMemoire()
        store.dateTest = "2026-07-30"
        store.marquerJourFait("tractions", 1, 2)
        store.sauverDerniereSeanceComplete(1, 3)
        val json = store.exporterJson()
        val store2 = ProgressionMemoire()
        assertTrue(store2.importerJson(json))
        val pos = store2.getPositionExo("tractions")
        assertEquals(1, pos!!.niveau)
        assertEquals(2, pos.jour)
        assertEquals(3, store2.getDerniereSeanceComplete()!!.jour)
    }

    @Test
    fun modeSombreParDefautFaux() {
        val store = ProgressionMemoire()
        assertTrue(!store.getModeSombre())
        store.setModeSombre(true)
        assertTrue(store.getModeSombre())
    }

    @Test
    fun rappelExportApresSeanceSansExport() {
        val store = ProgressionMemoire()
        store.dateTest = "2026-07-30"
        assertTrue(!store.fautRappelerExport())
        store.marquerJourFait("pompes", 1, 1)
        assertTrue(store.fautRappelerExport())
        store.noterExportFait()
        assertTrue(!store.fautRappelerExport())
    }

    @Test
    fun detailRepsConserveAExportImport() {
        val store = ProgressionMemoire()
        store.dateTest = "2026-07-30"
        store.marquerJourFait("pompes", 1, 1, "S5: 14")
        val json = store.exporterJson()
        val store2 = ProgressionMemoire()
        assertTrue(store2.importerJson(json))
        assertEquals("S5: 14", store2.getSessions()[0].detailReps)
    }
    @Test
    fun exportImportConserveLeDernierExerciceRevisite() {
        val source = ProgressionMemoire()
        source.sauverPositionExo("tractions", 1, 1)
        source.sauverPositionExo("pompes", 1, 1)
        source.sauverPositionExo("tractions", 1, 2)
        val destination = ProgressionMemoire()
        assertTrue(destination.importerJson(source.exporterJson()))
        assertEquals("tractions", destination.getDernierePositionExo()?.exerciceId)
        assertEquals(2, destination.getDernierePositionExo()?.jour)
    }
    @Test
    fun accepteLesExportsVersion2EtRetrouveLeDernierExerciceTermine() {
        val source = ProgressionMemoire()
        source.marquerJourFait("tractions", 1, 2)
        source.marquerJourFait("pompes", 1, 1)
        val export = JSONObject(source.exporterJson()).put("version", 2)
        export.remove("dernierExoId")
        val restore = ProgressionMemoire()
        assertTrue(restore.importerJson(export.toString()))
        assertEquals(PositionExo("pompes", 1, 1), restore.getDernierePositionExo())
        assertEquals(source.getSessions(), restore.getSessions())
    }

    @Test
    fun retrouveUnePositionVersion2MemeSansSeanceTerminee() {
        val source = ProgressionMemoire()
        source.sauverPositionExo("pompes", 1, 2)
        val export = JSONObject(source.exporterJson()).put("version", 2)
        export.remove("dernierExoId")
        val restore = ProgressionMemoire()
        assertTrue(restore.importerJson(export.toString()))
        assertTrue(restore.getSessions().isEmpty())
        assertEquals(PositionExo("pompes", 1, 2), restore.getDernierePositionExo())
    }

    @Test
    fun refuseUneSeanceOuUnePositionInvalideAvantDeRemplacer() {
        val store = ProgressionMemoire()
        store.marquerJourFait("tractions", 1, 2)
        val export = store.exporterJson()
        val dateImpossible = JSONObject(export)
        dateImpossible.getJSONArray("sessions").getJSONObject(0).put("date", "2026-02-30")
        val jourInconnu = JSONObject(export)
        jourInconnu.getJSONObject("positionsExo").getJSONObject("tractions").put("jour", 99)
        val niveauInconnu = JSONObject(export)
        niveauInconnu.getJSONObject("niveauxDebloques").put("tractions", 99)
        val exerciceInconnu = JSONObject(export)
        exerciceInconnu.getJSONObject("positionsExo").put("autre", JSONObject().put("niveau", 1).put("jour", 1))
        listOf(dateImpossible, jourInconnu, niveauInconnu, exerciceInconnu).forEach {
            assertFalse(store.importerJson(it.toString()))
            assertEquals(PositionExo("tractions", 1, 2), store.getDernierePositionExo())
            assertEquals(setOf(2), store.getJoursFaits("tractions", 1))
            assertEquals(1, store.getSessions().size)
        }
    }
    @Test
    fun refuseToutContenuApresLeSnapshotSaufEspacesJson() {
        val store = ProgressionMemoire()
        store.marquerJourFait("tractions", 1, 2)
        val export = store.exporterJson()
        val destination = ProgressionMemoire()
        assertTrue(destination.importerJson("$export \t\r\n"))
        assertFalse(destination.importerJson("$export {}"))
        assertFalse(destination.importerJson("$export texte"))
        assertFalse(destination.importerJson("$export\u0000"))
        assertEquals(store.getSessions(), destination.getSessions())
    }
}
