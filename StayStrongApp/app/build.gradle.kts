import org.gradle.testing.jacoco.plugins.JacocoTaskExtension
import org.gradle.testing.jacoco.tasks.JacocoCoverageVerification
import org.gradle.testing.jacoco.tasks.JacocoReport

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    jacoco
}

android {
    namespace = "fr.gaetan.pompes"
    compileSdk = 35

    defaultConfig {
        applicationId = "fr.gaetan.pompes"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    testOptions.unitTests.isIncludeAndroidResources = true

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.06.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.3")

    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
    testImplementation(composeBom)
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("androidx.test.ext:junit:1.2.1")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
    testImplementation("org.json:json:20240303")

    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:core:1.6.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:rules:1.6.1")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.3.0")
}


jacoco {
    toolVersion = "0.8.12"
}

val debugCoverageExecution = layout.buildDirectory.file("jacoco/testDebugUnitTest.exec")
val debugCoverageClasses = files(
    layout.buildDirectory.dir("tmp/kotlin-classes/debug"),
    layout.buildDirectory.dir("intermediates/javac/debug/compileDebugJavaWithJavac/classes"),
)
val debugCoverageSources = files("src/main/java", "src/main/kotlin")

tasks.withType<Test>().configureEach {
    extensions.configure<JacocoTaskExtension> {
        isEnabled = name == "testDebugUnitTest"
        if (isEnabled) {
            destinationFile = debugCoverageExecution.get().asFile
            isIncludeNoLocationClasses = true
            includes = listOf("fr.gaetan.pompes.*")
        }
    }
}

val verifyDebugCoverageInputs by tasks.registering {
    dependsOn("testDebugUnitTest")
    doLast {
        val execution = debugCoverageExecution.get().asFile
        check(execution.isFile && execution.length() > 0) {
            "Les tests Android debug n’ont fourni aucune donnée de couverture."
        }
        check(debugCoverageClasses.asFileTree.matching { include("**/*.class") }.files.isNotEmpty()) {
            "Aucune classe applicative debug à inclure dans le contrôle de couverture."
        }
    }
}

val debugCoverageReport by tasks.registering(JacocoReport::class) {
    group = "verification"
    description = "Produit les rapports JaCoCo des classes applicatives Android debug."
    dependsOn(verifyDebugCoverageInputs)
    executionData.from(debugCoverageExecution)
    classDirectories.from(debugCoverageClasses)
    sourceDirectories.from(debugCoverageSources)
    reports {
        xml.required.set(true)
        html.required.set(true)
    }
}

tasks.register<JacocoCoverageVerification>("checkDebugCoverage") {
    group = "verification"
    description = "Exige au moins 90 % sur chaque métrique JaCoCo de l’application."
    dependsOn(debugCoverageReport)
    executionData.from(debugCoverageExecution)
    classDirectories.from(debugCoverageClasses)
    sourceDirectories.from(debugCoverageSources)
    violationRules {
        rule {
            element = "BUNDLE"
            for (metric in listOf("LINE", "BRANCH", "METHOD", "INSTRUCTION")) {
                limit {
                    counter = metric
                    value = "COVEREDRATIO"
                    minimum = "0.90".toBigDecimal()
                }
            }
        }
    }
}
