package com.gymslut.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "meal_plans")
data class MealPlanEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val isActive: Boolean = false,
    val notes: String = "",
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val targetKcal: Double? = null,
    val targetProteinGrams: Double? = null,
    val targetCarbsGrams: Double? = null,
    val targetFatGrams: Double? = null
)

@Entity(
    tableName = "meal_slots",
    foreignKeys = [
        ForeignKey(
            entity = MealPlanEntity::class,
            parentColumns = ["id"],
            childColumns = ["mealPlanId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["mealPlanId"])]
)
data class MealSlotEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val mealPlanId: Long,
    val mealType: MealType,
    val label: String,
    val orderIndex: Int
)

@Entity(
    tableName = "meal_options",
    foreignKeys = [
        ForeignKey(
            entity = MealSlotEntity::class,
            parentColumns = ["id"],
            childColumns = ["mealSlotId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["mealSlotId"])]
)
data class MealOptionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val mealSlotId: Long,
    val name: String,
    val orderIndex: Int,
    val occurrencesPerWeek: Int = 0,
    val prepTimeMinutes: Int? = null,
    val practicalityLevel: MealPracticality? = null,
    val yieldServings: Double? = null,
    val notes: String = ""
)

@Entity(
    tableName = "meal_option_items",
    foreignKeys = [
        ForeignKey(
            entity = MealOptionEntity::class,
            parentColumns = ["id"],
            childColumns = ["mealOptionId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = FoodItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["foodItemId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["mealOptionId"]),
        Index(value = ["foodItemId"])
    ]
)
data class MealOptionItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val mealOptionId: Long,
    val foodItemId: Long,
    val orderIndex: Int,
    val quantity: Double,
    val unit: FoodUnit,
    val prepState: FoodPrepState
)

@Entity(
    tableName = "meal_day_schedules",
    foreignKeys = [
        ForeignKey(entity = MealPlanEntity::class, parentColumns = ["id"], childColumns = ["mealPlanId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = MealSlotEntity::class, parentColumns = ["id"], childColumns = ["mealSlotId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = MealOptionEntity::class, parentColumns = ["id"], childColumns = ["mealOptionId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [
        Index(value = ["mealSlotId", "dayOfWeek"], unique = true),
        Index(value = ["mealPlanId"]),
        Index(value = ["mealSlotId"]),
        Index(value = ["mealOptionId"])
    ]
)
data class MealDayScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val mealPlanId: Long,
    val mealSlotId: Long,
    val dayOfWeek: Int,
    val mealOptionId: Long?
) {
    init {
        require(dayOfWeek in 1..7)
    }
}
