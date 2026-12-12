package fr.gaetan.pompes

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.AnnotatedString
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@RunWith(AndroidJUnit4::class)
@Config(sdk = [28], qualifiers = "w400dp-h900dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ParcoursComposeTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun ouvreUnExerciceSonNiveauEtUnJourPuisRevientLeConsulter() {
        accueil()
        touche("Pompes", exact = true)
        compose.onNodeWithText("Niveaux débloqués jusqu'au 1").assertIsDisplayed()
        touche("Niveau 1")
        compose.onNodeWithText("Jour suggéré : Jour 1").assertIsDisplayed()
        touche("Jour 2")
        compose.onNodeWithText("Jour 2").assertIsDisplayed()
        touche("Jour 2", exact = true)
        compose.onNodeWithText("Tous les jours").assertIsDisplayed()
    }

    @Test
    fun afficheLAgendaPuisLesArticlesEtLeDetail() {
        accueil()
        touche("Agenda & historique")
        compose.onNodeWithText("Tes jours d'entraînement").assertIsDisplayed()
        touche("Agenda", exact = true)
        touche("Articles", exact = true)
        compose.onNodeWithText("Lire pour mieux", substring = true).assertIsDisplayed()
        val premier = compose.onAllNodes(hasText("Lire l'article", substring = true) and hasClickAction())[0]
        if (!premier.isDisplayed()) premier.performScrollTo()
        premier.performClick()
        compose.onNodeWithText(ArticlesData.articles.first().sousTitre).assertIsDisplayed()
    }

    @Test
    fun termineUneVraieSeanceEtNeLInscritPasDeuxFoisApresRecreation() {
        accueil()
        touche("Pompes", exact = true)
        touche("Niveau 1", exact = true)
        touche("Jour 1", exact = true)
        touche("Start", exact = true)
        compose.onNodeWithText("SÉRIE 1 / 5").assertIsDisplayed()

        repeat(4) {
            touche("Série terminée")
            touche("Passer le repos")
            touche("Série suivante")
        }
        saisirRepetitions("12")
        touche("Valider la série")
        compose.onNodeWithText("Jour 1 terminé !").assertIsDisplayed()
        assertEquals("S5: 12", store().getSessions().single().detailReps)

        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
        assertEquals(setOf(1), store().getJoursFaits("pompes", 1))
        assertEquals("S5: 12", store().getSessions().single().detailReps)
    }

    @Test
    fun circuitCompletSaisitLesCinqExercicesDansLeBonOrdre() {
        accueil()
        touche("Faire la séance complète")
        compose.onNodeWithText("Séance complète").assertIsDisplayed()
        touche("N2", exact = true)
        touche("J2", exact = true)
        compose.onNodeWithText("J2").assertIsSelected()
        touche("N1", exact = true)
        touche("J1", exact = true)
        compose.onNodeWithText("J1").assertIsSelected()
        touche("Démarrer la séance", exact = true)

        val ordre = listOf("tractions", "pompes", "squats", "killy", "gainage")
        for ((index, id) in ordre.withIndex()) {
            val exercice = ProgrammeData.getExercice(id)
            compose.onNodeWithText("Exercice ${index + 1} / 5").assertIsDisplayed()
            compose.onNodeWithText("${exercice.nom} · Niv. 1 · J1").assertIsDisplayed()
            val series = ProgrammeData.getJour(id, 1, 1).series
            for ((i, serie) in series.withIndex()) {
                if (serie is SerieTemps || serie is SerieTempsMax) {
                    val passer = compose.onNode(hasClickAction() and hasText("Passer le chrono"))
                    if (passer.isDisplayed()) passer.performClick()
                    compose.onNodeWithText("MAINTIEN TERMINÉ").assertIsDisplayed()
                }
                if (serie is SerieMax) {
                    saisirRepetitions("12")
                    touche("Valider la série")
                } else {
                    touche("Série terminée")
                }
                if (i != series.lastIndex) {
                    if (index == 0 && i == 0) {
                        touche("Pause", exact = true)
                        compose.onNodeWithText("EN PAUSE").assertIsDisplayed()
                        touche("Reprendre")
                        compose.onNodeWithText("REPOS").assertIsDisplayed()
                    }
                    touche("Passer le repos")
                    touche("Série suivante")
                }
            }
        }

        compose.onNodeWithText("Séance complète terminée !").assertIsDisplayed()
        assertEquals(ordre, store().getSessions().map { it.exerciceId })
        ordre.forEach { assertEquals(setOf(1), store().getJoursFaits(it, 1)) }
        assertEquals(PositionSeanceComplete(1, 1), store().getDerniereSeanceComplete())
        touche("Retour aux exercices", exact = true)
        compose.onNodeWithText("📅  Agenda & historique").assertExists()
        touche("Séance complète · N1 J1")
        compose.onNodeWithText("N1").assertIsSelected()
        compose.onNodeWithText("J1").assertIsSelected()
    }

    @Test
    fun testDePassageEtModeSombreSontPersistes() {
        accueil()
        val mode = compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
        mode.assertIsOff()
        mode.performClick()
        mode.assertIsOn()
        assertTrue(store().getModeSombre())

        touche("Pompes", exact = true)
        compose.onNodeWithText("Niveau 2  ·  verrouillé").assertExists()
        touche("Test pour débloquer le niveau 2", exact = true)
        compose.onNodeWithText("Niveau 1 → Niveau 2").assertIsDisplayed()
        touche("Pas encore, revenir", exact = true)
        compose.onNodeWithText("Niveau 2  ·  verrouillé").assertExists()
        assertEquals(1, store().getNiveauDebloque("pompes"))
        touche("Test pour débloquer le niveau 2", exact = true)
        touche("J'ai réussi le test", exact = true)
        compose.onNodeWithText("Niveaux débloqués jusqu'au 2").assertIsDisplayed()
        assertEquals(2, store().getNiveauDebloque("pompes"))
        compose.onNodeWithText("Niveau 2  ·  verrouillé").assertDoesNotExist()
        touche("Niveau 2", exact = true)
        compose.onNodeWithText("Tous les jours").assertIsDisplayed()

        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Commencer").performClick()
        mode.assertIsOn()
        assertEquals(2, store().getNiveauDebloque("pompes"))
        mode.performClick()
        mode.assertIsOff()
        assertFalse(store().getModeSombre())
    }

    @Test
    fun circuitPersonnaliseArreteNeMarqueAucunExerciceMaisConserveLaReprise() {
        accueil()
        touche("Faire la séance complète")
        touche("N2", exact = true)
        touche("J2", exact = true)
        touche("Démarrer la séance", exact = true)
        compose.onNodeWithText("Tractions · Niv. 2 · J2").assertIsDisplayed()
        touche("Série terminée")
        touche("Arrêter", exact = true)

        assertTrue(store().getSessions().isEmpty())
        assertTrue(store().getJoursFaits("tractions", 2).isEmpty())
        assertEquals(PositionExo("tractions", 2, 2), store().getDernierePositionExo())
        assertEquals(PositionSeanceComplete(2, 2), store().getDerniereSeanceComplete())
        touche("Séance complète · N2 J2")
        compose.onNodeWithText("N2").assertIsSelected()
        compose.onNodeWithText("J2").assertIsSelected()
    }

    @Test
    fun agendaAfficheLesSeriesMaxEtLesTotauxDuMoisChoisi() {
        accueil()
        store().marquerJourFait("pompes", 1, 1, "S5: 14")
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Commencer").performClick()
        touche("Agenda & historique")
        compose.onNodeWithText("1 entraînement(s) ce mois").assertExists()
        val detail = compose.onNodeWithText("Max : S5: 14")
        if (!detail.isDisplayed()) detail.performScrollTo()
        detail.assertIsDisplayed()

        val moisPrecedent = LocalDate.now().minusMonths(1)
            .format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.FRENCH))
            .replaceFirstChar { it.uppercase() }
        val precedent = compose.onNode(hasClickAction() and hasText("‹") and !hasText("Agenda"))
        if (!precedent.isDisplayed()) precedent.performScrollTo()
        precedent.performClick()
        compose.onNodeWithText(moisPrecedent).assertIsDisplayed()
        compose.onNodeWithText("0 entraînement(s) ce mois").assertExists()
        touche("›", exact = true)
        compose.onNodeWithText("1 entraînement(s) ce mois").assertExists()
    }

    @Test
    fun detailMaintienMontreLeTempsMaxEtLaPauseSansValiderLaSeance() {
        accueil()
        touche("Killy", exact = true)
        touche("Niveau 1", exact = true)
        touche("Jour 3", exact = true)
        compose.onNodeWithText("Pause minimum avant le jour suivant : 2 jours").assertIsDisplayed()
        val maximum = compose.onNodeWithText("max (min. 25 s)")
        if (!maximum.isDisplayed()) maximum.performScrollTo()
        maximum.assertIsDisplayed()
        touche("Jour 3", exact = true)
        compose.onNodeWithText("Tous les jours").assertIsDisplayed()
        touche("Jour 3", exact = true)
        touche("Start", exact = true)
        compose.onNodeWithText("Killy · Niv. 1 · J3").assertIsDisplayed()
        compose.onNodeWithText("MAINTIEN").assertIsDisplayed()
        touche("Pause", exact = true)
        compose.onNodeWithText("EN PAUSE").assertIsDisplayed()
        touche("Passer le chrono", exact = true)
        compose.onNodeWithText("MAINTIEN TERMINÉ").assertIsDisplayed()
        touche("Arrêter", exact = true)
        assertTrue(store().getJoursFaits("killy", 1).isEmpty())
    }

    @Test
    fun exporterDepuisLeRappelCopieEtPrepareLaMemeSauvegardeJson() {
        accueil()
        store().marquerJourFait("pompes", 1, 1, "S5: 14")
        store().sauverPositionExo("tractions", 1, 3)
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Commencer").performClick()
        assertTrue(store().fautRappelerExport())
        touche("Exporter maintenant", exact = true)

        val activity = compose.activity
        val shareChooser = checkNotNull(shadowOf(activity).nextStartedActivity)
        assertEquals(Intent.ACTION_CHOOSER, shareChooser.action)
        @Suppress("DEPRECATION")
        val partage = checkNotNull(shareChooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT))
        assertEquals(Intent.ACTION_SEND, partage.action)
        assertEquals("application/json", partage.type)
        val export = checkNotNull(partage.getStringExtra(Intent.EXTRA_TEXT))
        val clipboard = checkNotNull(activity.getSystemService(ClipboardManager::class.java))
        val pressePapiers = clipboard.primaryClip?.getItemAt(0)?.coerceToText(activity)?.toString()
        assertEquals(export, pressePapiers)

        val snapshot = parserExportJson(export)
        assertEquals("S5: 14", snapshot.sessions.single().detailReps)
        assertEquals(setOf(1), snapshot.joursFaits["pompes_n1"])
        assertEquals(PositionExo("tractions", 1, 3), snapshot.positionsExo["tractions"])
        assertEquals("tractions", snapshot.dernierExoId)
        assertFalse(store().fautRappelerExport())
    }

    @Test
    fun seanceDeGainageAttendUnVraiChronoEtEnregistreLeJourTermine() {
        accueil()
        touche("Gainage", exact = true)
        touche("Niveau 1", exact = true)
        touche("Jour 1", exact = true)
        val premierMaintien = compose.onAllNodes(hasText("Gainage facial · 15 s"))[0]
        if (!premierMaintien.isDisplayed()) premierMaintien.performScrollTo()
        premierMaintien.assertIsDisplayed()
        touche("Start", exact = true)
        compose.onNodeWithText("Gainage facial\n15 s").assertIsDisplayed()

        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(15))
        compose.onNodeWithText("MAINTIEN TERMINÉ").assertIsDisplayed()
        touche("Série terminée")
        repeat(8) {
            touche("Passer le repos")
            touche("Série suivante")
            touche("Passer le chrono", exact = true)
            touche("Série terminée")
        }
        compose.onNodeWithText("Jour 1 terminé !").assertIsDisplayed()
        assertEquals(setOf(1), store().getJoursFaits("gainage", 1))
        assertEquals("gainage", store().getSessions().single().exerciceId)
        assertEquals("", store().getSessions().single().detailReps)
    }

    private fun saisirRepetitions(texte: String) {
        compose.onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.SetText) { saisie ->
            check(saisie(AnnotatedString(texte)))
        }
    }

    private fun accueil() {
        val prefs = compose.activity.getSharedPreferences("progression", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        compose.onNodeWithText("Commencer").performClick()
        compose.onNode(hasText("Entraînement") and !hasClickAction()).assertIsDisplayed()
    }

    private fun store() = ProgressionStore(compose.activity.applicationContext)

    private fun touche(texte: String, exact: Boolean = false) {
        val noeud = compose.onNode(hasClickAction() and hasText(texte, substring = !exact))
        if (!noeud.isDisplayed()) noeud.performScrollTo()
        noeud.performClick()
    }
}
