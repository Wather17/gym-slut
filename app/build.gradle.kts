plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.kover)
    alias(libs.plugins.roborazzi)
}

val releaseVersionName: String =
    (project.findProperty("versionName") as String?)?.takeIf { it.isNotBlank() } ?: "1.0.0-dev"
val rawVersionCodeProp: String? =
    (project.findProperty("versionCode") as String?)?.takeIf { it.isNotBlank() }
val releaseVersionCode: Int = if (rawVersionCodeProp == null) {
    1
} else {
    rawVersionCodeProp.toIntOrNull()?.takeIf { it > 0 }
        ?: throw GradleException("Propriedade -PversionCode inválida: '$rawVersionCodeProp' (esperado inteiro > 0).")
}

fun readSigningValue(envName: String, propName: String): String? =
    System.getenv(envName)?.takeIf { it.isNotBlank() }
        ?: (project.findProperty(propName) as String?)?.takeIf { it.isNotBlank() }

val releaseKeystorePath = readSigningValue("RELEASE_KEYSTORE_PATH", "releaseKeystorePath")
val releaseKeystorePassword = readSigningValue("RELEASE_KEYSTORE_PASSWORD", "releaseKeystorePassword")
val releaseKeyAlias = readSigningValue("RELEASE_KEY_ALIAS", "releaseKeyAlias")
val releaseKeyPassword = readSigningValue("RELEASE_KEY_PASSWORD", "releaseKeyPassword")
val releaseSigningValues = listOf(
    releaseKeystorePath,
    releaseKeystorePassword,
    releaseKeyAlias,
    releaseKeyPassword
)
if (releaseSigningValues.any { it != null } && releaseSigningValues.any { it == null }) {
    throw GradleException(
        "Configuração parcial de assinatura release detectada. Informe todos os 4 parâmetros " +
            "(RELEASE_KEYSTORE_PATH, RELEASE_KEYSTORE_PASSWORD, RELEASE_KEY_ALIAS, RELEASE_KEY_PASSWORD) ou nenhum."
    )
}
val hasReleaseSigning = releaseSigningValues.all { it != null }

val debugKeystorePath = readSigningValue("DEBUG_KEYSTORE_PATH", "debugKeystorePath")
val debugKeystorePassword = readSigningValue("DEBUG_KEYSTORE_PASSWORD", "debugKeystorePassword")
val debugKeyAlias = readSigningValue("DEBUG_KEY_ALIAS", "debugKeyAlias")
val debugKeyPassword = readSigningValue("DEBUG_KEY_PASSWORD", "debugKeyPassword")
val debugSigningValues = listOf(
    debugKeystorePath,
    debugKeystorePassword,
    debugKeyAlias,
    debugKeyPassword
)
if (debugSigningValues.any { it != null } && debugSigningValues.any { it == null }) {
    throw GradleException(
        "Configuração parcial de assinatura debug de distribuição detectada. Informe todos os 4 parâmetros " +
            "(DEBUG_KEYSTORE_PATH, DEBUG_KEYSTORE_PASSWORD, DEBUG_KEY_ALIAS, DEBUG_KEY_PASSWORD) ou nenhum."
    )
}
val hasDebugDistributionSigning = debugSigningValues.all { it != null }

