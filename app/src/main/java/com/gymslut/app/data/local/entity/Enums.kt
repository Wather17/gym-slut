package com.gymslut.app.data.local.entity

/**
 * Categorias de aparelhos e equipamentos de academia.
 */
enum class EquipmentCategory(val labelPtBr: String) {
    MACHINE("Máquina"),
    FREE_WEIGHT("Peso Livre"),
    CABLE("Polia / Cabo"),
    BODYWEIGHT("Peso Corporal"),
    BENCH_RACK("Banco / Rack"),
    OTHER("Outro")
}

/**
 * Grupos musculares utilizados no catálogo de exercícios.
 */
enum class MuscleGroup(val labelPtBr: String) {
    CHEST("Peito"),
    BACK("Costas"),
    SHOULDERS("Ombros"),
    BICEPS("Bíceps"),
    TRICEPS("Tríceps"),
    QUADS("Quadríceps"),
    HAMSTRINGS("Posterior de Coxa"),
    GLUTES("Glúteos"),
    CALVES("Panturrilha"),
    CORE("Abdômen / Core"),
    FULL_BODY("Corpo Inteiro")
}

/**
 * Modo de rastreamento de séries/execução de um exercício.
 */
enum class ExerciseTrackingType(val labelPtBr: String) {
    WEIGHT_REPS("Carga × Repetições"),
    BODYWEIGHT_REPS("Peso Corporal"),
    DURATION("Tempo (Isometria)"),
    CARDIO_TIME_DISTANCE("Cardio (Tempo + km)")
}

/**
 * Unidade de medida para base nutricional e porções de alimentos.
 */
enum class FoodUnit(val symbolPtBr: String, val labelPtBr: String) {
    GRAM("g", "Gramas (g)"),
    MILLILITER("ml", "Mililitros (ml)"),
    UNIT("un", "Unidade (un)")
}

/**
 * Estado físico de preparo do alimento.
 */
enum class FoodPrepState(val labelPtBr: String) {
    RAW("Cru"),
    PREPARED("Preparado")
}

/**
 * Categoria do catálogo pessoal de alimentos.
 */
enum class FoodCategory(val labelPtBr: String) {
    PROTEIN("Proteínas"),
    CARB("Carboidratos"),
    FRUIT("Frutas"),
    VEGETABLE("Verduras e legumes"),
    DAIRY("Laticínios"),
    REGIONAL("Alimentos regionais"),
    BEVERAGE("Bebidas"),
    OTHER("Outros")
}

/**
 * Tipo de refeição em um plano alimentar.
 */
enum class MealType(val labelPtBr: String) {
    BREAKFAST("Café da manhã"),
    LUNCH("Almoço"),
    DINNER("Jantar"),
    SNACK("Lanche")
}

/**
 * Nível opcional de praticidade de preparo de uma combinação.
 */
enum class MealPracticality(val labelPtBr: String) {
    QUICK("Rápida"),
    MODERATE("Moderada"),
    ELABORATE("Elaborada")
}

/**
 * Prioridade permanente de compra de um alimento.
 */
enum class ShoppingPriority(val labelPtBr: String) {
    ESSENTIAL("Essencial"),
    OPTIONAL("Opcional")
}

/**
 * Tipo de série executada na sessão (trabalho vs aquecimento).
 */
enum class SessionSetType(val labelPtBr: String) {
    WORKING("Trabalho"),
    WARMUP("Aquecimento")
}

/**
 * Nível opcional de prontidão informado no início ou durante a sessão de treino.
 */
enum class SessionReadiness(val labelPtBr: String) {
    LOW("Baixa"),
    NORMAL("Normal"),
    HIGH("Alta")
}

