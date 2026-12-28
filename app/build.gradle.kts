plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.alimuzaffar.sample.dotsprogressindicator"
    compileSdk = property("compileSdk").toString().toInt()

    defaultConfig {
        applicationId = "com.alimuzaffar.sample.dotsprogressindicator"
        minSdk = property("minSdk").toString().toInt()
        targetSdk = 36
        versionCode = 2
        versionName = property("VERSION_NAME").toString()
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    testOptions.unitTests.isIncludeAndroidResources = true
}

dependencies {
    implementation(project(":dotsprogressindicator"))
    implementation(project(":dotsprogressindicator-compose"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.compose.foundation)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
}
