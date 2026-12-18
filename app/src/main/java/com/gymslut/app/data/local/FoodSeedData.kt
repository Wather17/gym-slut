package com.gymslut.app.data.local

import com.gymslut.app.data.local.dao.FoodDao
import com.gymslut.app.data.local.entity.FoodCategory
import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.model.normalizePtBrUniqueKey

/**
 * Seed inicial idempotente com referências nutricionais editáveis inspiradas em TACO/TBCA.
 */
object FoodSeedData {
    const val SEED_VERSION = 2
    const val DEFAULT_NOTE = "Referência inicial editável — ajuste pelo rótulo/preparo"

    data class SeedFood(
        val entity: FoodItemEntity,
        val introducedInVersion: Int = 1
    )

    private val versionOneFoods: List<FoodItemEntity> = listOf(
        // Proteínas (4)
        FoodItemEntity(
            stableKey = "carne_bovina",
            name = "Carne bovina",
            category = FoodCategory.PROTEIN,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 143.0,
            proteinGrams = 21.0,
            carbsGrams = 0.0,
            fatGrams = 6.0,
            preparedPerRawFactor = 0.75,
            notes = DEFAULT_NOTE
        ),
        FoodItemEntity(
            stableKey = "ovo",
            name = "Ovo",
            category = FoodCategory.PROTEIN,
            referenceQuantity = 1.0,
            referenceUnit = FoodUnit.UNIT,
            referencePrepState = FoodPrepState.RAW,
            kcal = 72.0,
            proteinGrams = 6.3,
            carbsGrams = 0.4,
            fatGrams = 4.8,
            gramsPerUnit = 50.0,
            notes = DEFAULT_NOTE
        ),
        FoodItemEntity(
            stableKey = "frango",
            name = "Frango",
            category = FoodCategory.PROTEIN,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 119.0,
            proteinGrams = 21.5,
            carbsGrams = 0.0,
            fatGrams = 3.0,
            preparedPerRawFactor = 0.75,
            notes = DEFAULT_NOTE
        ),
        FoodItemEntity(
            stableKey = "sardinha",
            name = "Sardinha",
            category = FoodCategory.PROTEIN,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.PREPARED,
            kcal = 208.0,
            proteinGrams = 24.6,
            carbsGrams = 0.0,
            fatGrams = 11.5,
            notes = DEFAULT_NOTE
        ),

        // Carboidratos (7)
        FoodItemEntity(
            stableKey = "pao_frances",
            name = "Pão francês",
            category = FoodCategory.CARB,
            referenceQuantity = 1.0,
            referenceUnit = FoodUnit.UNIT,
            referencePrepState = FoodPrepState.PREPARED,
            kcal = 150.0,
            proteinGrams = 4.0,
            carbsGrams = 29.3,
            fatGrams = 1.6,
            gramsPerUnit = 50.0,
            notes = DEFAULT_NOTE
        ),
        FoodItemEntity(
            stableKey = "pao_de_forma",
            name = "Pão de forma",
            category = FoodCategory.CARB,
            referenceQuantity = 1.0,
            referenceUnit = FoodUnit.UNIT,
            referencePrepState = FoodPrepState.PREPARED,
            kcal = 67.0,
            proteinGrams = 2.1,
            carbsGrams = 12.6,
            fatGrams = 0.9,
            gramsPerUnit = 25.0,
            notes = DEFAULT_NOTE
        ),
        FoodItemEntity(
            stableKey = "arroz",
            name = "Arroz",
            category = FoodCategory.CARB,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 358.0,
            proteinGrams = 7.2,
            carbsGrams = 78.8,
            fatGrams = 0.3,
            preparedPerRawFactor = 2.5,
            notes = DEFAULT_NOTE
        ),
        FoodItemEntity(
            stableKey = "macarrao",
            name = "Macarrão",
            category = FoodCategory.CARB,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 371.0,
            proteinGrams = 10.0,
            carbsGrams = 77.9,
            fatGrams = 1.3,
            preparedPerRawFactor = 2.4,
            notes = DEFAULT_NOTE
        ),
        FoodItemEntity(
            stableKey = "aveia",
            name = "Aveia",
            category = FoodCategory.CARB,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 394.0,
            proteinGrams = 13.9,
            carbsGrams = 66.6,
            fatGrams = 8.5,
            notes = DEFAULT_NOTE
        ),
        FoodItemEntity(
            stableKey = "tapioca",
            name = "Tapioca",
            category = FoodCategory.CARB,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 336.0,
            proteinGrams = 0.2,
            carbsGrams = 84.0,
            fatGrams = 0.0,
            preparedPerRawFactor = 0.9,
            notes = DEFAULT_NOTE
        ),
        FoodItemEntity(
            stableKey = "batata",
            name = "Batata",
            category = FoodCategory.CARB,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 64.0,
            proteinGrams = 1.8,
            carbsGrams = 14.7,
            fatGrams = 0.0,
            preparedPerRawFactor = null,
            notes = DEFAULT_NOTE
        ),

        // Frutas (3)
        FoodItemEntity(
            stableKey = "maca",
            name = "Maçã",
            category = FoodCategory.FRUIT,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 56.0,
            proteinGrams = 0.3,
            carbsGrams = 15.2,
            fatGrams = 0.0,
            gramsPerUnit = 130.0,
            notes = DEFAULT_NOTE
        ),
        FoodItemEntity(
            stableKey = "banana",
            name = "Banana",
            category = FoodCategory.FRUIT,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 92.0,
            proteinGrams = 1.3,
            carbsGrams = 23.8,
            fatGrams = 0.1,
            gramsPerUnit = 86.0,
            notes = DEFAULT_NOTE
        ),
        FoodItemEntity(
            stableKey = "mamao",
            name = "Mamão",
            category = FoodCategory.FRUIT,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 40.0,
            proteinGrams = 0.5,
            carbsGrams = 10.4,
            fatGrams = 0.1,
            notes = DEFAULT_NOTE
        ),

        // Verduras e legumes (5)
        FoodItemEntity(
            stableKey = "repolho",
            name = "Repolho",
            category = FoodCategory.VEGETABLE,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 17.0,
            proteinGrams = 0.9,
            carbsGrams = 3.9,
            fatGrams = 0.1,
            notes = DEFAULT_NOTE
        ),
        FoodItemEntity(
            stableKey = "tomate",
            name = "Tomate",
            category = FoodCategory.VEGETABLE,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 15.0,
            proteinGrams = 1.1,
            carbsGrams = 3.1,
            fatGrams = 0.2,
            notes = DEFAULT_NOTE
        ),
        FoodItemEntity(
            stableKey = "alface",
            name = "Alface",
            category = FoodCategory.VEGETABLE,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 11.0,
            proteinGrams = 1.3,
            carbsGrams = 1.7,
            fatGrams = 0.2,
            notes = DEFAULT_NOTE
        ),
        FoodItemEntity(
            stableKey = "cenoura",
            name = "Cenoura",
            category = FoodCategory.VEGETABLE,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 34.0,
            proteinGrams = 1.3,
            carbsGrams = 7.7,
            fatGrams = 0.2,
            notes = DEFAULT_NOTE
        ),
        FoodItemEntity(
            stableKey = "couve",
            name = "Couve",
            category = FoodCategory.VEGETABLE,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 27.0,
            proteinGrams = 2.9,
            carbsGrams = 4.3,
            fatGrams = 0.5,
            notes = DEFAULT_NOTE
        ),

        // Laticínios (1)
        FoodItemEntity(
            stableKey = "leite_em_po",
            name = "Leite em pó",
            category = FoodCategory.DAIRY,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 497.0,
            proteinGrams = 25.4,
            carbsGrams = 39.2,
            fatGrams = 26.9,
            notes = DEFAULT_NOTE
        ),

        // Alimentos regionais (2)
        FoodItemEntity(
            stableKey = "buriti",
            name = "Buriti",
            category = FoodCategory.REGIONAL,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 145.0,
            proteinGrams = 1.8,
            carbsGrams = 14.3,
            fatGrams = 9.0,
            notes = DEFAULT_NOTE
        ),
        FoodItemEntity(
            stableKey = "acai",
            name = "Açaí",
            category = FoodCategory.REGIONAL,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.PREPARED,
            kcal = 58.0,
            proteinGrams = 0.8,
            carbsGrams = 6.2,
            fatGrams = 3.9,
            notes = DEFAULT_NOTE
        ),

        // Bebidas (2)
        FoodItemEntity(
            stableKey = "cafe",
            name = "Café",
            category = FoodCategory.BEVERAGE,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.MILLILITER,
            referencePrepState = FoodPrepState.PREPARED,
            kcal = 2.0,
            proteinGrams = 0.1,
            carbsGrams = 0.3,
            fatGrams = 0.0,
            gramsPerMl = 1.0,
            notes = DEFAULT_NOTE
        ),
        FoodItemEntity(
            stableKey = "coca_cola",
            name = "Coca-Cola",
            category = FoodCategory.BEVERAGE,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.MILLILITER,
            referencePrepState = FoodPrepState.PREPARED,
            kcal = 42.0,
            proteinGrams = 0.0,
            carbsGrams = 10.6,
            fatGrams = 0.0,
            gramsPerMl = 1.04,
            notes = DEFAULT_NOTE
        )
    )

