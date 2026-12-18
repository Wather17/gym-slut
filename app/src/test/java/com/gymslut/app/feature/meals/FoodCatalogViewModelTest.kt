package com.gymslut.app.feature.meals

import com.gymslut.app.data.local.FoodSeedData
import com.gymslut.app.data.local.entity.FoodCategory
import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodPriceEntity
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.model.DuplicateResourceException
import com.gymslut.app.data.model.ResourceInUseException
import com.gymslut.app.data.repository.FoodPriceRepository
import com.gymslut.app.data.repository.FoodRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FoodCatalogViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeRepo: FakeFoodRepository
    private lateinit var fakePriceRepo: FakeFoodPriceRepository

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        fakeRepo = FakeFoodRepository()
        fakePriceRepo = FakeFoodPriceRepository()
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
    }

    @Test
    fun filterSearchAndSaveValidation_workAsExpected() = runTest(testDispatcher) {
        val vm = FoodCatalogViewModel(fakeRepo, fakePriceRepo)
        val job = launch { vm.uiState.collect() }
        advanceUntilIdle()

        assertEquals(150, vm.uiState.value.filteredFoods.size)

        vm.selectCategory(FoodCategory.FRUIT)
        advanceUntilIdle()
        assertEquals(20, vm.uiState.value.filteredFoods.size)

        vm.updateSearchQuery("ban")
        advanceUntilIdle()
        assertEquals(listOf("Banana"), vm.uiState.value.filteredFoods.map { it.name })

        // Validação de campo inválido mantém erro no editor
        var savedCalled = false
        vm.saveFood(
            editingFood = null,
            name = "",
            variant = "",
            category = FoodCategory.OTHER,
            rawReferenceQuantity = "100",
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            rawKcal = "100",
            rawProtein = "10",
            rawCarbs = "10",
            rawFat = "2",
            rawGramsPerUnit = "",
            rawGramsPerMl = "",
            rawPreparedPerRawFactor = "",
            notes = ""
        ) { savedCalled = true }
        advanceUntilIdle()
        assertEquals(false, savedCalled)
        assertNotNull(vm.uiState.value.editorError)

        // Criação válida
        vm.saveFood(
            editingFood = null,
            name = "Whey",
            variant = "Concentrado",
            category = FoodCategory.PROTEIN,
            rawReferenceQuantity = "30",
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            rawKcal = "120",
            rawProtein = "24",
            rawCarbs = "3",
            rawFat = "1,5",
            rawGramsPerUnit = "",
            rawGramsPerMl = "",
            rawPreparedPerRawFactor = "",
            notes = ""
        ) { savedCalled = true }
        advanceUntilIdle()
        assertEquals(true, savedCalled)
        assertNull(vm.uiState.value.editorError)
        assertEquals(151, vm.uiState.value.allFoods.size)

        // Exclusão protegida exibe banner
        fakeRepo.inUseIds += 1L
        vm.deleteFood(vm.uiState.value.allFoods.first { it.id == 1L })
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.bannerMessage)

        // Edição de alimento existente e consumo de banner/erro
        vm.consumeBannerMessage()
        advanceUntilIdle()
        assertNull(vm.uiState.value.bannerMessage)
        val existing = vm.uiState.value.allFoods.first { it.id == 2L }
        var editedSaved = false
        vm.saveFood(
            editingFood = existing,
            name = existing.name,
            variant = "Caipira",
            category = existing.category,
            rawReferenceQuantity = "1",
            referenceUnit = existing.referenceUnit,
            referencePrepState = existing.referencePrepState,
            rawKcal = "75",
            rawProtein = "6,5",
            rawCarbs = "0,5",
            rawFat = "5",
            rawGramsPerUnit = "55",
            rawGramsPerMl = "",
            rawPreparedPerRawFactor = "",
            notes = "Editado"
        ) { editedSaved = true }
        advanceUntilIdle()
        assertEquals(true, editedSaved)

        // Fator opcional inválido gera erro e clearEditorError limpa
        vm.saveFood(
            editingFood = null,
            name = "Teste",
            variant = "",
            category = FoodCategory.OTHER,
            rawReferenceQuantity = "100",
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            rawKcal = "10",
            rawProtein = "1",
            rawCarbs = "1",
            rawFat = "1",
            rawGramsPerUnit = "-5",
            rawGramsPerMl = "",
            rawPreparedPerRawFactor = "",
            notes = ""
        ) {}
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.editorError)
        vm.clearEditorError()
        advanceUntilIdle()
        assertNull(vm.uiState.value.editorError)

        // Salvar e remover preço de referência
        var priceSaved = false
        vm.savePrice(1L, "24,00", "30", FoodUnit.UNIT, FoodPrepState.RAW) { priceSaved = true }
        advanceUntilIdle()
        assertEquals(true, priceSaved)
        assertEquals(2400L, vm.uiState.value.pricesByFoodId[1L]?.priceCents)

        vm.removePrice(1L)
        advanceUntilIdle()
        assertNull(vm.uiState.value.pricesByFoodId[1L])

        job.cancel()
    }

    @Test
    fun saveFoodPurchaseFormCanBeConfiguredAndRemovedWithoutPrice() = runTest(testDispatcher) {
        val vm = FoodCatalogViewModel(fakeRepo, fakePriceRepo)
        val job = launch { vm.uiState.collect() }
        advanceUntilIdle()
        val rice = vm.uiState.value.allFoods.first { it.stableKey == "arroz" }
        vm.saveFood(
            editingFood = rice,
            name = rice.name,
            variant = rice.variant,
            category = rice.category,
            rawReferenceQuantity = rice.referenceQuantity.toString(),
            referenceUnit = rice.referenceUnit,
            referencePrepState = rice.referencePrepState,
            rawKcal = rice.kcal.toString(),
            rawProtein = rice.proteinGrams.toString(),
            rawCarbs = rice.carbsGrams.toString(),
            rawFat = rice.fatGrams.toString(),
            rawGramsPerUnit = "",
            rawGramsPerMl = "",
            rawPreparedPerRawFactor = rice.preparedPerRawFactor.toString(),
            notes = rice.notes,
            purchaseUnit = FoodUnit.GRAM,
            purchasePrepState = FoodPrepState.RAW
        ) {}
        advanceUntilIdle()
        assertEquals(FoodUnit.GRAM, vm.uiState.value.allFoods.first { it.id == rice.id }.purchaseUnit)
        assertNull(vm.uiState.value.pricesByFoodId[rice.id])

        val configured = vm.uiState.value.allFoods.first { it.id == rice.id }
        vm.saveFood(
            editingFood = configured,
            name = configured.name,
            variant = configured.variant,
            category = configured.category,
            rawReferenceQuantity = configured.referenceQuantity.toString(),
            referenceUnit = configured.referenceUnit,
            referencePrepState = configured.referencePrepState,
            rawKcal = configured.kcal.toString(),
            rawProtein = configured.proteinGrams.toString(),
            rawCarbs = configured.carbsGrams.toString(),
            rawFat = configured.fatGrams.toString(),
            rawGramsPerUnit = "",
            rawGramsPerMl = "",
            rawPreparedPerRawFactor = configured.preparedPerRawFactor.toString(),
            notes = configured.notes
        ) {}
        advanceUntilIdle()
        assertNull(vm.uiState.value.allFoods.first { it.id == rice.id }.purchaseUnit)
        assertNull(vm.uiState.value.allFoods.first { it.id == rice.id }.purchasePrepState)
        job.cancel()
    }

    private class FakeFoodRepository : FoodRepository {
        private val items = MutableStateFlow(
            FoodSeedData.defaultFoods.mapIndexed { idx, f -> f.copy(id = idx + 1L) }
        )
        val inUseIds = mutableSetOf<Long>()

        override fun observeAllFoods(): Flow<List<FoodItemEntity>> = items
        override suspend fun getAllFoods(): List<FoodItemEntity> = items.value
        override suspend fun getFoodById(id: Long): FoodItemEntity? = items.value.firstOrNull { it.id == id }

        override suspend fun createFood(
            name: String,
            variant: String,
            category: FoodCategory,
            referenceQuantity: Double,
            referenceUnit: FoodUnit,
            referencePrepState: FoodPrepState,
            kcal: Double,
            proteinGrams: Double,
            carbsGrams: Double,
            fatGrams: Double,
            gramsPerUnit: Double?,
            gramsPerMl: Double?,
            preparedPerRawFactor: Double?,
            purchaseUnit: FoodUnit?,
            purchasePrepState: FoodPrepState?,
            notes: String
        ): Long {
            if (items.value.any { it.name.equals(name.trim(), ignoreCase = true) && it.variant.equals(variant.trim(), ignoreCase = true) }) {
                throw DuplicateResourceException("Duplicado")
            }
            val nextId = (items.value.maxOfOrNull { it.id } ?: 0L) + 1L
            items.value = items.value + FoodItemEntity(
                id = nextId,
                stableKey = "food_$nextId",
                name = name.trim(),
                variant = variant.trim(),
                category = category,
                referenceQuantity = referenceQuantity,
                referenceUnit = referenceUnit,
                referencePrepState = referencePrepState,
                kcal = kcal,
                proteinGrams = proteinGrams,
                carbsGrams = carbsGrams,
                fatGrams = fatGrams,
                gramsPerUnit = gramsPerUnit,
                gramsPerMl = gramsPerMl,
                preparedPerRawFactor = preparedPerRawFactor,
                notes = notes.trim(),
                purchaseUnit = purchaseUnit,
                purchasePrepState = purchasePrepState
            )
            return nextId
        }

        override suspend fun updateFood(food: FoodItemEntity) {
            items.value = items.value.map { if (it.id == food.id) food else it }
        }

        override suspend fun deleteFood(id: Long) {
            if (id in inUseIds) throw ResourceInUseException("Alimento em uso.")
            items.value = items.value.filterNot { it.id == id }
        }
    }

    private class FakeFoodPriceRepository : FoodPriceRepository {
        private val prices = MutableStateFlow<List<FoodPriceEntity>>(emptyList())
        override fun observeAllPrices(): Flow<List<FoodPriceEntity>> = prices
        override suspend fun getAllPrices(): List<FoodPriceEntity> = prices.value
        override suspend fun getPriceForFood(foodItemId: Long): FoodPriceEntity? =
            prices.value.firstOrNull { it.foodItemId == foodItemId }

        override suspend fun upsertPrice(
            foodItemId: Long,
            priceCents: Long,
            packageQuantity: Double,
            packageUnit: FoodUnit,
            packagePrepState: FoodPrepState,
            updatedAtEpochMs: Long
        ) {
            val entity = FoodPriceEntity(foodItemId, priceCents, packageQuantity, packageUnit, packagePrepState, updatedAtEpochMs)
            prices.value = prices.value.filterNot { it.foodItemId == foodItemId } + entity
        }

        override suspend fun removePrice(foodItemId: Long) {
            prices.value = prices.value.filterNot { it.foodItemId == foodItemId }
        }
    }
}
