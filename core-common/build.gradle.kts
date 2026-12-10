import dev.gradienttim.buildmeta.helpers.registerEnvironmentMeta
import dev.gradienttim.buildmeta.helpers.registerGitMeta
import dev.gradienttim.buildmeta.helpers.registerProjectMeta

plugins {
    id("gradeway-base")
    id("gradeway-dokka")
    id("gradeway-publish")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("dev.gradienttim.buildmeta") version "0.1.1"
}

dependencies {
    api(project(":core-api"))

    api(libs.koin.core)
    api(libs.arrow.core)
    api(libs.mojang.brigadier)
    api(libs.akuleshov7.ktoml.core)

    api(libs.bundles.exposed)
    api(libs.bundles.adventure)

    implementation(libs.cdimascio.dotenv)
    implementation(libs.apache.commons.compress)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.serialization.protobuf)
    implementation(libs.bundles.exposed.migration)
    implementation(libs.hikaricp)

    testImplementation(kotlin("test"))
    testImplementation("com.h2database:h2:2.5.252")
    testImplementation("org.xerial:sqlite-jdbc:3.55.0.0")
}

buildMeta {
    fallbackPackageName = "dev.gradienttim.gradeway"

    registerGitMeta()
    registerProjectMeta(
        useRootProjectFallback = true,
    )
    registerEnvironmentMeta(
        includeTimestamp = true,
    )
}

testing {
    suites {
        register<JvmTestSuite>("databaseTest") {
            dependencies {
                implementation(project())
                implementation(sourceSets.test.get().output)
                implementation(libs.postgresql.jdbc)
                implementation(libs.mysql.jdbc)
                implementation(libs.mariadb.jdbc)
                implementation(libs.sqlserver.jdbc)
                implementation(libs.oracle.jdbc)
                implementation(libs.testcontainers.postgresql)
                implementation(libs.testcontainers.mysql)
                implementation(libs.testcontainers.mariadb)
                implementation(libs.testcontainers.mssqlserver)
                implementation(libs.testcontainers.oracle.free)
            }

            targets.all {
                testTask.configure {
                    description = "Runs the service contract tests against real databases in Docker."
                    shouldRunAfter(tasks.test)
                }
            }
        }
    }
}

configurations.named("databaseTestImplementation") {
    extendsFrom(configurations.testImplementation.get())
}

tasks {
    test {
        useJUnitPlatform()

        testLogging {
            showStandardStreams = true
        }
    }
}
