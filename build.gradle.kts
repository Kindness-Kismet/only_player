import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask
import org.gradle.api.tasks.testing.logging.TestLogEvent
import org.gradle.api.tasks.testing.logging.TestExceptionFormat

plugins {
    alias(libs.plugins.versionCatalogUpdate)
    alias(libs.plugins.aboutLibraries) apply false
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidLibrary) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.kotlinJvm) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.ktlint) apply false
}

fun String.toAbiList(): List<String> = split(',').map(String::trim).filter(String::isNotEmpty).distinct()

val supportedAndroidAbis = providers.gradleProperty("onlyplayer.supportedAbis").get().toAbiList()
val androidAbis by extra(providers.gradleProperty("abiFilter").orNull.orEmpty().toAbiList().ifEmpty { supportedAndroidAbis })
val unsupportedAbis = androidAbis - supportedAndroidAbis.toSet()
require(unsupportedAbis.isEmpty()) { "Unsupported Android ABIs: ${unsupportedAbis.joinToString()}" }

versionCatalogUpdate {
    keep {
        versions.addAll(
            "android-cmake",
            "android-compileSdk",
            "android-compileSdkMinor",
            "android-jvm",
            "android-minSdk",
            "android-ndk",
            "android-targetSdk",
        )
    }
}

subprojects {
    apply(plugin = rootProject.libs.plugins.ktlint.get().pluginId)
    apply(plugin = rootProject.libs.plugins.aboutLibraries.get().pluginId)

    tasks.withType<KotlinCompilationTask<*>>().configureEach {
        compilerOptions {
            freeCompilerArgs.add("-Xannotation-default-target=param-property")
        }
    }

    configure<org.jlleitschuh.gradle.ktlint.KtlintExtension> {
        android.set(true)
        outputColorName.set("RED")
        ignoreFailures.set(false)
    }

    configure<com.mikepenz.aboutlibraries.plugin.AboutLibrariesExtension> {
        export {
            excludeFields.addAll("generated")
        }
    }
}

allprojects {
    tasks.withType<Test>().configureEach {
        testLogging {
            events = setOf(
                TestLogEvent.PASSED,
                TestLogEvent.FAILED,
                TestLogEvent.SKIPPED,
                TestLogEvent.STANDARD_OUT,
                TestLogEvent.STANDARD_ERROR
            )

            exceptionFormat = TestExceptionFormat.FULL
            showExceptions = true
            showCauses = true
            showStackTraces = true
        }
        ignoreFailures = false
    }
}
