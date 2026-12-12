package fr.gaetan.pompes

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

data class SessionAgenda(
    val date: String,
    val exerciceId: String,
    val exerciceNom: String,
    val niveau: Int,
    val jourProgramme: Int,
    // ex. "S5: 14" pour les séries max
    val detailReps: String = ""
)

data class AlertePause(
    val message: String,
    val joursRestants: Long
)

// dernière position mémorisée pour un exercice
data class PositionExo(
    val exerciceId: String,
    val niveau: Int,
    val jour: Int
)

// dernière séance complète (niveau + jour communs)
data class PositionSeanceComplete(
    val niveau: Int,
    val jour: Int
)

interface ProgressionRepository {
    fun getJoursFaits(exerciceId: String, niveau: Int): Set<Int>
    fun marquerJourFait(
        exerciceId: String,
        niveau: Int,
        numeroJour: Int,
        detailReps: String = ""
    )
    fun getJourSuggere(exerciceId: String, niveau: Int): Int
    fun getSessions(): List<SessionAgenda>
    fun getDatesEntrainement(): Set<String>
    fun verifierPause(exerciceId: String, niveau: Int): AlertePause?
    fun getNiveauDebloque(exerciceId: String): Int
    fun validerTestPassage(exerciceId: String, depuisNiveau: Int): Boolean
    fun exporterJson(): String
    fun importerJson(json: String): Boolean

    // reprendre
    fun sauverPositionExo(exerciceId: String, niveau: Int, jour: Int)
    fun getPositionExo(exerciceId: String): PositionExo?
    fun getDernierePositionExo(): PositionExo?
    fun sauverDerniereSeanceComplete(niveau: Int, jour: Int)
    fun getDerniereSeanceComplete(): PositionSeanceComplete?

    // mode sombre
    fun getModeSombre(): Boolean
    fun setModeSombre(actif: Boolean)

    // rappel d'export JSON (tous les 14 jours)
    fun noterExportFait()
    fun fautRappelerExport(): Boolean
}