android {
    namespace = "com.gymslut.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.gymslut.app"
        minSdk = 26
        targetSdk = 36
        versionCode = releaseVersionCode
        versionName = releaseVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    if (hasReleaseSigning || hasDebugDistributionSigning) {
        signingConfigs {
            if (hasReleaseSigning) {
                create("release") {
                    storeFile = file(releaseKeystorePath!!)
                    storePassword = releaseKeystorePassword
                    keyAlias = releaseKeyAlias
                    keyPassword = releaseKeyPassword
                }
            }
            if (hasDebugDistributionSigning) {
                create("debugDistribution") {
                    storeFile = file(debugKeystorePath!!)
                    storePassword = debugKeystorePassword
                    keyAlias = debugKeyAlias
                    keyPassword = debugKeyPassword
                }
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            if (hasDebugDistributionSigning) {
                signingConfig = signingConfigs.getByName("debugDistribution")
            }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    kotlinOptions {
        jvmTarget = "21"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    lint {
        abortOnError = true
        error += setOf(
            "MissingTranslation",
            "ExtraTranslation",
            "StringFormatInvalid",
            "StringFormatMatches",
            "ImpliedQuantity",
            "HardcodedText"
        )
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }
    }

    sourceSets {
        getByName("test").resources.srcDirs("$projectDir/schemas")
    }
}

roborazzi {
    outputDir.set(file("src/test/snapshots"))
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

kover {
    reports {
        filters {
            excludes {
                androidGeneratedClasses()
                annotatedBy("androidx.compose.runtime.Composable")
                packages(
                    "com.gymslut.app.di",
                    "com.gymslut.app.core.designsystem",
                    "com.gymslut.app.debugtools",
                    "hilt_aggregated_deps",
                    "dagger.hilt.internal"
                )
                classes(
                    "com.gymslut.app.GymSlutApplication",
                    "com.gymslut.app.MainActivity",
                    "com.gymslut.app.core.notification.RestTimerForegroundService",
                    "com.gymslut.app.core.notification.RestTimerForegroundService\$*",
                    "com.gymslut.app.core.cloud.AndroidKeyStoreKeyProvider",
                    "com.gymslut.app.core.cloud.AndroidKeyStoreKeyProvider\$*",
                    "*ComposableSingletons*",
                    "*$\$serializer",
                    "*.Hilt_*",
                    "*_HiltModules*",
                    "*_Factory*",
                    "*_MembersInjector*",
                    "*_GeneratedInjector",
                    "*_Impl",
                    "*_Impl\$*"
                )
            }
        }

        verify {
            rule {
                minBound(85)
            }
        }
    }
}

val verifyCoreDataCoverageDebug = tasks.register<Exec>("verifyCoreDataCoverageDebug") {
    dependsOn("koverXmlReportDebug")
    commandLine(
        "python3",
        "-B",
        rootProject.file("scripts/verify_kover_core_data.py").absolutePath,
        layout.buildDirectory.file("reports/kover/reportDebug.xml").get().asFile.absolutePath
    )
}

tasks.register<Exec>("testKoverCoreDataVerifier") {
    workingDir(rootProject.projectDir)
    commandLine(
        "python3",
        "-B",
        "-m",
        "unittest",
        "discover",
        "-s",
        "scripts",
        "-p",
        "test_verify_kover_core_data.py"
    )
}

verifyCoreDataCoverageDebug.configure {
    dependsOn("testKoverCoreDataVerifier")
}

tasks.matching { it.name == "koverVerifyDebug" }.configureEach {
    dependsOn(verifyCoreDataCoverageDebug)
}

val testLocalizationVerifier = tasks.register<Exec>("testLocalizationVerifier") {
    workingDir(rootProject.projectDir)
    commandLine(
        "python3",
        "-B",
        "-m",
        "unittest",
        "discover",
        "-s",
        "scripts",
        "-p",
        "test_verify_localization.py"
    )
}

tasks.register<Exec>("verifyLocalization") {
    dependsOn(testLocalizationVerifier)
    commandLine(
        "python3",
        "-B",
        rootProject.file("scripts/verify_localization.py").absolutePath,
        rootProject.projectDir.absolutePath
    )
}

dependencies {
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)
    implementation(libs.androidx.health.connect.client)
    // Expõe ListenableFuture no compileClasspath (connect-client 1.1.0 traz guava:31.1-android em runtime,
    // promovendo listenablefuture para 9999.0-empty e quebrando work-runtime na compilação).
    implementation(libs.guava.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.room.testing)
    testImplementation(libs.androidx.work.testing)
}
