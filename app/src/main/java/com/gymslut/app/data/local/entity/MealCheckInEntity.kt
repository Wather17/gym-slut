package com.gymslut.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class MealCheckInStatus(val labelPtBr: String) {
    FOLLOWED_PLAN("Segui"),
    SWAPPED_OPTION("Troquei"),
    OFF_PLAN("Fora")
}

@Entity(
    tableName = "meal_check_ins",
    foreignKeys = [
        ForeignKey(
            entity = MealPlanEntity::class,
            parentColumns = ["id"],
            childColumns = ["mealPlanId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = MealSlotEntity::class,
            parentColumns = ["id"],
            childColumns = ["mealSlotId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = MealOptionEntity::class,
            parentColumns = ["id"],
            childColumns = ["followedOptionId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["dateEpochDay", "mealSlotId"], unique = true),
        Index(value = ["mealPlanId"]),
        Index(value = ["mealSlotId"]),
        Index(value = ["followedOptionId"])
    ]
)
data class MealCheckInEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val dateEpochDay: Long,
    val mealPlanId: Long,
    val mealSlotId: Long,
    val status: MealCheckInStatus,
    val followedOptionId: Long?,
    val updatedAtEpochMs: Long
)
