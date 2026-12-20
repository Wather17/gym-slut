package com.gymslut.app.core.media

import androidx.annotation.DrawableRes
import com.gymslut.app.R

/**
 * Registro estático de ilustrações/fotos embutidas do catálogo padrão.
 * Mapeia `defaultImageKey` para `@DrawableRes` de forma segura para R8/shrinkResources.
 */
object CatalogAssetRegistry {

    private val drawablesByKey: Map<String, Int> = linkedMapOf(
        "eq_leg_press_45" to R.drawable.eq_leg_press_45,
        "eq_polia_regulavel" to R.drawable.eq_polia_regulavel,
        "eq_mesa_flexora" to R.drawable.eq_mesa_flexora,
        "eq_cadeira_flexora" to R.drawable.eq_cadeira_flexora,
        "ex_leg_press_45" to R.drawable.ex_leg_press_45,
        "ex_mesa_flexora" to R.drawable.ex_mesa_flexora,
        "ex_cadeira_flexora" to R.drawable.ex_cadeira_flexora,
        "ex_face_pull_polia" to R.drawable.ex_face_pull_polia
    )

    val registeredKeys: Set<String>
        get() = drawablesByKey.keys

    @DrawableRes
    fun resolveDrawableRes(key: String?): Int? {
        if (key.isNullOrBlank()) return null
        return drawablesByKey[key]
    }
}
