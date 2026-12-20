import dev.detekt.gradle.Detekt

plugins {
  id("dev.detekt")
  id("org.jetbrains.kotlin.jvm")
}

kotlin {
  jvmToolchain(25)
}

detekt {
  config.setFrom(rootProject.file(".data/configs/detekt.yml"))
  source.setFrom(files(projectDir))

  buildUponDefaultConfig.set(true)
}

tasks {
  withType<Detekt> {
    exclude("**/Build*.kt")
  }
}
