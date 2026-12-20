package com.gymslut.app.core.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogAssetRegistryTest {

    @Test
    fun registeredKeys_allResolveToValidDrawableResources() {
        val keys = CatalogAssetRegistry.registeredKeys
        assertEquals(153, keys.size)
        keys.forEach { key ->
            val resId = CatalogAssetRegistry.resolveDrawableRes(key)
            assertNotNull("Drawable ausente para chave: $key", resId)
            assertTrue("Resource ID inválido para chave: $key", resId!! != 0)
        }
    }

    @Test
    fun resolveDrawableRes_returnsNullForUnknownOrBlankKeys() {
        assertNull(CatalogAssetRegistry.resolveDrawableRes(null))
        assertNull(CatalogAssetRegistry.resolveDrawableRes(""))
        assertNull(CatalogAssetRegistry.resolveDrawableRes("   "))
        assertNull(CatalogAssetRegistry.resolveDrawableRes("eq_inexistente"))
    }
}
