package com.gymslut.app.core.media

import androidx.annotation.DrawableRes

/**
 * Registro estático de ilustrações/fotos embutidas do catálogo padrão.
 * Mapeia `defaultImageKey` para `@DrawableRes` de forma segura para R8/shrinkResources.
 */
object CatalogAssetRegistry {

    private val drawablesByKey: Map<String, Int> = emptyMap()

    @DrawableRes
    fun resolveDrawableRes(key: String?): Int? {
        if (key.isNullOrBlank()) return null
        return drawablesByKey[key]
    }
}
