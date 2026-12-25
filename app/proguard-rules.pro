# OmniLauncher Pro Release Rules (R8 / ProGuard)
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod

# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.omnilauncher.app.**$$serializer { *; }
-keepclassmembers class com.omnilauncher.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.omnilauncher.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Room Database Entities & DAOs
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# Hilt / Dagger
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }
-keep class * extends androidx.lifecycle.ViewModel { *; }

# OmniLauncher Theme Engine, Preferences, AI, Widgets & Room Entities (R8 full-mode safety)
-keep class com.omnilauncher.app.themeengine.** { *; }
-keep class com.omnilauncher.app.data.local.entity.** { *; }
-keep class com.omnilauncher.app.data.prefs.** { *; }
-keep class com.omnilauncher.app.core.backup.** { *; }
-keep class com.omnilauncher.app.core.ai.** { *; }
-keep class com.omnilauncher.app.core.update.** { *; }
-keep class com.omnilauncher.app.ui.widgets.** { *; }

# Haze & Compose Reorderable
-dontwarn dev.chrisbanes.haze.**
-dontwarn sh.calvin.reorderable.**
