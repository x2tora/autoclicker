import com.android.build.api.dsl.LibraryExtension

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.roborazzi) apply false
}

subprojects {
    plugins.withId("com.android.library") {
        apply(plugin = "org.jetbrains.kotlin.plugin.compose")

        extensions.configure<LibraryExtension> {
            compileSdk = 37
            buildToolsVersion = "37.0.0"

            defaultConfig {
                minSdk = 26
            }
            compileOptions {
                sourceCompatibility = JavaVersion.VERSION_21
                targetCompatibility = JavaVersion.VERSION_21
            }
            buildFeatures {
                compose = true
            }
        }

        dependencies {
            add("api", platform(libs.androidx.compose.bom))
            add("api", libs.androidx.compose.runtime)
            add("api", libs.androidx.compose.ui)
            add("api", libs.androidx.compose.ui.graphics)
            add("api", libs.androidx.compose.foundation)
            add("api", libs.androidx.compose.animation)
        }
    }
}
