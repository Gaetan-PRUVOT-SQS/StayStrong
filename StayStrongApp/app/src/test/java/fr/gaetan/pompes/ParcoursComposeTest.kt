package fr.gaetan.pompes

import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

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
        compose.onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.SetText) { saisie ->
            check(saisie(AnnotatedString("12")))
        }
        touche("Valider la série")
        compose.onNodeWithText("Jour 1 terminé !").assertIsDisplayed()
        assertEquals("S5: 12", store().getSessions().single().detailReps)

        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
        assertEquals(setOf(1), store().getJoursFaits("pompes", 1))
        assertEquals("S5: 12", store().getSessions().single().detailReps)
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
