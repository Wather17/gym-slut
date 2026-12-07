package com.gymslut.app.debugtools

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.gymslut.app.core.media.CatalogMediaStorage
import com.gymslut.app.core.media.MediaKind
import com.gymslut.app.data.local.dao.EquipmentDao
import com.gymslut.app.data.local.dao.ExerciseDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class DebugMediaSimulationResult(
    val equipmentPhotosGenerated: Int,
    val exercisePhotosGenerated: Int,
    val brokenPathExercises: Int
)

/**
 * Simulador 100% offline de fotos sintéticas e links de execução do YouTube para testes Debug.
 */
@Singleton
class DebugMediaSimulator @Inject constructor(
    private val equipmentDao: EquipmentDao,
    private val exerciseDao: ExerciseDao,
    private val mediaStorage: CatalogMediaStorage
) {

    suspend fun generateMockCatalogPhotos(): DebugMediaSimulationResult = withContext(Dispatchers.Default) {
        val allEquipment = equipmentDao.getAll()
        val allExercises = exerciseDao.getAll()

        val exercisesByEquipment = allExercises.groupBy { it.equipmentId }
        val selectedEquipment = allEquipment
            .sortedByDescending { (exercisesByEquipment[it.id]?.size ?: 0) >= 2 }
            .take(3)

        var eqCount = 0
        val updatedEqIds = mutableSetOf<Long>()
        for (eq in selectedEquipment) {
            val bitmap = createSyntheticNeonBitmap(title = eq.name, subtitle = eq.category.labelPtBr)
            val newPath = try {
                mediaStorage.saveBitmap(MediaKind.EQUIPMENT, bitmap)
            } finally {
                bitmap.recycle()
            }
            if (eq.customImagePath != null && eq.customImagePath != newPath) {
                mediaStorage.deleteImage(eq.customImagePath)
            }
            equipmentDao.update(eq.copy(customImagePath = newPath))
            updatedEqIds.add(eq.id)
            eqCount++
        }

        // Seleciona até 3 exercícios: ao menos 1 vinculado a aparelho com foto (para testar alternância)
        // e deixando outros vinculados a aparelhos com foto sem foto própria (para testar herança).
        val exWithPhotoEq = allExercises.firstOrNull { it.equipmentId in updatedEqIds }
        val otherExercises = allExercises.filter { ex ->
            ex.id != exWithPhotoEq?.id && ex.equipmentId !in updatedEqIds
        }
        val selectedExercises = listOfNotNull(exWithPhotoEq) + otherExercises.take(if (exWithPhotoEq != null) 2 else 3)

        var exCount = 0
        val updatedExIds = mutableSetOf<Long>()
        for (ex in selectedExercises) {
            val bitmap = createSyntheticNeonBitmap(title = ex.name, subtitle = ex.primaryMuscle.labelPtBr)
            val newPath = try {
                mediaStorage.saveBitmap(MediaKind.EXERCISES, bitmap)
            } finally {
                bitmap.recycle()
            }
            if (ex.customImagePath != null && ex.customImagePath != newPath) {
                mediaStorage.deleteImage(ex.customImagePath)
            }
            exerciseDao.update(ex.copy(customImagePath = newPath))
            updatedExIds.add(ex.id)
            exCount++
        }

        // 1 exercício com caminho ausente no disco para validar resiliência e fallback silencioso.
        var brokenCount = 0
        val brokenCandidate = allExercises.firstOrNull { it.id !in updatedExIds && it.equipmentId !in updatedEqIds }
            ?: allExercises.firstOrNull { it.id !in updatedExIds }
        if (brokenCandidate != null) {
            if (brokenCandidate.customImagePath != null) {
                mediaStorage.deleteImage(brokenCandidate.customImagePath)
            }
            exerciseDao.update(brokenCandidate.copy(customImagePath = MISSING_DEBUG_IMAGE_PATH))
            brokenCount = 1
        }

        return@withContext DebugMediaSimulationResult(
            equipmentPhotosGenerated = eqCount,
            exercisePhotosGenerated = exCount,
            brokenPathExercises = brokenCount
        )
    }

    suspend fun applyTestYouTubeLinks(): Int {
        val allExercises = exerciseDao.getAll()
        if (allExercises.isEmpty()) return 0

        val sampleUrls = listOf(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            "https://youtu.be/dQw4w9WgXcQ",
            "https://www.youtube.com/shorts/aqz-KE-bpKQ",
            "https://youtu.be/aqz-KE-bpKQ"
        )
        var updated = 0
        allExercises.take(sampleUrls.size).forEachIndexed { index, exercise ->
            exerciseDao.update(exercise.copy(youtubeUrl = sampleUrls[index]))
            updated++
        }
        return updated
    }

    suspend fun clearLocalMediaOnly(): Int {
        mediaStorage.clearAllCustomMedia()
        var clearedRecords = 0
        equipmentDao.getAll().forEach { eq ->
            if (eq.customImagePath != null) {
                equipmentDao.update(eq.copy(customImagePath = null))
                clearedRecords++
            }
        }
        exerciseDao.getAll().forEach { ex ->
            if (ex.customImagePath != null) {
                exerciseDao.update(ex.copy(customImagePath = null))
                clearedRecords++
            }
        }
        return clearedRecords
    }

    private fun createSyntheticNeonBitmap(title: String, subtitle: String): Bitmap {
        val width = 512
        val height = 384
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Fundo dark Industrial Neon
        canvas.drawColor(Color.parseColor("#121212"))

        val pinkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF0A78")
        }
        canvas.drawRect(0f, 0f, width.toFloat(), 24f, pinkPaint)

        val purplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8A3FFC")
        }
        canvas.drawRect(0f, (height - 18).toFloat(), width.toFloat(), height.toFloat(), purplePaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 34f
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B8B8C7")
            textSize = 24f
        }

        canvas.drawText(title.take(26), 28f, 180f, titlePaint)
        canvas.drawText("DEBUG • $subtitle", 28f, 224f, subtitlePaint)
        return bitmap
    }

    companion object {
        const val MISSING_DEBUG_IMAGE_PATH = "exercises/missing_debug_sample.jpg"
    }
}
