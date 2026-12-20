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
        "eq_simulador_de_escada" to R.drawable.eq_simulador_de_escada,
        "eq_supino_reto" to R.drawable.eq_supino_reto,
        "eq_supino_inclinado" to R.drawable.eq_supino_inclinado,
        "eq_polia_alta" to R.drawable.eq_polia_alta,
        "eq_polia_baixa" to R.drawable.eq_polia_baixa,
        "eq_cross_over" to R.drawable.eq_cross_over,
        "eq_barra_reta" to R.drawable.eq_barra_reta,
        "eq_barra_w" to R.drawable.eq_barra_w,
        "eq_barra_hexagonal_trap_bar" to R.drawable.eq_barra_hexagonal_trap_bar,
        "eq_halteres" to R.drawable.eq_halteres,
        "eq_kettlebell" to R.drawable.eq_kettlebell,
        "eq_caneleira" to R.drawable.eq_caneleira,
        "eq_banco_regulavel" to R.drawable.eq_banco_regulavel,
        "eq_banco_supino_declinado" to R.drawable.eq_banco_supino_declinado,
        "eq_banco_scott" to R.drawable.eq_banco_scott,
        "eq_banco_romano_lombar" to R.drawable.eq_banco_romano_lombar,
        "eq_gaiola_de_agachamento" to R.drawable.eq_gaiola_de_agachamento,
        "eq_barra_fixa" to R.drawable.eq_barra_fixa,
        "eq_paralelas" to R.drawable.eq_paralelas,
        "eq_peso_corporal" to R.drawable.eq_peso_corporal,
        "eq_elastico_superband" to R.drawable.eq_elastico_superband,
        "eq_roda_abdominal" to R.drawable.eq_roda_abdominal,
        "eq_step" to R.drawable.eq_step,
        "ex_supino_reto_com_barra" to R.drawable.ex_supino_reto_com_barra,
        "ex_supino_inclinado_com_barra" to R.drawable.ex_supino_inclinado_com_barra,
        "ex_supino_declinado_com_barra" to R.drawable.ex_supino_declinado_com_barra,
        "ex_supino_maquina" to R.drawable.ex_supino_maquina,
        "ex_supino_inclinado_maquina" to R.drawable.ex_supino_inclinado_maquina,
        "ex_supino_declinado_maquina" to R.drawable.ex_supino_declinado_maquina,
        "ex_supino_reto_com_halteres" to R.drawable.ex_supino_reto_com_halteres,
        "ex_supino_inclinado_com_halteres" to R.drawable.ex_supino_inclinado_com_halteres,
        "ex_crucifixo_com_halteres" to R.drawable.ex_crucifixo_com_halteres,
        "ex_crucifixo_inclinado_com_halteres" to R.drawable.ex_crucifixo_inclinado_com_halteres,
        "ex_crucifixo_no_cross_over" to R.drawable.ex_crucifixo_no_cross_over,
        "ex_voador_peck_deck" to R.drawable.ex_voador_peck_deck,
        "ex_flexao_de_braco" to R.drawable.ex_flexao_de_braco,
        "ex_mergulho_para_peito" to R.drawable.ex_mergulho_para_peito,
        "ex_puxada_frontal_aberta" to R.drawable.ex_puxada_frontal_aberta,
        "ex_puxada_triangulo" to R.drawable.ex_puxada_triangulo,
        "ex_puxada_articulada" to R.drawable.ex_puxada_articulada,
        "ex_remada_maquina" to R.drawable.ex_remada_maquina,
        "ex_remada_cavalinho" to R.drawable.ex_remada_cavalinho,
        "ex_remada_baixa_sentada" to R.drawable.ex_remada_baixa_sentada,
        "ex_remada_curvada_com_barra" to R.drawable.ex_remada_curvada_com_barra,
        "ex_remada_unilateral_serrote" to R.drawable.ex_remada_unilateral_serrote,
        "ex_pull_down_com_corda" to R.drawable.ex_pull_down_com_corda,
        "ex_pullover_com_halter" to R.drawable.ex_pullover_com_halter,
        "ex_barra_fixa_pronada" to R.drawable.ex_barra_fixa_pronada,
        "ex_barra_fixa_supinada" to R.drawable.ex_barra_fixa_supinada,
        "ex_barra_fixa_no_graviton" to R.drawable.ex_barra_fixa_no_graviton,
        "ex_levantamento_terra" to R.drawable.ex_levantamento_terra,
        "ex_hiperextensao_lombar" to R.drawable.ex_hiperextensao_lombar,
        "ex_flexao_inclinada" to R.drawable.ex_flexao_inclinada
    )

    val registeredKeys: Set<String>
        get() = drawablesByKey.keys

    @DrawableRes
    fun resolveDrawableRes(key: String?): Int? {
        if (key.isNullOrBlank()) return null
        return drawablesByKey[key]
    }
}
