# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# ========== 크래시 분석용: 소스/라인 번호 보존 ==========
-keepattributes SourceFile,LineNumberTable

# ========== Kotlin Serialization ==========
-keepattributes *Annotation*, InnerClasses
-dontwarn kotlinx.serialization.**
-keep,includedescriptorclasses class com.googsu.fpt.data.FtpServer { *; }

# ========== Apache Commons Net (FTP) ==========
-keep class org.apache.commons.net.** { *; }
-dontwarn org.apache.commons.net.**

# ========== DataStore ==========
-keep class androidx.datastore.** { *; }

# ========== Compose (리플렉션 사용 시) ==========
-keep class androidx.compose.** { *; }
-dontwarn androidx.compose.**

# ========== 일반 안드로이드 권장 규칙 ==========
-keep class * extends android.app.Activity
-keep class * extends android.app.Application
-keep class * implements android.os.Parcelable {
  public static final android.os.Parcelable$Creator *;
}
