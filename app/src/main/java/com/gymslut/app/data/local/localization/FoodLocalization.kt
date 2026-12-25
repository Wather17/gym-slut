package com.gymslut.app.data.local.localization

import com.gymslut.app.core.locale.AppLocaleHelper
import com.gymslut.app.data.local.FoodSeedData
import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.model.normalizePtBrSearch
import java.util.Locale

/**
 * Traduções de apresentação para alimentos padrão de [FoodSeedData], indexadas por `stableKey`.
 *
 * Invariantes:
 * - Os registros persistidos no Room mantêm `stableKey`, valores nutricionais e strings PT-BR originais.
 * - Alimentos criados pelo usuário ou campos editados manualmente (`name`, `variant`, `notes`)
 *   permanecem exatamente como foram salvos.
 */
object FoodLocalization {

    data class LocalizedFood(
        val enName: String,
        val enVariant: String = ""
    )

    const val DEFAULT_NOTE_EN: String = "Editable starter reference — adjust from the label or preparation"
    const val DEFAULT_NOTE_V2_EN: String = "Editable starter reference — adjust from the label or preparation — approximate TACO/TBCA reference values"

    private val entriesByStableKey: Map<String, LocalizedFood> = mapOf(
        // v1
        "carne_bovina" to LocalizedFood("Beef"),
        "ovo" to LocalizedFood("Egg"),
        "frango" to LocalizedFood("Chicken"),
        "sardinha" to LocalizedFood("Sardine"),
        "pao_frances" to LocalizedFood("French roll"),
        "pao_de_forma" to LocalizedFood("Sliced sandwich bread"),
        "arroz" to LocalizedFood("Rice"),
        "macarrao" to LocalizedFood("Pasta"),
        "aveia" to LocalizedFood("Oats"),
        "tapioca" to LocalizedFood("Tapioca"),
        "batata" to LocalizedFood("Potato"),
        "maca" to LocalizedFood("Apple"),
        "banana" to LocalizedFood("Banana"),
        "mamao" to LocalizedFood("Papaya"),
        "repolho" to LocalizedFood("Cabbage"),
        "tomate" to LocalizedFood("Tomato"),
        "alface" to LocalizedFood("Lettuce"),
        "cenoura" to LocalizedFood("Carrot"),
        "couve" to LocalizedFood("Collard greens"),
        "leite_em_po" to LocalizedFood("Powdered milk"),
        "buriti" to LocalizedFood("Buriti fruit"),
        "acai" to LocalizedFood("Açaí"),
        "cafe" to LocalizedFood("Coffee"),
        "coca_cola" to LocalizedFood("Coca-Cola"),

        // v2 — Proteins
        "patinho_bovino" to LocalizedFood("Beef", "Knuckle / lean round"),
        "acem_bovino" to LocalizedFood("Beef", "Chuck"),
        "alcatra_bovina" to LocalizedFood("Beef", "Top sirloin"),
        "coxao_mole_bovino" to LocalizedFood("Beef", "Top round"),
        "maminha_bovina" to LocalizedFood("Beef", "Tri-tip"),
        "file_mignon_bovino" to LocalizedFood("Beef", "Filet mignon"),
        "figado_bovino" to LocalizedFood("Beef liver"),
        "lombo_suino" to LocalizedFood("Pork", "Loin"),
        "pernil_suino" to LocalizedFood("Pork", "Ham / leg"),
        "bisteca_suina" to LocalizedFood("Pork", "Chop"),
        "peito_frango" to LocalizedFood("Chicken", "Skinless breast"),
        "coxa_frango" to LocalizedFood("Chicken", "Skinless thigh / leg"),
        "tilapia" to LocalizedFood("Tilapia"),
        "atum_fresco" to LocalizedFood("Tuna", "Fresh"),
        "salmao" to LocalizedFood("Salmon"),
        "camarao" to LocalizedFood("Shrimp"),
        "clara_ovo" to LocalizedFood("Egg white"),
        "ovo_cozido" to LocalizedFood("Egg", "Boiled"),
        "whey_concentrado" to LocalizedFood("Whey protein", "Concentrate"),
        "whey_isolado" to LocalizedFood("Whey protein", "Isolate"),
        "tofu" to LocalizedFood("Tofu"),
        "proteina_soja_texturizada" to LocalizedFood("Soy protein", "Textured dry"),
        "feijao_preto_cozido" to LocalizedFood("Beans", "Black, cooked"),
        "feijao_carioca_cozido" to LocalizedFood("Beans", "Pinto (carioca), cooked"),
        "lentilha_cozida" to LocalizedFood("Lentils", "Cooked"),
        "grao_bico_cozido" to LocalizedFood("Chickpeas", "Cooked"),

        // v2 — Carbs & Grains
        "arroz_integral" to LocalizedFood("Rice", "Brown"),
        "arroz_parboilizado" to LocalizedFood("Rice", "Parboiled"),
        "feijao_carioca_cru" to LocalizedFood("Beans", "Pinto (carioca), raw"),
        "feijao_preto_cru" to LocalizedFood("Beans", "Black, raw"),
        "macarrao_integral" to LocalizedFood("Pasta", "Whole wheat"),
        "cuscuz_milho" to LocalizedFood("Corn couscous"),
        "milho_cozido" to LocalizedFood("Corn", "Cooked"),
        "batata_doce" to LocalizedFood("Sweet potato"),
        "mandioca" to LocalizedFood("Cassava (yuca)"),
        "inhame" to LocalizedFood("Yam"),
        "abobora_cabotia" to LocalizedFood("Squash", "Kabocha"),
        "quinoa_cozida" to LocalizedFood("Quinoa", "Cooked"),
        "granola" to LocalizedFood("Granola"),
        "farinha_mandioca" to LocalizedFood("Cassava flour"),
        "pao_integral" to LocalizedFood("Bread", "Whole wheat"),
        "torrada_integral" to LocalizedFood("Toast", "Whole wheat"),
        "ervilha_cozida" to LocalizedFood("Peas", "Cooked"),

        // v2 — Fruits
        "laranja" to LocalizedFood("Orange"),
        "pera" to LocalizedFood("Pear"),
        "uva" to LocalizedFood("Grape"),
        "morango" to LocalizedFood("Strawberry"),
        "abacaxi" to LocalizedFood("Pineapple"),
        "melancia" to LocalizedFood("Watermelon"),
        "melao" to LocalizedFood("Melon"),
        "manga" to LocalizedFood("Mango"),
        "goiaba" to LocalizedFood("Guava"),
        "kiwi" to LocalizedFood("Kiwi"),
        "abacate" to LocalizedFood("Avocado"),
        "limao" to LocalizedFood("Lime / Lemon"),
        "caqui" to LocalizedFood("Persimmon"),
        "ameixa" to LocalizedFood("Plum"),
        "maracuja" to LocalizedFood("Passion fruit"),
        "coco_fresco" to LocalizedFood("Coconut", "Fresh flesh"),
        "caju_fruta" to LocalizedFood("Cashew apple", "Fruit"),

        // v2 — Vegetables
        "brocolis" to LocalizedFood("Broccoli"),
        "couve_flor" to LocalizedFood("Cauliflower"),
        "espinafre" to LocalizedFood("Spinach"),
        "abobrinha" to LocalizedFood("Zucchini"),
        "berinjela" to LocalizedFood("Eggplant"),
        "pepino" to LocalizedFood("Cucumber"),
        "beterraba" to LocalizedFood("Beetroot"),
        "cebola" to LocalizedFood("Onion"),
        "pimentao" to LocalizedFood("Bell pepper"),
        "vagem" to LocalizedFood("Green beans"),
        "quiabo" to LocalizedFood("Okra"),
        "chuchu" to LocalizedFood("Chayote"),
        "rucula" to LocalizedFood("Arugula"),
        "cogumelo_paris" to LocalizedFood("Mushroom", "Button / Paris"),

        // v2 — Dairy
        "leite_integral" to LocalizedFood("Milk", "Whole"),
        "leite_desnatado" to LocalizedFood("Milk", "Skim"),
        "iogurte_natural" to LocalizedFood("Yogurt", "Plain whole"),
        "iogurte_grego" to LocalizedFood("Yogurt", "Plain Greek"),
        "queijo_minas" to LocalizedFood("Cheese", "Minas frescal"),
        "queijo_mussarela" to LocalizedFood("Cheese", "Mozzarella"),
        "queijo_cottage" to LocalizedFood("Cheese", "Cottage"),
        "queijo_parmesao" to LocalizedFood("Cheese", "Parmesan"),
        "ricota" to LocalizedFood("Ricotta"),
        "requeijao" to LocalizedFood("Cream cheese spread (requeijão)", "Traditional"),
        "creme_leite" to LocalizedFood("Heavy cream"),
        "manteiga" to LocalizedFood("Butter"),
        "leite_condensado" to LocalizedFood("Sweetened condensed milk"),
        "kefir" to LocalizedFood("Kefir", "Whole"),
        "bebida_soja" to LocalizedFood("Soy milk", "Unsweetened"),
        "leite_coco" to LocalizedFood("Coconut milk"),

        // v2 — Regional foods
        "tapioca_goma" to LocalizedFood("Tapioca starch", "Hydrated"),
        "farofa" to LocalizedFood("Farofa (toasted cassava flour)", "Ready-to-eat"),
        "pao_queijo" to LocalizedFood("Brazilian cheese bread (pão de queijo)"),
        "acaraje" to LocalizedFood("Acarajé"),
        "vatapa" to LocalizedFood("Vatapá"),
        "baiao_dois" to LocalizedFood("Baião de dois (rice and beans)"),
        "tucuma" to LocalizedFood("Tucumã", "Pulp"),
        "jambu" to LocalizedFood("Jambu greens"),
        "pinhao_cozido" to LocalizedFood("Brazilian pine nut (pinhão)", "Cooked"),
        "canjica_cozida" to LocalizedFood("Hominy corn (canjica)", "Cooked"),
        "acai_polpa" to LocalizedFood("Açaí", "Unsweetened pulp"),
        "beiju" to LocalizedFood("Beiju (tapioca flatbread)"),
        "pacoca_amendoim" to LocalizedFood("Paçoca", "Peanut"),

        // v2 — Beverages
        "agua_coco" to LocalizedFood("Coconut water"),
        "suco_laranja" to LocalizedFood("Orange juice", "Fresh"),
        "suco_uva" to LocalizedFood("Grape juice", "100% pure"),
        "cha_sem_acucar" to LocalizedFood("Tea", "Unsweetened"),
        "refrigerante_guarana" to LocalizedFood("Soda", "Guaraná"),
        "bebida_isotonica" to LocalizedFood("Sports drink (isotonic)"),
        "leite_amendoas" to LocalizedFood("Almond milk", "Unsweetened"),
        "leite_aveia" to LocalizedFood("Oat milk"),

        // v2 — Other
        "azeite_oliva" to LocalizedFood("Olive oil"),
        "oleo_soja" to LocalizedFood("Soybean oil"),
        "pasta_amendoim" to LocalizedFood("Peanut butter"),
        "amendoim_torrado" to LocalizedFood("Peanuts", "Roasted unsalted"),
        "castanha_caju" to LocalizedFood("Cashew nuts"),
        "castanha_para" to LocalizedFood("Brazil nuts"),
        "amendoa" to LocalizedFood("Almonds"),
        "nozes" to LocalizedFood("Walnuts"),
        "chia" to LocalizedFood("Chia seeds"),
        "linhaca" to LocalizedFood("Flaxseeds"),
        "gergelim" to LocalizedFood("Sesame seeds"),
        "semente_abobora" to LocalizedFood("Pumpkin seeds"),
        "coco_ralado" to LocalizedFood("Shredded coconut", "Unsweetened"),
        "mel" to LocalizedFood("Honey"),
        "cacau_po" to LocalizedFood("Cocoa powder", "100%")
    )

