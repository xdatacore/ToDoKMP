// Kotlin 2.4 class files require D8/R8 9.1.29 or later.
buildscript {
    repositories {
        maven("https://storage.googleapis.com/r8-releases/raw") {
            content { includeModule("com.android.tools", "r8") }
        }
        google()
        mavenCentral()
    }
    dependencies { classpath("com.android.tools:r8:9.1.29") }
}

plugins {
    // this is necessary to avoid the plugins to be loaded multiple times
    // in each subproject's classloader
    alias(libs.plugins.androidApplication) apply false

    alias(libs.plugins.jetbrainsCompose) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.compiler) apply false
    alias(libs.plugins.serialization) apply false
}