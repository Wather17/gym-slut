package com.gymslut.app.debugtools

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.gymslut.app.core.cloud.CloudBackupManager
import com.gymslut.app.core.cloud.CloudBackupScheduler
import com.gymslut.app.core.cloud.R2Config
import com.gymslut.app.core.cloud.R2CredentialsStore
import com.gymslut.app.core.notification.ActiveWorkoutNotificationController
import com.gymslut.app.core.notification.ReminderManager
import com.gymslut.app.core.notification.RestAlertNotifier
import com.gymslut.app.core.notification.WorkoutNotificationRenderState
import com.gymslut.app.core.notification.WorkoutNotificationDeleteReceiver
import com.gymslut.app.core.notification.WorkoutNotificationRestoreWorker
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.feature.bodyweight.BodyWeightFormatters
import com.gymslut.app.feature.bodyweight.BodyWeightInputResult
import com.gymslut.app.feature.workout.RestTimerSessionManager
import com.gymslut.app.feature.workout.RestTimerState
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class DebugToolsUiState(
    val diagnostics: DebugDiagnosticsSnapshot = DebugDiagnosticsSnapshot(),
    val simulatedDate: LocalDate? = null,
    val effectiveDate: LocalDate = LocalDate.now(),
    val timerOverrideSeconds: Int? = null,
    val activeTimerState: RestTimerState = RestTimerState(),
    val workoutNotificationState: WorkoutNotificationRenderState = WorkoutNotificationRenderState.Inactive,
    val notificationQuickReplyInput: String = "",
    val simulatedWeightState: DebugSimulatedWeightState = DebugSimulatedWeightState(),
    val simulatedWaistState: DebugSimulatedSeriesState = DebugSimulatedSeriesState(),
    val cloudBackupMode: DebugCloudBackupMode = DebugCloudBackupMode.REAL,
    val healthSimulationMode: DebugHealthSimulationMode = DebugHealthSimulationMode.REAL,
    val isLoading: Boolean = false,
    val isBusy: Boolean = false,
    val feedbackMessage: String? = null
)