    private val seedByStableKey: Map<String, FoodItemEntity> =
        FoodSeedData.defaultFoods.associateBy { it.stableKey }

    private const val DEFAULT_NOTE_V2_PT: String =
        "${FoodSeedData.DEFAULT_NOTE} — valores aproximados de referência TACO/TBCA"

    fun localizedName(
        food: FoodItemEntity,
        locale: Locale = AppLocaleHelper.activeLocale()
    ): String {
        if (!AppLocaleHelper.isEnglish(locale)) return food.name
        val seed = seedByStableKey[food.stableKey] ?: return food.name
        val translated = entriesByStableKey[food.stableKey] ?: return food.name
        return if (food.name.trim() == seed.name.trim()) translated.enName else food.name
    }

    fun localizedVariant(
        food: FoodItemEntity,
        locale: Locale = AppLocaleHelper.activeLocale()
    ): String {
        if (!AppLocaleHelper.isEnglish(locale)) return food.variant
        val seed = seedByStableKey[food.stableKey] ?: return food.variant
        val translated = entriesByStableKey[food.stableKey] ?: return food.variant
        return if (food.variant.trim() == seed.variant.trim()) translated.enVariant else food.variant
    }

    fun localizedNotes(
        food: FoodItemEntity,
        locale: Locale = AppLocaleHelper.activeLocale()
    ): String {
        if (!AppLocaleHelper.isEnglish(locale)) return food.notes
        return when (food.notes.trim()) {
            FoodSeedData.DEFAULT_NOTE -> DEFAULT_NOTE_EN
            DEFAULT_NOTE_V2_PT -> DEFAULT_NOTE_V2_EN
            else -> food.notes
        }
    }

