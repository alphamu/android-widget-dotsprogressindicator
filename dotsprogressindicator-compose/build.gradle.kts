plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.maven.publish)
}

description = "An indeterminate progress indicator of bouncing dots, for Jetpack Compose."

android {
    namespace = "com.alimuzaffar.lib.widgets.dotsprogressindicator.compose"
}

dependencies {
    // api: its types show up in the signature of DotsProgressIndicator.
    api(libs.compose.ui)

    testImplementation(project(":dotsprogressindicator"))
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}
