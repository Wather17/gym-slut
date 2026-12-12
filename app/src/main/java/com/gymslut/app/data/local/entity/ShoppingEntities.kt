package com.gymslut.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "food_shopping_preferences",
    foreignKeys = [
        ForeignKey(
            entity = FoodItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["foodItemId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class FoodShoppingPreferenceEntity(
    @PrimaryKey
    val foodItemId: Long,
    val priority: ShoppingPriority
)

@Entity(
    tableName = "shopping_manual_items",
    foreignKeys = [
        ForeignKey(
            entity = FoodItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["foodItemId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["foodItemId"])]
)
data class ShoppingManualItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val foodItemId: Long,
    val quantity: Double? = null,
    val unit: FoodUnit? = null,
    val prepState: FoodPrepState? = null,
    val checked: Boolean = false
)

@Entity(tableName = "shopping_checked_states")
data class ShoppingCheckedStateEntity(
    @PrimaryKey
    val entryKey: String,
    val checked: Boolean
)
