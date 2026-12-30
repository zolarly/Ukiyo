import java.net.URI

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "io.github.zolarly.ukiyo"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "io.github.zolarly.ukiyo"
        minSdk = 29
        targetSdk = 37
        val version = providers.gradleProperty("ukiyo.version").getOrElse("1.1.0")
        require(version.matches(Regex("""[1-9][0-9]{0,4}(\.(0|[1-9][0-9]?)){2}"""))) {
            "ukiyo.version 应为 1.1.0 这样的版本号，次版本号和修订号不能超过 99"
        }
        val (major, minor, patch) = version.split('.').map(String::toInt)
        versionCode = major * 10000 + minor * 100 + patch
        versionName = version

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        val server = providers.gradleProperty("ukiyo.publicOrigin").get().trimEnd('/')
        val origin = URI(server)
        require(origin.scheme == "https" && origin.host != null && origin.userInfo == null &&
            origin.path.isEmpty() && origin.query == null && origin.fragment == null) {
            "ukiyo.publicOrigin 应为 HTTPS 站点地址，例如 https://zolarly.site"
        }
        buildConfigField("String", "DEFAULT_SERVER", "\"$server\"")
        manifestPlaceholders["ukiyoHost"] = origin.host
    }

    buildTypes {
        release {
            optimization {
                enable = true
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.okhttp)
    implementation(libs.okhttp.coroutines)
    testImplementation(libs.junit)
    testImplementation(libs.org.json)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
