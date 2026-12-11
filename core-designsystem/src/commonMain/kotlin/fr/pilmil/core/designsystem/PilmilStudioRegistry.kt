package fr.pilmil.core.designsystem

/**
 * Fiche d'identité publique d'une application Pilmil Studio.
 */
data class PilmilStudioApp(
    val id: String,
    val name: String,
    val shortDescription: String,
    val publicUrl: String,
    val repositoryUrl: String,
)

/**
 * Registre multiplateforme des applications de Pilmil Studio.
 * Contient uniquement des métadonnées publiques sobres, sans mention de ville ni d'adresse.
 */
object PilmilStudioApps {
    const val STUDIO_NAME: String = "Pilmil Studio"
    const val LEGAL_NOTICE: String = "Pilmil Studio · France"
    const val STUDIO_URL: String = "https://pilmil.fr"
    const val GITHUB_ORG_URL: String = "https://github.com/Pilmil-Studio"

    val entries: List<PilmilStudioApp> = listOf(
        PilmilStudioApp(
            id = "sauve",
            name = "Sauve",
            shortDescription = "Guide de premiers secours hors-ligne et métronome de réanimation.",
            publicUrl = "$STUDIO_URL/sauve",
            repositoryUrl = "$GITHUB_ORG_URL/sauve",
        ),
        PilmilStudioApp(
            id = "sommelle",
            name = "Sommelle",
            shortDescription = "Agenda de sommeil et accompagnement TCC-I sans compte ni nuage.",
            publicUrl = "$STUDIO_URL/sommelle",
            repositoryUrl = "$GITHUB_ORG_URL/sommelle",
        ),
        PilmilStudioApp(
            id = "lunaison",
            name = "Lunaison",
            shortDescription = "Suivi de cycle menstruel chiffré localement par code PIN.",
            publicUrl = "$STUDIO_URL/lunaison",
            repositoryUrl = "$GITHUB_ORG_URL/lunaison",
        ),
        PilmilStudioApp(
            id = "respire",
            name = "Respire",
            shortDescription = "Cohérence cardiaque et limitation des formats courts sans accès réseau.",
            publicUrl = "$STUDIO_URL/respire",
            repositoryUrl = "$GITHUB_ORG_URL/respire",
        ),
        PilmilStudioApp(
            id = "sillon",
            name = "Sillon",
            shortDescription = "Calendrier de semis et diagnostic potager embarqué hors-ligne.",
            publicUrl = "$STUDIO_URL/sillon",
            repositoryUrl = "$GITHUB_ORG_URL/sillon",
        ),
        PilmilStudioApp(
            id = "fredonne",
            name = "Fredonne",
            shortDescription = "Saisie mélodique à une voix, lecture MIDI et transposition hors-ligne.",
            publicUrl = "$STUDIO_URL/fredonne",
            repositoryUrl = "$GITHUB_ORG_URL/fredonne",
        ),
    )

    fun findById(id: String): PilmilStudioApp? = entries.firstOrNull { it.id == id }
}