@HiltViewModel
class DebugToolsViewModel internal constructor(
    private val diagnosticsRepository: DebugDiagnosticsRepository,
    private val debugDataManager: DebugDataManager,
    private val dateOverrideStore: DebugDateOverrideStore,
    private val timerOverrideStore: DebugTimerOverrideStore,
    private val weightSimulator: DebugWeightSimulator,
    private val waistSimulator: DebugWaistSimulator,
    private val restTimerSessionManager: RestTimerSessionManager,
    private val restAlertNotifier: RestAlertNotifier,
    private val preferencesRepository: PreferencesRepository,
    private val mediaSimulator: DebugMediaSimulator? = null,
    private val cloudOverrideStore: DebugCloudBackupOverrideStore? = null,
    private val debugCloudClient: DebugCloudBackupClient? = null,
    private val r2CredentialsStore: R2CredentialsStore? = null,
    private val cloudBackupManager: CloudBackupManager? = null,
    private val cloudBackupScheduler: CloudBackupScheduler? = null,
    private val workoutNotificationController: ActiveWorkoutNotificationController? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val appContext: Context? = null,
    private val reminderManager: ReminderManager? = null,
    private val healthSimulator: DebugHealthSimulator? = null,
    private val healthOverrideStore: DebugHealthOverrideStore? = null
) : ViewModel() {

    @Inject
    constructor(
        diagnosticsRepository: DebugDiagnosticsRepository,
        debugDataManager: DebugDataManager,
        dateOverrideStore: DebugDateOverrideStore,
        timerOverrideStore: DebugTimerOverrideStore,
        weightSimulator: DebugWeightSimulator,
        waistSimulator: DebugWaistSimulator,
        restTimerSessionManager: RestTimerSessionManager,
        restAlertNotifier: RestAlertNotifier,
        preferencesRepository: PreferencesRepository,
        mediaSimulator: DebugMediaSimulator?,
        cloudOverrideStore: DebugCloudBackupOverrideStore?,
        debugCloudClient: DebugCloudBackupClient?,
        r2CredentialsStore: R2CredentialsStore?,
        cloudBackupManager: CloudBackupManager?,
        cloudBackupScheduler: CloudBackupScheduler?,
        workoutNotificationController: ActiveWorkoutNotificationController,
        @ApplicationContext appContext: Context,
        reminderManager: ReminderManager,
        healthSimulator: DebugHealthSimulator,
        healthOverrideStore: DebugHealthOverrideStore?
    ) : this(
        diagnosticsRepository = diagnosticsRepository,
        debugDataManager = debugDataManager,
        dateOverrideStore = dateOverrideStore,
        timerOverrideStore = timerOverrideStore,
        weightSimulator = weightSimulator,
        waistSimulator = waistSimulator,
        restTimerSessionManager = restTimerSessionManager,
        restAlertNotifier = restAlertNotifier,
        preferencesRepository = preferencesRepository,
        mediaSimulator = mediaSimulator,
        cloudOverrideStore = cloudOverrideStore,
        debugCloudClient = debugCloudClient,
        r2CredentialsStore = r2CredentialsStore,
        cloudBackupManager = cloudBackupManager,
        cloudBackupScheduler = cloudBackupScheduler,
        workoutNotificationController = workoutNotificationController,
        ioDispatcher = Dispatchers.IO,
        appContext = appContext,
        reminderManager = reminderManager,
        healthSimulator = healthSimulator,
        healthOverrideStore = healthOverrideStore
    )

    private val _uiState = MutableStateFlow(
        DebugToolsUiState(
            simulatedDate = dateOverrideStore.overrideDate.value,
            effectiveDate = dateOverrideStore.effectiveDate(),
            timerOverrideSeconds = timerOverrideStore.overrideSeconds.value,
            activeTimerState = restTimerSessionManager.state.value,
            workoutNotificationState = workoutNotificationController?.renderState?.value
                ?: WorkoutNotificationRenderState.Inactive,
            simulatedWeightState = weightSimulator.state.value,
            simulatedWaistState = waistSimulator.state.value,
            cloudBackupMode = cloudOverrideStore?.mode?.value ?: DebugCloudBackupMode.REAL,
            healthSimulationMode = healthOverrideStore?.mode?.value ?: DebugHealthSimulationMode.REAL,
            isLoading = true
        )
    )
    val uiState: StateFlow<DebugToolsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            dateOverrideStore.overrideDate.collect { overrideDate ->
                _uiState.update {
                    it.copy(
                        simulatedDate = overrideDate,
                        effectiveDate = dateOverrideStore.effectiveDate()
                    )
                }
            }
        }
        viewModelScope.launch {
            timerOverrideStore.overrideSeconds.collect { overrideSeconds ->
                _uiState.update { it.copy(timerOverrideSeconds = overrideSeconds) }
            }
        }
        viewModelScope.launch {
            weightSimulator.state.collect { weightState ->
                _uiState.update { it.copy(simulatedWeightState = weightState) }
            }
        }
        viewModelScope.launch {
            waistSimulator.state.collect { waistState ->
                _uiState.update { it.copy(simulatedWaistState = waistState) }
            }
        }
        viewModelScope.launch {
            restTimerSessionManager.state.collect { timerState ->
                _uiState.update {
                    it.copy(
                        activeTimerState = timerState,
                        diagnostics = it.diagnostics.copy(timerState = timerState)
                    )
                }
            }
        }
        workoutNotificationController?.let { controller ->
            viewModelScope.launch {
                controller.renderState.collect { notificationState ->
                    _uiState.update { it.copy(workoutNotificationState = notificationState) }
                }
            }
        }
        cloudOverrideStore?.let { store ->
            viewModelScope.launch {
                store.mode.collect { mode ->
                    _uiState.update { it.copy(cloudBackupMode = mode) }
                }
            }
        }
        healthOverrideStore?.let { store ->
            viewModelScope.launch {
                store.mode.collect { mode ->
                    _uiState.update { it.copy(healthSimulationMode = mode) }
                }
            }
        }
        refreshDiagnostics()
    }

    fun refreshDiagnostics() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                val snapshot = diagnosticsRepository.loadSnapshot()
                _uiState.update { it.copy(diagnostics = snapshot, isLoading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        feedbackMessage = "Falha ao carregar diagnóstico: ${e.message ?: "erro"}"
                    )
                }
            }
        }
    }

    fun checkRemindersNow() {
        viewModelScope.launch {
            runCatching { reminderManager?.checkAllNow() }
                .onSuccess { _uiState.update { it.copy(feedbackMessage = "Verificação dos lembretes enfileirada.") } }
                .onFailure { error ->
                    _uiState.update { it.copy(feedbackMessage = error.message ?: "Falha ao verificar lembretes.") }
                }
        }
    }

    fun selectDayOfWeek(dayOfWeek: Int) {
        dateOverrideStore.selectDayOfWeek(dayOfWeek)
        val effective = dateOverrideStore.effectiveDate()
        _uiState.update {
            it.copy(feedbackMessage = "Data simulada: ${DebugDateFormatter.formatShort(effective)}.")
        }
        refreshDiagnostics()
    }

    fun shiftDateDays(deltaDays: Long) {
        dateOverrideStore.shiftDays(deltaDays)
        val effective = dateOverrideStore.effectiveDate()
        _uiState.update {
            it.copy(feedbackMessage = "Data simulada: ${DebugDateFormatter.formatShort(effective)}.")
        }
        refreshDiagnostics()
    }

    fun clearDateOverride() {
        dateOverrideStore.clear()
        _uiState.update {
            it.copy(feedbackMessage = "Usando data real do aparelho.")
        }
        refreshDiagnostics()
    }

    fun setTimerOverride(seconds: Int?) {
        timerOverrideStore.setOverrideSeconds(seconds)
        val message = if (seconds == null) {
            "Timer voltou para a duração normal da ficha."
        } else {
            "Timer de descanso forçado para ${seconds}s."
        }
        _uiState.update { it.copy(feedbackMessage = message) }
    }

    fun startTestTimer5s() {
        restTimerSessionManager.start(TEST_EXERCISE_NAME, TEST_TIMER_SECONDS)
        _uiState.update {
            it.copy(feedbackMessage = "Timer de teste iniciado (${TEST_TIMER_SECONDS}s).")
        }
    }

    fun triggerAlertNow() {
        viewModelScope.launch {
            val vibrate = preferencesRepository.workoutPreferences.first().restTimerVibrationEnabled
            restAlertNotifier.notifyRestFinished(TEST_EXERCISE_NAME, vibrate)
            _uiState.update {
                it.copy(feedbackMessage = "Alerta de fim de descanso disparado.")
            }
        }
    }

    fun cancelActiveTimer() {
        restTimerSessionManager.cancel()
        _uiState.update {
            it.copy(feedbackMessage = "Timer de descanso cancelado.")
        }
    }

    fun updateNotificationQuickReplyInput(value: String) {
        _uiState.update { it.copy(notificationQuickReplyInput = value) }
    }

    fun simulateNotificationCompleteSet() {
        val controller = workoutNotificationController ?: return
        viewModelScope.launch {
            val pending = controller.renderState.value as? WorkoutNotificationRenderState.PendingSet
            val succeeded = pending?.let { controller.completeFocusedSet(it.sessionId, it.set.id) } == true
            _uiState.update {
                it.copy(feedbackMessage = if (succeeded) "Série concluída pela notificação." else "Não há série pendente para concluir.")
            }
            refreshDiagnostics()
        }
    }

    fun simulateNotificationNextExercise() {
        val controller = workoutNotificationController ?: return
        viewModelScope.launch {
            val pending = controller.renderState.value as? WorkoutNotificationRenderState.PendingSet
            val succeeded = pending?.let { controller.nextExercise(it.sessionId) } == true
            _uiState.update {
                it.copy(feedbackMessage = if (succeeded) "Foco avançado para o próximo exercício." else "Não há outro exercício pendente.")
            }
            refreshDiagnostics()
        }
    }

    fun simulateNotificationQuickReply() {
        val controller = workoutNotificationController ?: return
        val input = _uiState.value.notificationQuickReplyInput
        viewModelScope.launch {
            val pending = controller.renderState.value as? WorkoutNotificationRenderState.PendingSet
            val succeeded = pending?.let {
                controller.submitQuickReply(it.sessionId, it.set.id, input)
            } == true
            _uiState.update {
                it.copy(
                    notificationQuickReplyInput = "",
                    feedbackMessage = if (succeeded) "Resposta rápida aplicada e série concluída." else "Resposta inválida ou série desatualizada."
                )
            }
            refreshDiagnostics()
        }
    }

    fun simulateNotificationDelete() {
        val context = appContext ?: return
        context.sendBroadcast(
            Intent(context, WorkoutNotificationDeleteReceiver::class.java)
                .setAction(com.gymslut.app.core.notification.RestTimerOngoingNotificationBuilder.ACTION_NOTIFICATION_DELETED)
        )
        _uiState.update { it.copy(feedbackMessage = "Simulação de descarte da notificação enviada.") }
    }

    fun testNotificationRestore() {
        val context = appContext ?: return
        val request = OneTimeWorkRequestBuilder<WorkoutNotificationRestoreWorker>().build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            WorkoutNotificationRestoreWorker.UNIQUE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
        _uiState.update { it.copy(feedbackMessage = "Teste de restauração pós-boot enfileirado.") }
    }

    fun applyPreset(preset: DebugMockPreset) {
        runDataAction(successMessage = "Cenário \"${preset.title}\" aplicado.") {
            debugDataManager.applyPreset(preset)
        }
    }

    fun clearHistoryOnly() {
        runDataAction(successMessage = "Histórico e sessões limpos.") {
            debugDataManager.clearHistoryOnly()
        }
    }

    fun seedTelemetrySixMonths() {
        runDataActionWithDynamicMessage {
            val count = debugDataManager.seedTelemetrySixMonths()
            "Telemetria simulada: $count eventos distribuídos em 6 meses."
        }
    }

    fun clearTelemetryOnly() {
        runDataAction(successMessage = "Eventos de telemetria limpos.") {
            debugDataManager.clearTelemetryOnly()
        }
    }

    fun generateMockCatalogPhotos() {
        val simulator = mediaSimulator ?: return
        runDataActionWithDynamicMessage {
            val result = simulator.generateMockCatalogPhotos()
            "Fotos geradas: ${result.equipmentPhotosGenerated} aparelhos, " +
                "${result.exercisePhotosGenerated} exercícios (${result.brokenPathExercises} caminho quebrado)."
        }
    }

    fun applyTestYouTubeLinks() {
        val simulator = mediaSimulator ?: return
        runDataActionWithDynamicMessage {
            val count = simulator.applyTestYouTubeLinks()
            "Links YouTube de teste aplicados em $count exercício(s)."
        }
    }

    fun clearLocalMediaOnly() {
        val simulator = mediaSimulator ?: return
        runDataActionWithDynamicMessage {
            val cleared = simulator.clearLocalMediaOnly()
            "Fotos locais removidas ($cleared registro(s) limpo(s))."
        }
    }

    fun resetPreferences() {
        runDataAction(successMessage = "Preferências restauradas para o padrão.") {
            debugDataManager.resetPreferences()
        }
    }

    fun factoryReset() {
        runDataAction(successMessage = "Reset de fábrica concluído.") {
            debugDataManager.factoryReset()
        }
    }

    fun restoreDefaultFoods() {
        runDataAction(successMessage = "Alimentos base (150 itens) restaurados sem duplicar existentes.") {
            debugDataManager.restoreDefaultFoods()
        }
    }

    fun addTestFoodVariants() {
        runDataAction(successMessage = "Variantes de teste adicionadas (Arroz Integral/Parboilizado).") {
            debugDataManager.addTestFoodVariants()
        }
    }

    fun loadDemoMealPlan() {
        runDataAction(successMessage = "Plano alimentar demo carregado e ativado.") {
            debugDataManager.loadDemoMealPlan()
        }
    }

    fun populateSampleFoodPrices() {
        runDataAction(successMessage = "Preços de exemplo preenchidos (Batata e Maçã mantidos sem preço).") {
            debugDataManager.populateSampleFoodPrices()
        }
    }

    fun populateAcademyDataset() {
        runDataActionWithDynamicMessage {
            val result = debugDataManager.populateAcademyDataset()
            "Dataset Gym Academy populado: ${result.activeCards} ativos " +
                "(${result.dueCards} devidos, ${result.relearningCards} reaprendizado, " +
                "${result.learnedCards} aprendidos, ${result.newCards} novos) • " +
                "${result.reviewLogsCount} revisões."
        }
    }

    fun resetAcademyOnly() {
        runDataAction(
            successMessage = "Dados da Gym Academy limpos (catálogo, treinos e dieta preservados)."
        ) {
            debugDataManager.resetAcademyOnly()
        }
    }

    fun loadTwentyEightDayHealthScenario() {
        val simulator = healthSimulator ?: return
        runDataActionWithDynamicMessage {
            val days = simulator.loadTwentyEightDayScenario()
            "Cenário de Saúde ($days dias: Sono, Passos e Água) carregado."
        }
    }

    fun clearHealthDataOnly() {
        val simulator = healthSimulator ?: return
        runDataAction(
            successMessage = "Dados de Saúde limpos (treinos, dieta e catálogo preservados)."
        ) {
            simulator.clearHealthDataOnly()
        }
    }

    fun setHealthSimulationMode(mode: DebugHealthSimulationMode) {
        val simulator = healthSimulator ?: run {
            healthOverrideStore?.setMode(mode)
            refreshDiagnostics()
            return
        }
        if (mode == DebugHealthSimulationMode.STALE) {
            runDataActionWithDynamicMessage {
                val days = simulator.loadStaleHealthScenario()
                "Simulação Saúde: ${mode.badgeLabel} ($days dias encerrados há ${DebugHealthSimulator.STALE_DAYS_BACK}d)."
            }
        } else {
            simulator.setSimulationMode(mode)
            refreshDiagnostics()
            _uiState.update { it.copy(feedbackMessage = "Modo Saúde Debug: ${mode.badgeLabel}.") }
        }
    }

    fun insertQuickWeight(rawWeightInput: String) {
        when (val parsed = BodyWeightFormatters.parseWeightKgInput(rawWeightInput)) {
            is BodyWeightInputResult.Invalid -> {
                _uiState.update { it.copy(feedbackMessage = parsed.errorMessage) }
            }
            is BodyWeightInputResult.Valid -> {
                val formatted = BodyWeightFormatters.formatWeightKg(parsed.valueKg)
                val dateLabel = DebugDateFormatter.formatShort(dateOverrideStore.effectiveDate())
                runDataAction(
                    successMessage = "Pesagem simulada ($formatted) lançada em $dateLabel."
                ) {
                    weightSimulator.insertQuickWeight(parsed.valueKg)
                }
            }
        }
    }

    fun loadEightDayWeightScenario() {
        val anchorLabel = DebugDateFormatter.formatShort(dateOverrideStore.effectiveDate())
        runDataAction(
            successMessage = "Cenário de peso (8 dias) carregado com Dia 7 = $anchorLabel."
        ) {
            weightSimulator.loadEightDayScenario()
        }
    }

    fun clearSimulatedWeights() {
        runDataAction(successMessage = "Pesagens simuladas removidas; registros manuais preservados.") {
            weightSimulator.clearSimulatedWeights()
        }
    }

    fun insertQuickWaist(rawWaistInput: String) {
        when (val parsed = BodyWeightFormatters.parseWaistCmInput(rawWaistInput)) {
            is BodyWeightInputResult.Invalid -> {
                _uiState.update { it.copy(feedbackMessage = parsed.errorMessage) }
            }
            is BodyWeightInputResult.Valid -> {
                val formatted = BodyWeightFormatters.formatWaistCm(parsed.valueKg)
                val dateLabel = DebugDateFormatter.formatShort(dateOverrideStore.effectiveDate())
                runDataAction(
                    successMessage = "Medida de cintura simulada ($formatted) lançada em $dateLabel."
                ) {
                    waistSimulator.insertQuickWaist(parsed.valueKg)
                }
            }
        }
    }

    fun loadEightDayWaistScenario() {
        val anchorLabel = DebugDateFormatter.formatShort(dateOverrideStore.effectiveDate())
        runDataAction(
            successMessage = "Cenário de cintura (8 dias) carregado com Dia 7 = $anchorLabel."
        ) {
            waistSimulator.loadEightDayScenario()
        }
    }

    fun clearSimulatedWaistMeasurements() {
        runDataAction(successMessage = "Medidas de cintura simuladas removidas; registros manuais preservados.") {
            waistSimulator.clearSimulatedWaistMeasurements()
        }
    }

    fun setCloudBackupMode(mode: DebugCloudBackupMode) {
        cloudOverrideStore?.setMode(mode)
        refreshDiagnostics()
        _uiState.update { it.copy(feedbackMessage = "Modo R2 Debug: ${mode.badgeLabel}.") }
    }

    fun applyMockCloudCredentials() {
        val store = r2CredentialsStore ?: return
        runDataAction(successMessage = "Credenciais mock R2 aplicadas (${MOCK_BUCKET_NAME}).") {
            withContext(ioDispatcher) {
                store.saveConfig(
                    R2Config(
                        accountId = MOCK_ACCOUNT_ID,
                        bucketName = MOCK_BUCKET_NAME,
                        accessKeyId = MOCK_ACCESS_KEY,
                        secretAccessKey = MOCK_SECRET_KEY,
                        keyPrefix = "gymslut-debug/"
                    )
                )
            }
            if (cloudOverrideStore?.mode?.value == DebugCloudBackupMode.REAL) {
                cloudOverrideStore.setMode(DebugCloudBackupMode.MOCK_SUCCESS)
            }
        }
    }

    fun runCloudBackupDirect() {
        val manager = cloudBackupManager ?: return
        runDataActionWithDynamicMessage {
            val uploaded = manager.uploadBackupNow()
            "Backup R2 concluído: ${uploaded.key.substringAfterLast('/')}."
        }
    }

    fun enqueueCloudBackupWorker() {
        val scheduler = cloudBackupScheduler ?: return
        runDataActionWithDynamicMessage {
            val enqueued = scheduler.schedulePostWorkoutBackup()
            if (enqueued) {
                "Worker de backup na nuvem enfileirado (WorkManager)."
            } else {
                "Backup automático desativado ou credenciais R2 ausentes; worker não enfileirado."
            }
        }
    }

    fun clearFakeCloudBucket() {
        val client = debugCloudClient ?: return
        runDataAction(successMessage = "Bucket simulado R2 limpo.") {
            client.clearFakeBucket()
        }
    }

    fun buildClipboardReport(): String = _uiState.value.diagnostics.formatAsClipboardReport()

    fun reportCopiedToClipboard() {
        _uiState.update { it.copy(feedbackMessage = "Resumo de diagnóstico copiado.") }
    }

    fun buildSampleValidMealPlanJson(): String = """
        {
          "schemaVersion": 1,
          "plan": {
            "name": "Plano Hipertrofia Exemplo",
            "notes": "Gerado via DebugTools usando alimentos base + 1 alimento novo.",
            "meals": [
              {
                "mealType": "BREAKFAST",
                "label": "Café da manhã",
                "options": [
                  {
                    "name": "Tapioca com ovos e banana",
                    "occurrencesPerWeek": 7,
                    "prepTimeMinutes": 10,
                    "practicalityLevel": "QUICK",
                    "items": [
                      { "foodKey": "tapioca", "foodName": "Tapioca", "quantity": 60, "unit": "GRAM", "prepState": "RAW" },
                      { "foodKey": "ovo", "foodName": "Ovo", "quantity": 3, "unit": "UNIT", "prepState": "PREPARED" },
                      { "foodKey": "banana", "foodName": "Banana", "quantity": 1, "unit": "UNIT", "prepState": "RAW" }
                    ]
                  }
                ]
              },
              {
                "mealType": "LUNCH",
                "label": "Almoço",
                "options": [
                  {
                    "name": "Frango com arroz",
                    "occurrencesPerWeek": 7,
                    "prepTimeMinutes": 20,
                    "practicalityLevel": "MODERATE",
                    "items": [
                      { "foodKey": "frango", "foodName": "Frango", "quantity": 150, "unit": "GRAM", "prepState": "PREPARED" },
                      { "foodKey": "arroz", "foodName": "Arroz", "quantity": 180, "unit": "GRAM", "prepState": "PREPARED" }
                    ]
                  }
                ]
              },
              {
                "mealType": "SNACK",
                "label": "Lanche pós-treino",
                "options": [
                  {
                    "name": "Shake proteico",
                    "occurrencesPerWeek": 5,
                    "prepTimeMinutes": 3,
                    "practicalityLevel": "QUICK",
                    "items": [
                      { "foodName": "Whey Protein Isolado", "quantity": 30, "unit": "GRAM", "prepState": "RAW" },
                      { "foodKey": "banana", "foodName": "Banana", "quantity": 1, "unit": "UNIT", "prepState": "RAW" }
                    ]
                  }
                ]
              }
            ]
          },
          "foods": [
            {
              "stableKey": "whey_protein_isolado",
              "name": "Whey Protein Isolado",
              "category": "PROTEIN",
              "referenceQuantity": 30,
              "referenceUnit": "GRAM",
              "referencePrepState": "RAW",
              "kcal": 116,
              "proteinGrams": 27,
              "carbsGrams": 1.2,
              "fatGrams": 0.3
            }
          ]
        }
    """.trimIndent()

    fun buildSampleInvalidMealPlanJson(): String = """
        {
          "schemaVersion": 99,
          "plan": {
            "name": "Plano Inválido Exemplo",
            "meals": [
              {
                "mealType": "LUNCH",
                "label": "Almoço",
                "options": [
                  {
                    "name": "Refeição incompatível",
                    "occurrencesPerWeek": 7,
                    "items": [
                      { "foodName": "Alimento Inexistente", "quantity": 100, "unit": "GRAM", "prepState": "RAW" }
                    ]
                  }
                ]
              }
            ]
          }
        }
    """.trimIndent()

    fun reportSampleMealPlanJsonCopied(valid: Boolean) {
        val label = if (valid) "JSON válido de plano alimentar" else "JSON inválido de plano alimentar"
        _uiState.update { it.copy(feedbackMessage = "$label copiado para a área de transferência.") }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    fun clearProgressionCooldowns() {
        viewModelScope.launch {
            preferencesRepository.clearAllProgressionCooldowns()
            refreshDiagnostics()
            _uiState.update { it.copy(feedbackMessage = "Cooldowns de progressão limpos") }
        }
    }

    private fun runDataAction(successMessage: String, block: suspend () -> Unit) {
        runDataActionWithDynamicMessage {
            block()
            successMessage
        }
    }

    private fun runDataActionWithDynamicMessage(block: suspend () -> String) {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                val message = block()
                val snapshot = diagnosticsRepository.loadSnapshot()
                _uiState.update {
                    it.copy(
                        diagnostics = snapshot,
                        isBusy = false,
                        feedbackMessage = message
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val snapshot = runCatching { diagnosticsRepository.loadSnapshot() }.getOrNull()
                _uiState.update {
                    it.copy(
                        diagnostics = snapshot ?: it.diagnostics,
                        isBusy = false,
                        feedbackMessage = "Erro ao executar ação de debug: ${e.message ?: "erro"}"
                    )
                }
            }
        }
    }

    companion object {
        internal const val TEST_EXERCISE_NAME = "Teste Debug"
        internal const val TEST_TIMER_SECONDS = 5
        internal const val MOCK_ACCOUNT_ID = "debugmockaccount"
        internal const val MOCK_BUCKET_NAME = "gymslut-debug-mock"
        internal const val MOCK_ACCESS_KEY = "DEBUG_MOCK_ACCESS_KEY"
        internal const val MOCK_SECRET_KEY = "DEBUG_MOCK_SECRET_KEY"
    }
}