class ProgressionStore internal constructor(
    private val prefs: SharedPreferences
) : ProgressionRepository {
    constructor(context: Context) : this(
        context.getSharedPreferences("progression", Context.MODE_PRIVATE)
    )

    private fun cle(exerciceId: String, niveau: Int): String {
        return "jours_faits_${exerciceId}_n$niveau"
    }

    override fun getJoursFaits(exerciceId: String, niveau: Int): Set<Int> {
        val texte = prefs.getString(cle(exerciceId, niveau), "") ?: ""
        if (texte.isEmpty()) {
            return emptySet()
        }
        return texte.split(",").map { it.toInt() }.toSet()
    }

    override fun marquerJourFait(
        exerciceId: String,
        niveau: Int,
        numeroJour: Int,
        detailReps: String
    ) {
        val jours = getJoursFaits(exerciceId, niveau) + numeroJour
        val session = SessionAgenda(
            LocalDate.now().toString(),
            exerciceId,
            ProgrammeData.getExercice(exerciceId).nom,
            niveau,
            numeroJour,
            detailReps
        )
        prefs.edit()
            .putString(cle(exerciceId, niveau), jours.sorted().joinToString(","))
            .putString("agenda_sessions", encoderSessions(getSessions() + session).toString())
            .putString("pos_$exerciceId", "$niveau|$numeroJour")
            .putString("dernier_exo_id", exerciceId)
            .apply()
    }

    override fun getJourSuggere(exerciceId: String, niveau: Int): Int {
        val maxJours = ProgrammeData.nombreJours(exerciceId, niveau)
        val faits = getJoursFaits(exerciceId, niveau)
        if (faits.isEmpty()) return 1
        val max = faits.maxOrNull() ?: 0
        if (max >= maxJours) return maxJours
        return max + 1
    }

    override fun getSessions(): List<SessionAgenda> {
        val texte = prefs.getString("agenda_sessions", "") ?: ""
        if (texte.isEmpty()) return emptyList()
        if (texte.startsWith("[")) return lireSessions(JSONArray(texte))
        // Format historique : migré vers JSON à la prochaine écriture.
        return texte.lineSequence().mapNotNull { ligne ->
            val champs = ligne.split('|', limit = 6)
            if (champs.size < 5) return@mapNotNull null
            val niveau = champs[3].toIntOrNull() ?: return@mapNotNull null
            val jour = champs[4].toIntOrNull() ?: return@mapNotNull null
            SessionAgenda(champs[0], champs[1], champs[2], niveau, jour, champs.getOrElse(5) { "" })
        }.toList()
    }

    override fun getDatesEntrainement(): Set<String> = getSessions().map { it.date }.toSet()

    override fun verifierPause(exerciceId: String, niveau: Int): AlertePause? {
        return calculerAlertePause(getSessions(), exerciceId, niveau, LocalDate.now())
    }

    override fun getNiveauDebloque(exerciceId: String): Int {
        return prefs.getInt("niveau_max_$exerciceId", 1)
    }

    override fun validerTestPassage(exerciceId: String, depuisNiveau: Int): Boolean {
        val test = TestsPassage.getTest(exerciceId, depuisNiveau) ?: return false
        val actuel = getNiveauDebloque(exerciceId)
        if (depuisNiveau > actuel) return false
        if (test.versNiveau > actuel) {
            prefs.edit().putInt("niveau_max_$exerciceId", test.versNiveau).apply()
        }
        return true
    }

    override fun exporterJson(): String {
        val niveaux = mutableMapOf<String, Int>()
        val joursFaits = mutableMapOf<String, Set<Int>>()
        val positions = mutableMapOf<String, PositionExo>()
        ProgrammeData.exercices.forEach { exo ->
            niveaux[exo.id] = getNiveauDebloque(exo.id)
            exo.niveaux.forEach { n ->
                val faits = getJoursFaits(exo.id, n.numero)
                if (faits.isNotEmpty()) {
                    joursFaits["${exo.id}_n${n.numero}"] = faits
                }
            }
            val pos = getPositionExo(exo.id)
            if (pos != null) {
                positions[exo.id] = pos
            }
        }
        return construireExportJson(
            getSessions(),
            niveaux,
            joursFaits,
            positions,
            getDerniereSeanceComplete(),
            prefs.getString("dernier_exo_id", null)
        )
    }

    override fun importerJson(json: String): Boolean {
        return try {
            val data = parserExportJson(json)
            val agenda = encoderSessions(data.sessions).toString()
            val editor = prefs.edit()
            ProgrammeData.exercices.forEach { exo ->
                editor.remove("niveau_max_${exo.id}")
                editor.remove("pos_${exo.id}")
                exo.niveaux.forEach { niveau -> editor.remove(cle(exo.id, niveau.numero)) }
            }
            editor.remove("pos_seance_complete")
            editor.remove("dernier_exo_id")
            editor.putString("agenda_sessions", agenda)
            data.niveauxDebloques.forEach { (id, niv) ->
                editor.putInt("niveau_max_$id", niv)
            }
            data.joursFaits.forEach { (cleFaits, set) ->
                // cle export : pompes_n1 → clé prefs : jours_faits_pompes_n1
                editor.putString("jours_faits_$cleFaits", set.sorted().joinToString(","))
            }
            data.positionsExo.forEach { (id, pos) ->
                editor.putString("pos_$id", "${pos.niveau}|${pos.jour}")
            }
            val sc = data.derniereSeanceComplete
            if (sc != null) {
                editor.putString("pos_seance_complete", "${sc.niveau}|${sc.jour}")
            }
            data.dernierExoId?.let { editor.putString("dernier_exo_id", it) }
            editor.apply()
            true
        } catch (e: Exception) {
            false
        }
    }

    override fun sauverPositionExo(exerciceId: String, niveau: Int, jour: Int) {
        prefs.edit()
            .putString("pos_$exerciceId", "$niveau|$jour")
            .putString("dernier_exo_id", exerciceId)
            .apply()
    }

    override fun getPositionExo(exerciceId: String): PositionExo? {
        val texte = prefs.getString("pos_$exerciceId", null) ?: return null
        val parts = texte.split("|")
        if (parts.size != 2) return null
        return try {
            PositionExo(
                exerciceId = exerciceId,
                niveau = parts[0].toInt(),
                jour = parts[1].toInt()
            )
        } catch (e: Exception) {
            null
        }
    }

    override fun getDernierePositionExo(): PositionExo? {
        val id = prefs.getString("dernier_exo_id", null) ?: return null
        return getPositionExo(id)
    }

    override fun sauverDerniereSeanceComplete(niveau: Int, jour: Int) {
        prefs.edit().putString("pos_seance_complete", "$niveau|$jour").apply()
    }

    override fun getDerniereSeanceComplete(): PositionSeanceComplete? {
        val texte = prefs.getString("pos_seance_complete", null) ?: return null
        val parts = texte.split("|")
        if (parts.size != 2) return null
        return try {
            PositionSeanceComplete(niveau = parts[0].toInt(), jour = parts[1].toInt())
        } catch (e: Exception) {
            null
        }
    }

    override fun getModeSombre(): Boolean {
        return prefs.getBoolean("mode_sombre", false)
    }

    override fun setModeSombre(actif: Boolean) {
        prefs.edit().putBoolean("mode_sombre", actif).apply()
    }

    override fun noterExportFait() {
        prefs.edit().putString("date_dernier_export", LocalDate.now().toString()).apply()
    }

    override fun fautRappelerExport(): Boolean {
        val sessions = getSessions()
        if (sessions.isEmpty()) {
            return false
        }
        val dernier = prefs.getString("date_dernier_export", null)
        if (dernier == null || dernier.isEmpty()) {
            return true
        }
        return try {
            val d = LocalDate.parse(dernier)
            ChronoUnit.DAYS.between(d, LocalDate.now()) >= 14
        } catch (e: Exception) {
            true
        }
    }
}