    private val versionTwoFoods: List<FoodItemEntity> = listOf(
        // Proteínas: carnes, aves, peixes, ovos e leguminosas ricas em proteína.
        food("patinho_bovino", "Carne bovina", "Patinho", FoodCategory.PROTEIN, 21.7, 0.0, 7.2, factor = 0.72),
        food("acem_bovino", "Carne bovina", "Acém", FoodCategory.PROTEIN, 20.8, 0.0, 10.9, factor = 0.72),
        food("alcatra_bovina", "Carne bovina", "Alcatra", FoodCategory.PROTEIN, 21.6, 0.0, 8.8, factor = 0.72),
        food("coxao_mole_bovino", "Carne bovina", "Coxão mole", FoodCategory.PROTEIN, 21.5, 0.0, 8.7, factor = 0.72),
        food("maminha_bovina", "Carne bovina", "Maminha", FoodCategory.PROTEIN, 20.9, 0.0, 10.0, factor = 0.72),
        food("file_mignon_bovino", "Carne bovina", "Filé mignon", FoodCategory.PROTEIN, 21.6, 0.0, 5.6, factor = 0.72),
        food("figado_bovino", "Fígado bovino", "", FoodCategory.PROTEIN, 20.7, 4.2, 5.4, FoodPrepState.PREPARED),
        food("lombo_suino", "Carne suína", "Lombo", FoodCategory.PROTEIN, 22.6, 0.0, 6.4, factor = 0.72),
        food("pernil_suino", "Carne suína", "Pernil", FoodCategory.PROTEIN, 20.1, 0.0, 12.0, factor = 0.72),
        food("bisteca_suina", "Carne suína", "Bisteca", FoodCategory.PROTEIN, 20.5, 0.0, 13.0, factor = 0.72),
        food("peito_frango", "Frango", "Peito sem pele", FoodCategory.PROTEIN, 22.5, 0.0, 2.6, factor = 0.72),
        food("coxa_frango", "Frango", "Coxa sem pele", FoodCategory.PROTEIN, 18.6, 0.0, 8.0, factor = 0.72),
        food("tilapia", "Tilápia", "", FoodCategory.PROTEIN, 20.1, 0.0, 2.3, factor = 0.80),
        food("atum_fresco", "Atum", "Fresco", FoodCategory.PROTEIN, 23.0, 0.0, 1.0, factor = 0.80),
        food("salmao", "Salmão", "", FoodCategory.PROTEIN, 20.4, 0.0, 13.4, factor = 0.80),
        food("camarao", "Camarão", "", FoodCategory.PROTEIN, 20.0, 0.9, 0.5, FoodPrepState.PREPARED),
        food("clara_ovo", "Clara de ovo", "", FoodCategory.PROTEIN, 10.9, 0.7, 0.2, FoodPrepState.PREPARED),
        food("ovo_cozido", "Ovo", "Cozido", FoodCategory.PROTEIN, 13.3, 0.6, 9.5, FoodPrepState.PREPARED),
        food("whey_concentrado", "Whey protein", "Concentrado", FoodCategory.PROTEIN, 78.0, 8.0, 6.0),
        food("whey_isolado", "Whey protein", "Isolado", FoodCategory.PROTEIN, 86.0, 2.0, 1.0),
        food("tofu", "Tofu", "", FoodCategory.PROTEIN, 8.1, 2.0, 4.8, FoodPrepState.PREPARED),
        food("proteina_soja_texturizada", "Proteína de soja", "Texturizada seca", FoodCategory.PROTEIN, 50.0, 30.0, 1.0),
        food("feijao_preto_cozido", "Feijão", "Preto cozido", FoodCategory.PROTEIN, 4.5, 14.0, 0.5, FoodPrepState.PREPARED),
        food("feijao_carioca_cozido", "Feijão", "Carioca cozido", FoodCategory.PROTEIN, 4.8, 13.6, 0.5, FoodPrepState.PREPARED),
        food("lentilha_cozida", "Lentilha", "Cozida", FoodCategory.PROTEIN, 6.3, 16.3, 0.5, FoodPrepState.PREPARED),
        food("grao_bico_cozido", "Grão-de-bico", "Cozido", FoodCategory.PROTEIN, 8.9, 27.4, 2.6, FoodPrepState.PREPARED),
        // Carboidratos e cereais.
        food("arroz_integral", "Arroz", "Integral", FoodCategory.CARB, 7.3, 76.2, 2.0, factor = 2.5),
        food("arroz_parboilizado", "Arroz", "Parboilizado", FoodCategory.CARB, 7.5, 78.0, 1.0, factor = 2.5),
        food("feijao_carioca_cru", "Feijão", "Carioca cru", FoodCategory.CARB, 20.0, 62.0, 1.5, factor = 2.5),
        food("feijao_preto_cru", "Feijão", "Preto cru", FoodCategory.CARB, 21.0, 63.0, 1.5, factor = 2.5),
        food("macarrao_integral", "Macarrão", "Integral", FoodCategory.CARB, 13.0, 68.0, 2.5, factor = 2.4),
        food("cuscuz_milho", "Cuscuz de milho", "", FoodCategory.CARB, 2.2, 25.3, 0.7, FoodPrepState.PREPARED, factor = 2.0),
        food("milho_cozido", "Milho", "Cozido", FoodCategory.CARB, 3.2, 18.6, 1.2, FoodPrepState.PREPARED),
        food("batata_doce", "Batata-doce", "", FoodCategory.CARB, 1.3, 28.2, 0.1, factor = 0.95),
        food("mandioca", "Mandioca", "", FoodCategory.CARB, 1.4, 36.2, 0.3, factor = 0.95),
        food("inhame", "Inhame", "", FoodCategory.CARB, 1.5, 23.2, 0.2, factor = 0.95),
        food("abobora_cabotia", "Abóbora", "Cabotiá", FoodCategory.CARB, 1.4, 10.8, 0.7, factor = 1.0),
        food("quinoa_cozida", "Quinoa", "Cozida", FoodCategory.CARB, 4.4, 21.3, 1.9, FoodPrepState.PREPARED),
        food("granola", "Granola", "", FoodCategory.CARB, 10.0, 64.0, 14.0),
        food("farinha_mandioca", "Farinha de mandioca", "", FoodCategory.CARB, 1.6, 85.0, 0.3),
        food("pao_integral", "Pão", "Integral", FoodCategory.CARB, 9.0, 49.0, 4.0),
        food("torrada_integral", "Torrada", "Integral", FoodCategory.CARB, 11.0, 68.0, 5.0),
        food("ervilha_cozida", "Ervilha", "Cozida", FoodCategory.CARB, 5.4, 14.0, 0.4, FoodPrepState.PREPARED),
        // Frutas.
        food("laranja", "Laranja", "", FoodCategory.FRUIT, 1.0, 8.9, 0.1),
        food("pera", "Pera", "", FoodCategory.FRUIT, 0.4, 15.0, 0.1),
        food("uva", "Uva", "", FoodCategory.FRUIT, 0.7, 13.6, 0.2),
        food("morango", "Morango", "", FoodCategory.FRUIT, 0.8, 6.8, 0.3),
        food("abacaxi", "Abacaxi", "", FoodCategory.FRUIT, 0.5, 12.3, 0.1),
        food("melancia", "Melancia", "", FoodCategory.FRUIT, 0.6, 7.6, 0.2),
        food("melao", "Melão", "", FoodCategory.FRUIT, 0.8, 8.2, 0.2),
        food("manga", "Manga", "", FoodCategory.FRUIT, 0.8, 15.0, 0.2),
        food("goiaba", "Goiaba", "", FoodCategory.FRUIT, 1.1, 13.0, 0.4),
        food("kiwi", "Kiwi", "", FoodCategory.FRUIT, 1.1, 14.7, 0.5),
        food("abacate", "Abacate", "", FoodCategory.FRUIT, 2.0, 6.0, 15.0),
        food("limao", "Limão", "", FoodCategory.FRUIT, 1.1, 9.3, 0.3),
        food("caqui", "Caqui", "", FoodCategory.FRUIT, 0.6, 19.0, 0.2),
        food("ameixa", "Ameixa", "", FoodCategory.FRUIT, 0.7, 11.4, 0.3),
        food("maracuja", "Maracujá", "", FoodCategory.FRUIT, 2.2, 23.4, 0.7),
        food("coco_fresco", "Coco", "Polpa fresca", FoodCategory.FRUIT, 3.3, 15.2, 33.5),
        food("caju_fruta", "Caju", "Fruta", FoodCategory.FRUIT, 1.0, 10.3, 0.3),
        // Verduras e legumes.
        food("brocolis", "Brócolis", "", FoodCategory.VEGETABLE, 2.8, 6.6, 0.4),
        food("couve_flor", "Couve-flor", "", FoodCategory.VEGETABLE, 1.9, 5.0, 0.3),
        food("espinafre", "Espinafre", "", FoodCategory.VEGETABLE, 2.9, 3.6, 0.4),
        food("abobrinha", "Abobrinha", "", FoodCategory.VEGETABLE, 1.2, 3.1, 0.3),
        food("berinjela", "Berinjela", "", FoodCategory.VEGETABLE, 1.0, 5.7, 0.2),
        food("pepino", "Pepino", "", FoodCategory.VEGETABLE, 0.7, 3.6, 0.1),
        food("beterraba", "Beterraba", "", FoodCategory.VEGETABLE, 1.6, 9.6, 0.2),
        food("cebola", "Cebola", "", FoodCategory.VEGETABLE, 1.1, 9.3, 0.1),
        food("pimentao", "Pimentão", "", FoodCategory.VEGETABLE, 1.0, 4.6, 0.2),
        food("vagem", "Vagem", "", FoodCategory.VEGETABLE, 1.8, 7.0, 0.2),
        food("quiabo", "Quiabo", "", FoodCategory.VEGETABLE, 1.9, 7.0, 0.2),
        food("chuchu", "Chuchu", "", FoodCategory.VEGETABLE, 0.8, 4.7, 0.1),
        food("rucula", "Rúcula", "", FoodCategory.VEGETABLE, 2.6, 3.7, 0.7),
        food("cogumelo_paris", "Cogumelo", "Paris", FoodCategory.VEGETABLE, 3.1, 3.3, 0.3),
        // Laticínios.
        food("leite_integral", "Leite", "Integral", FoodCategory.DAIRY, 3.2, 4.8, 3.3, unit = FoodUnit.MILLILITER, gramsPerMl = 1.03),
        food("leite_desnatado", "Leite", "Desnatado", FoodCategory.DAIRY, 3.4, 5.0, 0.2, unit = FoodUnit.MILLILITER, gramsPerMl = 1.03),
        food("iogurte_natural", "Iogurte", "Natural integral", FoodCategory.DAIRY, 4.1, 5.0, 3.0),
        food("iogurte_grego", "Iogurte", "Grego natural", FoodCategory.DAIRY, 8.0, 4.0, 5.0),
        food("queijo_minas", "Queijo", "Minas frescal", FoodCategory.DAIRY, 17.4, 3.2, 20.2),
        food("queijo_mussarela", "Queijo", "Muçarela", FoodCategory.DAIRY, 22.0, 2.0, 25.0),
        food("queijo_cottage", "Queijo", "Cottage", FoodCategory.DAIRY, 11.0, 3.4, 4.3),
        food("queijo_parmesao", "Queijo", "Parmesão", FoodCategory.DAIRY, 35.0, 3.2, 29.0),
        food("ricota", "Ricota", "", FoodCategory.DAIRY, 12.6, 3.8, 8.1),
        food("requeijao", "Requeijão", "Tradicional", FoodCategory.DAIRY, 9.6, 3.0, 23.0),
        food("creme_leite", "Creme de leite", "", FoodCategory.DAIRY, 2.0, 3.0, 20.0),
        food("manteiga", "Manteiga", "", FoodCategory.DAIRY, 0.9, 0.1, 81.0),
        food("leite_condensado", "Leite condensado", "", FoodCategory.DAIRY, 7.7, 56.0, 8.7),
        food("kefir", "Kefir", "Integral", FoodCategory.DAIRY, 3.5, 4.5, 3.0),
        food("bebida_soja", "Bebida de soja", "Sem açúcar", FoodCategory.DAIRY, 3.3, 0.7, 1.8, unit = FoodUnit.MILLILITER, gramsPerMl = 1.0),
        food("leite_coco", "Leite de coco", "", FoodCategory.DAIRY, 2.3, 3.3, 23.8, unit = FoodUnit.MILLILITER, gramsPerMl = 1.0),
        // Alimentos regionais.
        food("tapioca_goma", "Goma de tapioca", "Hidratada", FoodCategory.REGIONAL, 0.2, 54.0, 0.0, FoodPrepState.PREPARED),
        food("farofa", "Farofa", "Pronta", FoodCategory.REGIONAL, 3.0, 50.0, 12.0, FoodPrepState.PREPARED),
        food("pao_queijo", "Pão de queijo", "", FoodCategory.REGIONAL, 5.0, 34.0, 24.0, FoodPrepState.PREPARED),
        food("acaraje", "Acarajé", "", FoodCategory.REGIONAL, 8.0, 31.0, 20.0, FoodPrepState.PREPARED),
        food("vatapa", "Vatapá", "", FoodCategory.REGIONAL, 10.0, 12.0, 14.0, FoodPrepState.PREPARED),
        food("baiao_dois", "Baião de dois", "", FoodCategory.REGIONAL, 6.0, 22.0, 4.0, FoodPrepState.PREPARED),
        food("tucuma", "Tucumã", "Polpa", FoodCategory.REGIONAL, 3.5, 10.0, 30.0),
        food("jambu", "Jambu", "", FoodCategory.REGIONAL, 2.0, 4.0, 0.2),
        food("pinhao_cozido", "Pinhão", "Cozido", FoodCategory.REGIONAL, 3.0, 43.0, 1.0, FoodPrepState.PREPARED),
        food("canjica_cozida", "Canjica", "Cozida", FoodCategory.REGIONAL, 3.5, 25.0, 1.5, FoodPrepState.PREPARED),
        food("acai_polpa", "Açaí", "Polpa sem xarope", FoodCategory.REGIONAL, 0.8, 6.2, 3.9, FoodPrepState.PREPARED),
        food("beiju", "Beiju", "", FoodCategory.REGIONAL, 0.5, 56.0, 0.2, FoodPrepState.PREPARED),
        food("pacoca_amendoim", "Paçoca", "Amendoim", FoodCategory.REGIONAL, 16.0, 42.0, 30.0),
        // Bebidas.
        food("agua_coco", "Água de coco", "", FoodCategory.BEVERAGE, 0.7, 5.0, 0.2, unit = FoodUnit.MILLILITER, gramsPerMl = 1.0),
        food("suco_laranja", "Suco de laranja", "Natural", FoodCategory.BEVERAGE, 0.7, 10.4, 0.2, FoodPrepState.PREPARED, FoodUnit.MILLILITER, gramsPerMl = 1.04),
        food("suco_uva", "Suco de uva", "Integral", FoodCategory.BEVERAGE, 0.5, 14.0, 0.1, FoodPrepState.PREPARED, FoodUnit.MILLILITER, gramsPerMl = 1.05),
        food("cha_sem_acucar", "Chá", "Sem açúcar", FoodCategory.BEVERAGE, 0.0, 0.2, 0.0, FoodPrepState.PREPARED, FoodUnit.MILLILITER, gramsPerMl = 1.0),
        food("refrigerante_guarana", "Refrigerante", "Guaraná", FoodCategory.BEVERAGE, 0.0, 9.0, 0.0, FoodPrepState.PREPARED, FoodUnit.MILLILITER, gramsPerMl = 1.04),
        food("bebida_isotonica", "Bebida isotônica", "", FoodCategory.BEVERAGE, 0.0, 6.0, 0.0, FoodPrepState.PREPARED, FoodUnit.MILLILITER, gramsPerMl = 1.03),
        food("leite_amendoas", "Bebida de amêndoas", "Sem açúcar", FoodCategory.BEVERAGE, 0.5, 0.3, 1.2, FoodPrepState.PREPARED, FoodUnit.MILLILITER, gramsPerMl = 1.0),
        food("leite_aveia", "Bebida de aveia", "", FoodCategory.BEVERAGE, 1.0, 6.7, 1.5, FoodPrepState.PREPARED, FoodUnit.MILLILITER, gramsPerMl = 1.0),
        // Outros: óleos, sementes, oleaginosas, temperos e complementos.
        food("azeite_oliva", "Azeite de oliva", "", FoodCategory.OTHER, 0.0, 0.0, 100.0, unit = FoodUnit.MILLILITER, gramsPerMl = 0.91),
        food("oleo_soja", "Óleo de soja", "", FoodCategory.OTHER, 0.0, 0.0, 100.0, unit = FoodUnit.MILLILITER, gramsPerMl = 0.92),
        food("pasta_amendoim", "Pasta de amendoim", "", FoodCategory.OTHER, 25.0, 20.0, 50.0),
        food("amendoim_torrado", "Amendoim", "Torrado sem sal", FoodCategory.OTHER, 26.0, 16.0, 49.0),
        food("castanha_caju", "Castanha-de-caju", "", FoodCategory.OTHER, 18.0, 30.0, 44.0),
        food("castanha_para", "Castanha-do-pará", "", FoodCategory.OTHER, 14.0, 12.0, 67.0),
        food("amendoa", "Amêndoa", "", FoodCategory.OTHER, 21.0, 22.0, 50.0),
        food("nozes", "Nozes", "", FoodCategory.OTHER, 15.0, 14.0, 65.0),
        food("chia", "Chia", "", FoodCategory.OTHER, 17.0, 42.0, 31.0),
        food("linhaca", "Linhaça", "", FoodCategory.OTHER, 18.0, 29.0, 42.0),
        food("gergelim", "Gergelim", "", FoodCategory.OTHER, 18.0, 23.0, 50.0),
        food("semente_abobora", "Semente de abóbora", "", FoodCategory.OTHER, 30.0, 11.0, 49.0),
        food("coco_ralado", "Coco ralado", "Sem açúcar", FoodCategory.OTHER, 6.0, 24.0, 64.0),
        food("mel", "Mel", "", FoodCategory.OTHER, 0.3, 82.0, 0.0),
        food("cacau_po", "Cacau em pó", "100%", FoodCategory.OTHER, 20.0, 21.0, 14.0)
    )

