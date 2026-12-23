# Keep Android entry points, ViewModel, Room, Gson, and Haze classes safely under R8
-keep class com.qingke.timetable.QingKeApplication { *; }
-keep class com.qingke.timetable.MainActivity { *; }
-keep class com.qingke.timetable.ui.TimetableViewModel { *; }
-keep class com.qingke.timetable.importer.** { *; }
-keep class com.qingke.timetable.data.** { *; }
-keep class com.qingke.timetable.domain.** { *; }
-keep class com.qingke.timetable.notification.** { *; }
-keep class com.qingke.timetable.widget.** { *; }
-keep class dev.chrisbanes.haze.** { *; }

-keepclassmembers class * {
    @androidx.room.* <methods>;
}
-keepattributes Signature, InnerClasses, EnclosingMethod
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations

# Gson & OkHttp safety rules
-keep class com.google.gson.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