data class ExportData(
    val sessions: List<SessionAgenda>,
    val niveauxDebloques: Map<String, Int>,
    val joursFaits: Map<String, Set<Int>>,
    val positionsExo: Map<String, PositionExo> = emptyMap(),
    val derniereSeanceComplete: PositionSeanceComplete? = null,
    val dernierExoId: String? = null
)

fun construireExportJson(
    sessions: List<SessionAgenda>,
    niveauxDebloques: Map<String, Int>,
    joursFaits: Map<String, Set<Int>>,
    positionsExo: Map<String, PositionExo> = emptyMap(),
    derniereSeanceComplete: PositionSeanceComplete? = null,
    dernierExoId: String? = null
): String {
    val root = JSONObject()
    root.put("app", "Stay Strong")
    root.put("version", 3)
    root.put("exporteLe", LocalDate.now().toString())

    root.put("sessions", encoderSessions(sessions))

    val niv = JSONObject()
    niveauxDebloques.forEach { (k, v) -> niv.put(k, v) }
    root.put("niveauxDebloques", niv)

    val jf = JSONObject()
    joursFaits.forEach { (k, set) ->
        val a = JSONArray()
        set.sorted().forEach { a.put(it) }
        jf.put(k, a)
    }
    root.put("joursFaits", jf)

    // positions pour reprendre
    val pos = JSONObject()
    positionsExo.forEach { (id, p) ->
        val o = JSONObject()
        o.put("niveau", p.niveau)
        o.put("jour", p.jour)
        pos.put(id, o)
    }
    root.put("positionsExo", pos)
    dernierExoId?.let { root.put("dernierExoId", it) }

    if (derniereSeanceComplete != null) {
        val sc = JSONObject()
        sc.put("niveau", derniereSeanceComplete.niveau)
        sc.put("jour", derniereSeanceComplete.jour)
        root.put("derniereSeanceComplete", sc)
    }

    return root.toString(2)
}

private fun encoderSessions(sessions: List<SessionAgenda>): JSONArray {
    val arr = JSONArray()
    sessions.forEach { s ->
        val o = JSONObject()
        o.put("date", s.date)
        o.put("exerciceId", s.exerciceId)
        o.put("exerciceNom", s.exerciceNom)
        o.put("niveau", s.niveau)
        o.put("jourProgramme", s.jourProgramme)
        if (s.detailReps.isNotEmpty()) {
            o.put("detailReps", s.detailReps)
        }
        arr.put(o)
    }
    return arr

}

private fun entier(value: Any): Int = when (value) {
    is Int -> value
    is Long -> value.toInt().also { require(it.toLong() == value) }
    else -> throw IllegalArgumentException("Un entier est attendu")
}

private fun JSONObject.chaine(cle: String): String = get(cle) as? String
    ?: throw IllegalArgumentException("Une chaîne est attendue : $cle")

private fun lireSessions(arr: JSONArray): List<SessionAgenda> = List(arr.length()) { i ->
    val o = arr.getJSONObject(i)
    SessionAgenda(
        date = o.chaine("date"),
        exerciceId = o.chaine("exerciceId"),
        exerciceNom = o.chaine("exerciceNom"),
        niveau = entier(o.get("niveau")),
        jourProgramme = entier(o.get("jourProgramme")),
        detailReps = if (o.has("detailReps")) o.chaine("detailReps") else ""
    )
}

