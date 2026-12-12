package fr.gaetan.pompes

import java.time.LocalDate
import java.time.temporal.ChronoUnit

class ProgressionMemoire : ProgressionRepository {
    private val faits = mutableMapOf<String, MutableSet<Int>>()
    private val sessions = mutableListOf<SessionAgenda>()
    private val niveauxDebloques = mutableMapOf<String, Int>()
    private val positions = mutableMapOf<String, PositionExo>()
    private var derniereSeance: PositionSeanceComplete? = null
    private var dernierExoId: String? = null
    private var modeSombre = false
    private var dateDernierExport: String? = null
    var dateTest: String = LocalDate.now().toString()

    private fun cle(exerciceId: String, niveau: Int): String {
        return "${exerciceId}_n$niveau"
    }

    override fun getJoursFaits(exerciceId: String, niveau: Int): Set<Int> {
        return faits[cle(exerciceId, niveau)]?.toSet() ?: emptySet()
    }

    override fun marquerJourFait(
        exerciceId: String,
        niveau: Int,
        numeroJour: Int,
        detailReps: String
    ) {
        val set = faits.getOrPut(cle(exerciceId, niveau)) { mutableSetOf() }
        set.add(numeroJour)
        val nom = ProgrammeData.getExercice(exerciceId).nom
        sessions.add(
            SessionAgenda(
                date = dateTest,
                exerciceId = exerciceId,
                exerciceNom = nom,
                niveau = niveau,
                jourProgramme = numeroJour,
                detailReps = detailReps
            )
        )
        // mémorise aussi la position
        sauverPositionExo(exerciceId, niveau, numeroJour)
    }

    override fun getJourSuggere(exerciceId: String, niveau: Int): Int {
        val maxJours = ProgrammeData.nombreJours(exerciceId, niveau)
        val faitsNiveau = getJoursFaits(exerciceId, niveau)
        if (faitsNiveau.isEmpty()) {
            return 1
        }
        val max = faitsNiveau.maxOrNull() ?: 0
        if (max >= maxJours) {
            return maxJours
        }
        return max + 1
    }

    override fun getSessions(): List<SessionAgenda> = sessions.toList()

    override fun getDatesEntrainement(): Set<String> = sessions.map { it.date }.toSet()

    override fun verifierPause(exerciceId: String, niveau: Int): AlertePause? {
        return calculerAlertePause(getSessions(), exerciceId, niveau, LocalDate.parse(dateTest))
    }

    override fun getNiveauDebloque(exerciceId: String): Int {
        return niveauxDebloques[exerciceId] ?: 1
    }

    override fun validerTestPassage(exerciceId: String, depuisNiveau: Int): Boolean {
        val test = TestsPassage.getTest(exerciceId, depuisNiveau) ?: return false
        val actuel = getNiveauDebloque(exerciceId)
        if (depuisNiveau > actuel) {
            return false
        }
        if (test.versNiveau > actuel) {
            niveauxDebloques[exerciceId] = test.versNiveau
        }
        return true
    }

    override fun exporterJson(): String {
        return construireExportJson(
            getSessions(),
            niveauxDebloques.toMap(),
            faitsExport(),
            positions.toMap(),
            derniereSeance,
            dernierExoId
        )
    }

    private fun faitsExport(): Map<String, Set<Int>> {
        return faits.mapValues { it.value.toSet() }
    }

    override fun importerJson(json: String): Boolean {
        return try {
            val data = parserExportJson(json)
            sessions.clear()
            sessions.addAll(data.sessions)
            niveauxDebloques.clear()
            niveauxDebloques.putAll(data.niveauxDebloques)
            faits.clear()
            data.joursFaits.forEach { (k, v) ->
                faits[k] = v.toMutableSet()
            }
            positions.clear()
            positions.putAll(data.positionsExo)
            dernierExoId = data.dernierExoId
            derniereSeance = data.derniereSeanceComplete
            true
        } catch (e: Exception) {
            false
        }
    }

    override fun sauverPositionExo(exerciceId: String, niveau: Int, jour: Int) {
        positions[exerciceId] = PositionExo(exerciceId, niveau, jour)
        dernierExoId = exerciceId
    }

    override fun getPositionExo(exerciceId: String): PositionExo? {
        return positions[exerciceId]
    }

    override fun getDernierePositionExo(): PositionExo? {
        val id = dernierExoId ?: return null
        return positions[id]
    }

    override fun sauverDerniereSeanceComplete(niveau: Int, jour: Int) {
        derniereSeance = PositionSeanceComplete(niveau, jour)
    }

    override fun getDerniereSeanceComplete(): PositionSeanceComplete? {
        return derniereSeance
    }

    override fun getModeSombre(): Boolean = modeSombre

    override fun setModeSombre(actif: Boolean) {
        modeSombre = actif
    }

    override fun noterExportFait() {
        dateDernierExport = dateTest
    }

    override fun fautRappelerExport(): Boolean {
        if (sessions.isEmpty()) {
            return false
        }
        val dernier = dateDernierExport
        if (dernier == null || dernier.isEmpty()) {
            return true
        }
        return try {
            val d = LocalDate.parse(dernier)
            val auj = LocalDate.parse(dateTest)
            ChronoUnit.DAYS.between(d, auj) >= 14
        } catch (e: Exception) {
            true
        }
    }
}
