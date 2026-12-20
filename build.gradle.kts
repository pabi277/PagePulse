// Root build file — plugins declared here, applied in :app.
// Versions live in gradle/libs.versions.toml (one file to upgrade).
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
    alias(libs.plugins.detekt) apply false
