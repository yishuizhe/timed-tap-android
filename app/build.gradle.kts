plugins { id("com.android.application") }

val notifyEndpoint = providers.gradleProperty("TIMEDTAP_NOTIFY_ENDPOINT")
    .orElse(providers.environmentVariable("TIMEDTAP_NOTIFY_ENDPOINT")).orElse("").get()
val notifyToken = providers.gradleProperty("TIMEDTAP_NOTIFY_TOKEN")
    .orElse(providers.environmentVariable("TIMEDTAP_NOTIFY_TOKEN")).orElse("").get()
fun buildConfigString(value: String) = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

android {
    namespace = "com.yishuizhe.timedtap"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.yishuizhe.timedtap"
        minSdk = 26
        targetSdk = 34
        versionCode = 6
        versionName = "1.3.0"
        buildConfigField("String", "TIMEDTAP_NOTIFY_ENDPOINT", buildConfigString(notifyEndpoint))
        buildConfigField("String", "TIMEDTAP_NOTIFY_TOKEN", buildConfigString(notifyToken))
    }

    buildFeatures { buildConfig = true }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
}
