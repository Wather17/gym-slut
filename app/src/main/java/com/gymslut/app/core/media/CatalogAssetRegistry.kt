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
        "ex_face_pull_polia" to R.drawable.ex_face_pull_polia,
        "eq_supino_maquina" to R.drawable.eq_supino_maquina,
        "eq_supino_inclinado_maquina" to R.drawable.eq_supino_inclinado_maquina,
        "eq_supino_declinado_maquina" to R.drawable.eq_supino_declinado_maquina,
        "eq_leg_press_horizontal" to R.drawable.eq_leg_press_horizontal,
        "eq_cadeira_extensora" to R.drawable.eq_cadeira_extensora,
        "eq_hack_machine" to R.drawable.eq_hack_machine,
        "eq_agachamento_pendulo" to R.drawable.eq_agachamento_pendulo,
        "eq_smith_machine" to R.drawable.eq_smith_machine,
        "eq_peck_deck" to R.drawable.eq_peck_deck,
        "eq_crucifixo_inverso_maquina" to R.drawable.eq_crucifixo_inverso_maquina,
        "eq_desenvolvimento_maquina" to R.drawable.eq_desenvolvimento_maquina,
        "eq_elevacao_lateral_maquina" to R.drawable.eq_elevacao_lateral_maquina,
        "eq_puxada_articulada" to R.drawable.eq_puxada_articulada,
        "eq_remada_maquina" to R.drawable.eq_remada_maquina,
        "eq_remada_cavalinho_t_bar" to R.drawable.eq_remada_cavalinho_t_bar,
        "eq_graviton" to R.drawable.eq_graviton,
        "eq_rosca_biceps_maquina" to R.drawable.eq_rosca_biceps_maquina,
        "eq_triceps_maquina" to R.drawable.eq_triceps_maquina,
        "eq_elevacao_pelvica_maquina" to R.drawable.eq_elevacao_pelvica_maquina,
        "eq_gluteo_coice_maquina" to R.drawable.eq_gluteo_coice_maquina,
        "eq_cadeira_abdutora" to R.drawable.eq_cadeira_abdutora,
        "eq_cadeira_adutora" to R.drawable.eq_cadeira_adutora,
        "eq_panturrilha_em_pe" to R.drawable.eq_panturrilha_em_pe,
        "eq_panturrilha_sentada_gemeos" to R.drawable.eq_panturrilha_sentada_gemeos,
        "eq_abdominal_maquina" to R.drawable.eq_abdominal_maquina,
        "eq_esteira" to R.drawable.eq_esteira,
        "eq_bicicleta_ergometrica" to R.drawable.eq_bicicleta_ergometrica,
        "eq_eliptico" to R.drawable.eq_eliptico,
        "eq_simulador_de_escada" to R.drawable.eq_simulador_de_escada
    )

    val registeredKeys: Set<String>
        get() = drawablesByKey.keys

    @DrawableRes
    fun resolveDrawableRes(key: String?): Int? {
        if (key.isNullOrBlank()) return null
        return drawablesByKey[key]
    }
}