    fun localizedDisplayLabel(
        food: FoodItemEntity,
        locale: Locale = AppLocaleHelper.activeLocale()
    ): String {
        val name = localizedName(food, locale)
        val variant = localizedVariant(food, locale)
        return if (variant.isBlank()) name else "$name ($variant)"
    }

    fun localizedDisplayLabel(
        stableKey: String,
        fallbackName: String,
        fallbackVariant: String,
        locale: Locale = AppLocaleHelper.activeLocale()
    ): String {
        if (!AppLocaleHelper.isEnglish(locale)) {
            return if (fallbackVariant.isBlank()) fallbackName else "$fallbackName ($fallbackVariant)"
        }
        val seed = seedByStableKey[stableKey]
        val translated = entriesByStableKey[stableKey]
        val name = if (seed != null && translated != null && fallbackName.trim() == seed.name.trim()) {
            translated.enName
        } else {
            fallbackName
        }
        val variant = if (seed != null && translated != null && fallbackVariant.trim() == seed.variant.trim()) {
            translated.enVariant
        } else {
            fallbackVariant
        }
        return if (variant.isBlank()) name else "$name ($variant)"
    }

    /**
     * Termos normalizados de busca (PT e EN) para um alimento do catálogo.
     * Campos editados manualmente buscam apenas pelo texto persistido pelo usuário.
     */
    fun searchTerms(food: FoodItemEntity): List<String> {
        val terms = mutableListOf(
            food.name.normalizePtBrSearch(),
            food.variant.normalizePtBrSearch()
        )
        val seed = seedByStableKey[food.stableKey]
        val translated = entriesByStableKey[food.stableKey]
        if (seed != null && translated != null) {
            if (food.name.trim() == seed.name.trim()) {
                terms += translated.enName.normalizePtBrSearch()
            }
            if (food.variant.trim() == seed.variant.trim() && translated.enVariant.isNotBlank()) {
                terms += translated.enVariant.normalizePtBrSearch()
            }
        }
        return terms.filter { it.isNotEmpty() }.distinct()
    }

    fun verifySeedCoverage(): List<String> =
        FoodSeedData.defaultFoods
            .filter { it.stableKey !in entriesByStableKey }
            .map { it.stableKey }
}
