package com.example.model

import androidx.annotation.DrawableRes
import com.example.R

data class SceneSpec(
    val id: String,
    val name: String,
    val subtitle: String,
    val free: Boolean,
    val priceLabel: String? = null,
    @DrawableRes val previewRes: Int? = null,
    @DrawableRes val worldRes: Int? = null,
    @DrawableRes val loopRes: Int? = null,
)

object SceneCatalog {
    const val ID_VIDEOCLUB = "videoclub"
    const val ID_ARRAKIS = "arrakis"
    const val KOFI_SUPPORT_URL = "https://ko-fi.com/albertoperezagundez"
    const val SUPPORTER_STATUS_URL = "https://cinemapp-tmdb-proxy.alber102001.workers.dev/supporter-status"
    const val SUPPORT_PRICE_LABEL = "1,00 €"

    private val CREATOR_EMAILS = setOf("alber102001@gmail.com")

    val ALL: List<SceneSpec> = listOf(
        SceneSpec(
            id = ID_VIDEOCLUB,
            name = "Videoclub Clásico",
            subtitle = "Pared de yeso, 3 lámparas cálidas y neón rojo clásico.",
            free = true,
        ),
        SceneSpec(
            id = ID_ARRAKIS,
            name = "Arrakis — Dune",
            subtitle = "Arrakeen, dunas monumentales, ornitópteros y neón ámbar-especia.",
            free = false,
            priceLabel = SUPPORT_PRICE_LABEL,
            previewRes = R.drawable.scene_arrakis,
            worldRes = R.drawable.scene_arrakis_world,
            loopRes = R.drawable.scene_arrakis_dunes_loop,
        ),
    )

    fun isCreatorEmail(email: String?): Boolean {
        val clean = email?.trim()?.lowercase().orEmpty()
        return clean.isNotEmpty() && clean in CREATOR_EMAILS
    }

    fun byId(id: String?): SceneSpec = ALL.firstOrNull { it.id == id } ?: ALL.first()
}