    val seedEntries: List<SeedFood> =
        versionOneFoods.map { SeedFood(it, introducedInVersion = 1) } +
            versionTwoFoods.map { SeedFood(it, introducedInVersion = 2) }

    val defaultFoods: List<FoodItemEntity> by lazy { seedEntries.map { it.entity } }

    suspend fun seedIfNeeded(
        foodDao: FoodDao,
        fromVersion: Int,
        transactionRunner: DatabaseTransactionRunner
    ) {
        if (fromVersion >= SEED_VERSION) return
        insertMissingDefaults(foodDao, transactionRunner) { it.introducedInVersion > fromVersion }
    }

    suspend fun restoreDefaults(
        foodDao: FoodDao,
        transactionRunner: DatabaseTransactionRunner
    ): Int = insertMissingDefaults(foodDao, transactionRunner) { true }

    private suspend fun insertMissingDefaults(
        foodDao: FoodDao,
        transactionRunner: DatabaseTransactionRunner,
        shouldInsert: (SeedFood) -> Boolean
    ): Int {
        var insertedCount = 0
        transactionRunner.runInTransaction {
            val existing = foodDao.getAll()
            val existingKeys = existing.map { it.stableKey }.toMutableSet()
            val existingPairs = existing.map {
                it.name.normalizePtBrUniqueKey() to it.variant.normalizePtBrUniqueKey()
            }.toMutableSet()

            seedEntries.filter(shouldInsert).forEach { entry ->
                val food = entry.entity
                val pair = food.name.normalizePtBrUniqueKey() to food.variant.normalizePtBrUniqueKey()
                if (food.stableKey !in existingKeys && pair !in existingPairs) {
                    foodDao.insert(food)
                    existingKeys += food.stableKey
                    existingPairs += pair
                    insertedCount++
                }
            }
        }
        return insertedCount
    }

    private fun food(
        stableKey: String,
        name: String,
        variant: String,
        category: FoodCategory,
        protein: Double,
        carbs: Double,
        fat: Double,
        prepState: FoodPrepState = FoodPrepState.RAW,
        unit: FoodUnit = FoodUnit.GRAM,
        gramsPerUnit: Double? = null,
        gramsPerMl: Double? = null,
        factor: Double? = null
    ): FoodItemEntity = FoodItemEntity(
        stableKey = stableKey,
        name = name,
        variant = variant,
        category = category,
        referenceQuantity = 100.0,
        referenceUnit = unit,
        referencePrepState = prepState,
        kcal = protein * 4.0 + carbs * 4.0 + fat * 9.0,
        proteinGrams = protein,
        carbsGrams = carbs,
        fatGrams = fat,
        gramsPerUnit = gramsPerUnit,
        gramsPerMl = gramsPerMl,
        preparedPerRawFactor = factor,
        notes = "$DEFAULT_NOTE — valores aproximados de referência TACO/TBCA"
    )
}
