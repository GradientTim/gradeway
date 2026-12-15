plugins {
    `kotlin-dsl`
}

dependencies {
    implementation(libs.gradle.plugin.shadow)
    implementation(libs.gradle.plugin.detekt)
    implementation(libs.gradle.plugin.spotless)

    implementation(libs.gradle.plugin.google.ksp)
    implementation(libs.gradle.plugin.vanniktech.publish)

    implementation(libs.gradle.plugin.modrinth.minotaur)
    implementation(libs.gradle.plugin.papermc.hangar.publish)

    implementation(libs.gradle.plugin.jetbrains.dokka)
    implementation(libs.gradle.plugin.jetbrains.kotlin)
    implementation(libs.gradle.plugin.jetbrains.kotlin.serialization)

    // Fix Jackson compatibility for plugin-yml
    implementation("com.fasterxml.jackson.core:jackson-databind:2.23.0")
    implementation("com.fasterxml.jackson.dataformat:jackson-dataformat-yaml:2.23.0")
}
