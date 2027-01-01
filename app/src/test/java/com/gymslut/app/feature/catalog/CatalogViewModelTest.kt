package com.gymslut.app.feature.catalog

import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.entity.ExerciseEntity
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.model.DuplicateResourceException
import com.gymslut.app.data.model.ExerciseWithEquipment
import com.gymslut.app.data.model.ResourceInUseException
import com.gymslut.app.data.model.filterCatalog
import com.gymslut.app.data.repository.CatalogRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CatalogViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeRepo: FakeCatalogRepository
    private lateinit var viewModel: CatalogViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        fakeRepo = FakeCatalogRepository()
        viewModel = CatalogViewModel(fakeRepo)
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
    }

    @Test
    fun filters_combineSearchMuscleEquipmentAndCategoryTabs() = runTest(testDispatcher) {
        val collectJob = launch { viewModel.uiState.collect() }
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.hasActiveFilters)

        // Filtro por músculo secundário também encontra o exercício
        viewModel.selectMuscleFilter(MuscleGroup.TRICEPS)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.hasActiveFilters)
        assertEquals(1, viewModel.uiState.value.exercises.size)

        viewModel.selectMuscleFilter(MuscleGroup.CHEST)
        viewModel.selectEquipmentFilter(1L)
        viewModel.updateSearchQuery("Supino")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(1, state.exercises.size)
        assertEquals("Supino Reto", state.exercises.first().exercise.name)

        // Trocar para aba Aparelhos e filtrar por categoria
        viewModel.selectTab(CatalogTab.EQUIPMENT)
        viewModel.selectCategoryFilter(EquipmentCategory.CABLE)
        viewModel.updateSearchQuery("Polia")
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.hasActiveFilters)
        assertEquals(1, viewModel.uiState.value.filteredEquipment.size)

        viewModel.clearFilters()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.hasActiveFilters)
        assertEquals(2, viewModel.uiState.value.filteredEquipment.size)
        assertEquals(2, viewModel.uiState.value.exercises.size)
        collectJob.cancel()
    }

    @Test
    fun saveEquipmentAndExercise_validatesCreatesEditsAndClearsMessages() = runTest(testDispatcher) {
        val collectJob = launch { viewModel.uiState.collect() }
        advanceUntilIdle()

        var succeeded = false
        viewModel.saveEquipment(null, "   ", EquipmentCategory.MACHINE, "") { succeeded = true }
        advanceUntilIdle()
        assertFalse(succeeded)
        assertNotNull(viewModel.uiState.value.formError)
        viewModel.clearFormError()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.formError)

        viewModel.saveEquipment(null, "Supino Reto", EquipmentCategory.BENCH_RACK, "") { succeeded = true }
        advanceUntilIdle()
        assertFalse(succeeded)
        assertTrue(viewModel.uiState.value.formError!!.contains("Já existe"))

        viewModel.saveEquipment(null, "Hack 45", EquipmentCategory.MACHINE, "Novo") { succeeded = true }
        advanceUntilIdle()
        assertTrue(succeeded)
        assertNull(viewModel.uiState.value.formError)
        assertTrue(viewModel.uiState.value.feedbackMessage!!.contains("adicionado"))

        // Edição de aparelho
        val createdEq = viewModel.uiState.value.allEquipment.last()
        var editedEq = false
        viewModel.saveEquipment(createdEq.id, "Hack 45 Pro", EquipmentCategory.MACHINE, "Edit") { editedEq = true }
        advanceUntilIdle()
        assertTrue(editedEq)
        assertTrue(viewModel.uiState.value.feedbackMessage!!.contains("atualizado"))
        viewModel.clearFeedbackMessage()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.feedbackMessage)

        // Validações e CRUD de exercício
        var exSaved = false
        viewModel.saveExercise(null, "  ", MuscleGroup.QUADS, null, 1L, "") { exSaved = true }
        advanceUntilIdle()
        assertFalse(exSaved)
        assertNotNull(viewModel.uiState.value.formError)

        viewModel.saveExercise(null, "Hack Squat", MuscleGroup.QUADS, null, null, "") { exSaved = true }
        advanceUntilIdle()
        assertFalse(exSaved)
        assertTrue(viewModel.uiState.value.formError!!.contains("aparelho"))

        viewModel.saveExercise(null, "Hack Squat", MuscleGroup.QUADS, MuscleGroup.GLUTES, createdEq.id, "Descer bem") {
            exSaved = true
        }
        advanceUntilIdle()
        assertTrue(exSaved)

        val createdEx = viewModel.uiState.value.exercises.first { it.exercise.name == "Hack Squat" }

        // Duplicidade de exercício no mesmo aparelho é rejeitada com formError
        var duplicateExSaved = false
        viewModel.saveExercise(null, "  hack squat ", MuscleGroup.QUADS, null, createdEq.id, "") {
            duplicateExSaved = true
        }
        advanceUntilIdle()
        assertFalse(duplicateExSaved)
        assertTrue(viewModel.uiState.value.formError!!.contains("Já existe"))

        var exEdited = false
        viewModel.saveExercise(
            createdEx.exercise.id,
            "Hack Squat Profundo",
            MuscleGroup.QUADS,
            null,
            createdEq.id,
            ""
        ) { exEdited = true }
        advanceUntilIdle()
        assertTrue(exEdited)
        assertTrue(viewModel.uiState.value.exercises.any { it.exercise.name == "Hack Squat Profundo" })

        collectJob.cancel()
    }

    @Test
    fun deleteResources_handlesSuccessAndInUseErrors() = runTest(testDispatcher) {
        val collectJob = launch { viewModel.uiState.collect() }
        advanceUntilIdle()

        val eqInUse = viewModel.uiState.value.allEquipment.first()
        viewModel.deleteEquipment(eqInUse)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.feedbackMessage!!.contains("Não é possível excluir"))

        val exInUse = viewModel.uiState.value.exercises.first()
        fakeRepo.inUseExerciseIds.add(exInUse.exercise.id)
        viewModel.deleteExercise(exInUse)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.feedbackMessage!!.contains("fichas"))

        // Exclusão bem-sucedida quando não está em uso
        val freeEx = viewModel.uiState.value.exercises.last()
        viewModel.deleteExercise(freeEx)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.feedbackMessage!!.contains("excluído"))

        val freeEq = viewModel.uiState.value.allEquipment.last()
        viewModel.deleteEquipment(freeEq)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.feedbackMessage!!.contains("excluído"))

        collectJob.cancel()
    }

    @Test
    fun saveExercise_createsAndUpdatesNonDefaultTrackingType() = runTest(testDispatcher) {
        val collectJob = launch { viewModel.uiState.collect() }
        advanceUntilIdle()

        var created = false
        viewModel.saveExercise(
            editingId = null,
            name = "Prancha Lateral",
            primaryMuscle = MuscleGroup.CORE,
            secondaryMuscle = null,
            equipmentId = 1L,
            notes = "",
            youtubeUrl = null,
            existingCustomImagePath = null,
            pendingImageUri = null,
            removeCustomImage = false,
            trackingType = ExerciseTrackingType.DURATION
        ) { created = true }
        advanceUntilIdle()

        assertTrue(created)
        val createdExercise = viewModel.uiState.value.exercises.first { it.exercise.name == "Prancha Lateral" }
        assertEquals(ExerciseTrackingType.DURATION, createdExercise.exercise.trackingType)

        var updated = false
        viewModel.saveExercise(
            editingId = createdExercise.exercise.id,
            name = "Prancha Lateral",
            primaryMuscle = MuscleGroup.CORE,
            secondaryMuscle = null,
            equipmentId = 1L,
            notes = "Atualizado",
            youtubeUrl = null,
            existingCustomImagePath = null,
            pendingImageUri = null,
            removeCustomImage = false,
            trackingType = ExerciseTrackingType.BODYWEIGHT_REPS
        ) { updated = true }
        advanceUntilIdle()

        assertTrue(updated)
        val updatedExercise = viewModel.uiState.value.exercises.first { it.exercise.id == createdExercise.exercise.id }
        assertEquals(ExerciseTrackingType.BODYWEIGHT_REPS, updatedExercise.exercise.trackingType)

        collectJob.cancel()
    }

    @Test
    fun accentInsensitiveSearch_allExercisesPreservedAndOrphanEquipmentFilterCleared() = runTest(testDispatcher) {
        val collectJob = launch { viewModel.uiState.collect() }
        advanceUntilIdle()

        viewModel.saveEquipment(null, "Tríceps Máquina", EquipmentCategory.MACHINE, "", null, null, false) {}
        advanceUntilIdle()
        val machineId = viewModel.uiState.value.allEquipment.first { it.name == "Tríceps Máquina" }.id
        viewModel.saveExercise(
            null, "Agachamento Búlgaro", MuscleGroup.QUADS, null, machineId, "", null, null, null, false
        ) {}
        advanceUntilIdle()

        // Busca sem acento encontra itens acentuados e allExercises permanece completo
        viewModel.updateSearchQuery("triceps")
        advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.exercises.size)
        assertEquals(1, viewModel.uiState.value.filteredEquipment.size)
        assertEquals(3, viewModel.uiState.value.allExercises.size)

        val pickerFiltered = viewModel.uiState.value.allExercises.filterCatalog("bulgaro", null)
        assertEquals(1, pickerFiltered.size)

        // Excluir aparelho selecionado limpa selectedEquipmentId automaticamente
        viewModel.updateSearchQuery("")
        viewModel.selectEquipmentFilter(machineId)
        advanceUntilIdle()
        assertEquals(machineId, viewModel.uiState.value.selectedEquipmentId)

        val equipmentEntity = viewModel.uiState.value.allEquipment.first { it.id == machineId }
        val exerciseItem = viewModel.uiState.value.allExercises.first { it.exercise.equipmentId == machineId }
        viewModel.deleteExercise(exerciseItem)
        advanceUntilIdle()
        viewModel.deleteEquipment(equipmentEntity)
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.selectedEquipmentId)
        collectJob.cancel()
    }

    @Test
    fun saveWithPendingImage_persistsAndRollsBackNewlySavedImageOnError() = runTest(testDispatcher) {
        val deletedPaths = mutableListOf<String>()
        val fakeStorage = object : com.gymslut.app.core.media.CatalogMediaStorage {
            override suspend fun saveFromUri(kind: com.gymslut.app.core.media.MediaKind, sourceUri: android.net.Uri): Result<String> =
                Result.success("${kind.folder}/saved_123.jpg")
            override suspend fun saveBitmap(kind: com.gymslut.app.core.media.MediaKind, bitmap: android.graphics.Bitmap): String =
                "${kind.folder}/bmp.jpg"
            override fun resolveFile(relativePath: String?): java.io.File? = null
            override fun deleteImage(relativePath: String?) {
                if (relativePath != null) deletedPaths.add(relativePath)
            }
            override fun clearAllCustomMedia() = Unit
            override fun listRelativePaths(): Set<String> = emptySet()
            override fun inspectStats(): com.gymslut.app.core.media.MediaStorageStats =
                com.gymslut.app.core.media.MediaStorageStats(0, 0L)
            override fun mediaRootDir(): java.io.File? = null
            override fun createTempCameraCapture(): Pair<android.net.Uri, java.io.File>? = null
            override fun deleteTempFile(file: java.io.File?) = Unit
        }
        val vm = CatalogViewModel(fakeRepo, fakeStorage, ioDispatcher = testDispatcher)
        val collectJob = launch { vm.uiState.collect() }
        advanceUntilIdle()

        // Sucesso ao salvar aparelho com foto
        var savedOk = false
        vm.saveEquipment(
            editingId = null,
            name = "Aparelho Com Foto",
            category = EquipmentCategory.MACHINE,
            notes = "",
            pendingImageUri = android.net.Uri.parse("content://test/photo.jpg")
        ) { savedOk = true }
        advanceUntilIdle()
        assertTrue(savedOk)
        assertTrue(deletedPaths.isEmpty())

        // Falha por nome duplicado deve fazer rollback da imagem recém-salva
        var failedOk = false
        vm.saveEquipment(
            editingId = null,
            name = "Aparelho Com Foto",
            category = EquipmentCategory.MACHINE,
            notes = "",
            pendingImageUri = android.net.Uri.parse("content://test/photo2.jpg")
        ) { failedOk = true }
        advanceUntilIdle()
        assertFalse(failedOk)
        assertEquals(listOf("equipment/saved_123.jpg"), deletedPaths)

        collectJob.cancel()
    }

    @Test
    fun academyDueCount_countsDueValidCardsAndRefreshesOnTimeAdvance() = runTest(testDispatcher) {
        var nowMs = 1_700_000_000_000L
        val timeProvider = object : com.gymslut.app.core.time.CurrentTimeProvider {
            override fun nowInstant(): java.time.Instant = java.time.Instant.ofEpochMilli(nowMs)
        }
        val cards = MutableStateFlow(
            listOf(
                com.gymslut.app.data.local.entity.AcademyCardEntity(
                    id = 1L,
                    stableKey = "equipment:1:equipment",
                    sourceType = com.gymslut.app.data.local.entity.AcademyCardSourceType.EQUIPMENT,
                    sourceId = 1L,
                    category = com.gymslut.app.data.local.entity.AcademyCardCategory.EQUIPMENT,
                    status = com.gymslut.app.data.local.entity.AcademyCardStatus.ACTIVE,
                    state = com.gymslut.app.core.academy.fsrs.AcademyCardState.REVIEW,
                    dueEpochMs = nowMs - 1_000L,
                    createdAtEpochMs = nowMs,
                    updatedAtEpochMs = nowMs
                ),
                com.gymslut.app.data.local.entity.AcademyCardEntity(
                    id = 2L,
                    stableKey = "equipment:2:equipment",
                    sourceType = com.gymslut.app.data.local.entity.AcademyCardSourceType.EQUIPMENT,
                    sourceId = 2L,
                    category = com.gymslut.app.data.local.entity.AcademyCardCategory.EQUIPMENT,
                    status = com.gymslut.app.data.local.entity.AcademyCardStatus.ACTIVE,
                    state = com.gymslut.app.core.academy.fsrs.AcademyCardState.LEARNING,
                    dueEpochMs = nowMs + 60_000L,
                    createdAtEpochMs = nowMs,
                    updatedAtEpochMs = nowMs
                )
            )
        )
        val academyRepo = object : com.gymslut.app.data.repository.AcademyRepository {
            override fun observeActiveCards() = cards
            override suspend fun getCardById(cardId: Long) = null
            override suspend fun getCardByStableKey(stableKey: String) = null
            override suspend fun upsertCardByStableKey(card: com.gymslut.app.data.local.entity.AcademyCardEntity) = card
            override suspend fun setCardStatus(cardId: Long, status: com.gymslut.app.data.local.entity.AcademyCardStatus) = null
            override suspend fun getDueCards(nowEpochMs: Long?) = emptyList<com.gymslut.app.data.local.entity.AcademyCardEntity>()
            override suspend fun getNewCards(limit: Int) = emptyList<com.gymslut.app.data.local.entity.AcademyCardEntity>()
            override suspend fun getReviewLogsForCard(cardId: Long) = emptyList<com.gymslut.app.data.local.entity.AcademyReviewLogEntity>()
            override suspend fun countReviewsBetween(startEpochMs: Long, endEpochMs: Long) = 0
            override suspend fun predictIntervals(cardId: Long, atEpochMs: Long?, desiredRetention: Double?) =
                emptyMap<com.gymslut.app.core.academy.fsrs.AcademyRating, com.gymslut.app.core.academy.fsrs.FsrsIntervalPrediction>()
            override suspend fun recordReview(
                cardId: Long,
                rating: com.gymslut.app.core.academy.fsrs.AcademyRating,
                requestKey: String,
                reviewedAtEpochMs: Long?,
                desiredRetention: Double?
            ): com.gymslut.app.data.repository.AcademyReviewResult = error("unused")
        }

        val vm = CatalogViewModel(
            catalogRepository = fakeRepo,
            academyRepository = academyRepo,
            currentTimeProvider = timeProvider
        )
        val job = launch { vm.uiState.collect() }
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.academyDueCount)

        nowMs += 120_000L
        vm.refreshAcademyDueCount()
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.academyDueCount)
        job.cancel()
    }

    private class FakeCatalogRepository : CatalogRepository {
        private val equipmentFlow = MutableStateFlow(
            listOf(
                EquipmentEntity(id = 1L, name = "Supino Reto", category = EquipmentCategory.BENCH_RACK),
                EquipmentEntity(id = 2L, name = "Polia Alta", category = EquipmentCategory.CABLE)
            )
        )
        private val exercisesFlow = MutableStateFlow(
            listOf(
                ExerciseEntity(
                    id = 10L,
                    name = "Supino Reto",
                    primaryMuscle = MuscleGroup.CHEST,
                    secondaryMuscle = MuscleGroup.TRICEPS,
                    equipmentId = 1L
                ),
                ExerciseEntity(
                    id = 11L,
                    name = "Puxada Frontal",
                    primaryMuscle = MuscleGroup.BACK,
                    secondaryMuscle = MuscleGroup.BICEPS,
                    equipmentId = 2L
                )
            )
        )
        val inUseExerciseIds = mutableSetOf<Long>()
        private var nextId = 100L

        override fun observeEquipment(): Flow<List<EquipmentEntity>> = equipmentFlow

        override fun observeExercisesWithEquipment(): Flow<List<ExerciseWithEquipment>> =
            exercisesFlow.map { list ->
                val eqById = equipmentFlow.value.associateBy { it.id }
                list.mapNotNull { ex ->
                    val eq = eqById[ex.equipmentId] ?: return@mapNotNull null
                    ExerciseWithEquipment(ex, eq.name, eq.category)
                }
            }

        override suspend fun createEquipment(
            name: String,
            category: EquipmentCategory,
            notes: String,
            customImagePath: String?,
            loadIncrementKg: Double?
        ): Long {
            if (equipmentFlow.value.any { it.name.equals(name.trim(), ignoreCase = true) }) {
                throw DuplicateResourceException("Já existe um aparelho com o nome \"$name\".")
            }
            val id = nextId++
            equipmentFlow.value = equipmentFlow.value + EquipmentEntity(
                id, name.trim(), category, notes, true, customImagePath = customImagePath, loadIncrementKg = loadIncrementKg
            )
            return id
        }

        override suspend fun updateEquipment(
            id: Long,
            name: String,
            category: EquipmentCategory,
            notes: String,
            customImagePath: String?,
            loadIncrementKg: Double?
        ) {
            equipmentFlow.value = equipmentFlow.value.map {
                if (it.id == id) it.copy(
                    name = name.trim(), category = category, notes = notes,
                    customImagePath = customImagePath, loadIncrementKg = loadIncrementKg
                ) else it
            }
        }

        override suspend fun deleteEquipment(id: Long) {
            if (exercisesFlow.value.any { it.equipmentId == id }) {
                throw ResourceInUseException("Não é possível excluir porque há exercícios vinculados.")
            }
            equipmentFlow.value = equipmentFlow.value.filterNot { it.id == id }
        }

        override suspend fun createExercise(
            name: String,
            primaryMuscle: MuscleGroup,
            secondaryMuscle: MuscleGroup?,
            equipmentId: Long,
            notes: String,
            youtubeUrl: String?,
            customImagePath: String?,
            trackingType: ExerciseTrackingType
        ): Long {
            val clean = name.trim()
            if (exercisesFlow.value.any { it.equipmentId == equipmentId && it.name.equals(clean, ignoreCase = true) }) {
                throw DuplicateResourceException("Já existe o exercício \"$clean\" neste aparelho.")
            }
            val id = nextId++
            exercisesFlow.value = exercisesFlow.value + ExerciseEntity(
                id = id,
                name = clean,
                primaryMuscle = primaryMuscle,
                secondaryMuscle = secondaryMuscle,
                equipmentId = equipmentId,
                notes = notes,
                isCustom = true,
                youtubeUrl = youtubeUrl,
                customImagePath = customImagePath,
                trackingType = trackingType
            )
            return id
        }

        override suspend fun updateExercise(
            id: Long,
            name: String,
            primaryMuscle: MuscleGroup,
            secondaryMuscle: MuscleGroup?,
            equipmentId: Long,
            notes: String,
            youtubeUrl: String?,
            customImagePath: String?,
            trackingType: ExerciseTrackingType
        ) {
            exercisesFlow.value = exercisesFlow.value.map {
                if (it.id == id) {
                    it.copy(
                        name = name.trim(),
                        primaryMuscle = primaryMuscle,
                        secondaryMuscle = secondaryMuscle,
                        equipmentId = equipmentId,
                        notes = notes,
                        youtubeUrl = youtubeUrl,
                        customImagePath = customImagePath,
                        trackingType = trackingType
                    )
                } else {
                    it
                }
            }
        }

        override suspend fun deleteExercise(id: Long) {
            if (inUseExerciseIds.contains(id)) {
                throw ResourceInUseException("Não é possível excluir porque faz parte de fichas de treino.")
            }
            exercisesFlow.value = exercisesFlow.value.filterNot { it.id == id }
        }
    }

    @Test
    fun loadIncrementKg_parsesFormatsAndValidatesWithBigDecimal() {
        assertNull(CatalogViewModel.parseOptionalLoadIncrementKg("   "))
        assertEquals(2.5, CatalogViewModel.parseOptionalLoadIncrementKg("2,5")!!, 0.0001)
        assertEquals(1.25, CatalogViewModel.parseOptionalLoadIncrementKg("1.25")!!, 0.0001)
        assertEquals("2.5", CatalogViewModel.formatLoadIncrementInput(2.5))
        assertEquals("5", CatalogViewModel.formatLoadIncrementInput(5.0))
        assertEquals("", CatalogViewModel.formatLoadIncrementInput(null))
        assertTrue(runCatching { CatalogViewModel.parseOptionalLoadIncrementKg("0") }.isFailure)
        assertTrue(runCatching { CatalogViewModel.parseOptionalLoadIncrementKg("-2.5") }.isFailure)
    }
}
