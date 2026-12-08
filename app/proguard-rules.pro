# Preserve stack trace attributes for crash diagnostics
-keepattributes SourceFile,LineNumberTable
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Firestore DTOs mapped via runtime reflection (DocumentSnapshot.toObject)
-keep class com.moviclub.app.core.data.remote.dto.** { *; }

# Kotlinx Serialization models, enums, and Navigation @Serializable routes
-keepclassmembers class kotlinx.serialization.json.** { *; }
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-dontwarn kotlinx.serialization.**
-keep @kotlinx.serialization.Serializable class com.moviclub.app.** { *; }
-keepclassmembers class com.moviclub.app.**$$serializer { *; }
-keep class com.moviclub.app.core.domain.model.** { *; }
-keep class com.moviclub.app.features.**Route** { *; }
-keep class com.moviclub.app.navigation.** { *; }

# WorkManager + HiltWorker reflection
-keep class * extends androidx.work.CoroutineWorker {
    public <init>(...);
}
-keep class * extends androidx.work.ListenableWorker {
    public <init>(...);
}

# OSMDroid map overlays and tile providers
-keep class org.osmdroid.** { *; }
-dontwarn org.osmdroid.**