fun parserExportJson(json: String): ExportData {
    require('\u0000' !in json)
    val flux = JSONTokener(json)
    val root = flux.nextValue() as? JSONObject
        ?: throw IllegalArgumentException("Un objet JSON est attendu")
    while (flux.more()) {
        require(flux.next() in " \t\n\r") { "Contenu après la sauvegarde" }
    }
    require(root.chaine("app") == "Stay Strong")
    val version = entier(root.get("version"))
    // Les exports publiés dans l'historique du projet commencent à la version 2.
    require(version == 2 || version == 3)
    LocalDate.parse(root.chaine("exporteLe"))

    val exercices = ProgrammeData.exercices.associateBy { it.id }
    val joursParCle = exercices.values.flatMap { exercice ->
        exercice.niveaux.map { niveau ->
            "${exercice.id}_n${niveau.numero}" to niveau.jours.map { it.numero }.toSet()
        }
    }.toMap()
    fun verifierPosition(id: String, niveau: Int, jour: Int) {
        require(joursParCle["${id}_n$niveau"]?.contains(jour) == true)
    }

    val sessions = lireSessions(root.getJSONArray("sessions"))
    sessions.forEach {
        LocalDate.parse(it.date)
        verifierPosition(it.exerciceId, it.niveau, it.jourProgramme)
    }

    val niveaux = mutableMapOf<String, Int>()
    val nivObj = root.getJSONObject("niveauxDebloques")
    nivObj.keys().forEach { id ->
        val niveau = entier(nivObj.get(id))
        require(exercices[id]?.niveaux?.any { it.numero == niveau } == true)
        niveaux[id] = niveau
    }

    val jours = mutableMapOf<String, Set<Int>>()
    val jf = root.getJSONObject("joursFaits")
    jf.keys().forEach { cle ->
        val permis = requireNotNull(joursParCle[cle])
        val arr = jf.getJSONArray(cle)
        jours[cle] = (0 until arr.length()).map { entier(arr.get(it)) }.toSet().also {
            require(permis.containsAll(it))
        }
    }

    val positions = mutableMapOf<String, PositionExo>()
    val posObj = root.getJSONObject("positionsExo")
    posObj.keys().forEach { id ->
        val o = posObj.getJSONObject(id)
        val niveau = entier(o.get("niveau"))
        val jour = entier(o.get("jour"))
        verifierPosition(id, niveau, jour)
        positions[id] = PositionExo(id, niveau, jour)
    }

    val seanceComplete = if (root.has("derniereSeanceComplete")) {
        val o = root.getJSONObject("derniereSeanceComplete")
        val niveau = entier(o.get("niveau"))
        val jour = entier(o.get("jour"))
        exercices.keys.forEach { verifierPosition(it, niveau, jour) }
        PositionSeanceComplete(niveau, jour)
    } else null

    val dernierExoId = if (version == 2) {
        // V2 ne stocke pas l'ordre de consultation. Sans session terminée,
        // conserver une reprise valide, dans l'ordre stable du catalogue.
        sessions.lastOrNull { it.exerciceId in positions }?.exerciceId
            ?: ProgrammeData.exercices.firstOrNull { it.id in positions }?.id
    } else if (root.has("dernierExoId")) {
        root.chaine("dernierExoId").also { require(it in positions) }
    } else null

    return ExportData(sessions, niveaux, jours, positions, seanceComplete, dernierExoId)
}

fun calculerAlertePause(
    sessions: List<SessionAgenda>,
    exerciceId: String,
    niveau: Int,
    aujourdhui: LocalDate
): AlertePause? {
    val jours = ProgrammeData.exercices.firstOrNull { it.id == exerciceId }
        ?.niveaux?.firstOrNull { it.numero == niveau }?.jours ?: return null
    val pausesParJour = jours.associate { it.numero to it.pauseJoursApres }
    // À date égale, le journal est ordonné selon l'ordre d'enregistrement.
    val (dateDerniere, derniere) = sessions.asReversed().asSequence()
        .filter { it.exerciceId == exerciceId && it.niveau == niveau && it.jourProgramme in pausesParJour }
        .mapNotNull { session ->
            val date = try {
                LocalDate.parse(session.date)
            } catch (_: DateTimeParseException) {
                return@mapNotNull null
            }
            if (date.isAfter(aujourdhui)) null else date to session
        }
        .maxByOrNull { it.first } ?: return null
    val pauseMin = pausesParJour.getValue(derniere.jourProgramme)
    val joursEcoules = ChronoUnit.DAYS.between(dateDerniere, aujourdhui)
    if (joursEcoules >= pauseMin) return null
    val restants = pauseMin - joursEcoules
    val texte = if (restants <= 1) {
        "Pause conseillée : encore 1 jour minimum avant la prochaine séance (${derniere.exerciceNom} niv. $niveau)."
    } else {
        "Pause conseillée : encore $restants jours minimum avant la prochaine séance (${derniere.exerciceNom} niv. $niveau)."
    }
    return AlertePause(message = texte, joursRestants = restants)
}
