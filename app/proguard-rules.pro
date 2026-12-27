# Preserva nomes de arquivo e números de linha para stack traces legíveis
-keepattributes SourceFile,LineNumberTable

# Modelos e serializers gerados pelo kotlinx.serialization (backup/restauração JSON)
-keepattributes *Annotation*,InnerClasses
-dontnote kotlinx.serialization.SerializationKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.gymslut.app.data.model.**$$serializer { *; }
-keepclassmembers class com.gymslut.app.data.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.gymslut.app.data.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class **
-keepclasseswithmembers class <1>$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}

# Enums persistidos no Room / DataStore e serializados no backup
-keepclassmembers enum com.gymslut.app.data.local.entity.EquipmentCategory {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers enum com.gymslut.app.data.local.entity.MuscleGroup {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers enum com.gymslut.app.core.preferences.ThemeMode {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers enum com.gymslut.app.core.telemetry.UsageEventType {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers enum com.gymslut.app.data.local.entity.ExerciseTrackingType {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers enum com.gymslut.app.core.cloud.CloudSyncStatus {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers enum com.gymslut.app.feature.bodyweight.BodyMeasurementTab {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers enum com.gymslut.app.core.academy.fsrs.AcademyRating {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers enum com.gymslut.app.core.academy.fsrs.AcademyCardState {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers enum com.gymslut.app.data.local.entity.AcademyCardSourceType {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers enum com.gymslut.app.data.local.entity.AcademyCardCategory {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers enum com.gymslut.app.data.local.entity.AcademyCardStatus {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers enum com.gymslut.app.core.notification.ReminderRecurrence {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers enum com.gymslut.app.data.local.entity.BiologicalSex {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers enum com.gymslut.app.data.local.entity.ActivityLevel {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers enum com.gymslut.app.data.local.entity.NutritionGoal {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers enum com.gymslut.app.data.local.entity.FoodUnit {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers enum com.gymslut.app.data.local.entity.FoodPrepState {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers enum com.gymslut.app.data.local.entity.FoodCategory {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers enum com.gymslut.app.data.local.entity.MealType {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers enum com.gymslut.app.data.local.entity.MealPracticality {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers enum com.gymslut.app.data.local.entity.MealCheckInStatus {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers enum com.gymslut.app.data.local.entity.ShoppingPriority {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers enum com.gymslut.app.core.gamification.GamificationDomain {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers enum com.gymslut.app.core.gamification.GamificationAchievementId {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers enum com.gymslut.app.core.gamification.GamificationRankTier {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers enum com.gymslut.app.core.gamification.GamificationAchievementCategory {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers enum com.gymslut.app.data.local.entity.HydrationEntrySource {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers enum com.gymslut.app.data.local.entity.SessionSetType {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers enum com.gymslut.app.data.local.entity.SessionReadiness {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

