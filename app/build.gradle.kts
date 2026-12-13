plugins {
    alias(libs.plugins.android.application)
}

val releaseKeyDir = rootProject.file("keystore")
val releaseKeystoreFile = File(releaseKeyDir, "release-keystore.jks")
val releasePassword = "plsupdater_pass"
val releaseKeyAlias = "plsupdater_alias"

val generateReleaseKeystore = tasks.register<Exec>("generateReleaseKeystore") {
    description = "Generate certificate"
    // Копируем переменные уровня скрипта в локальные переменные задачи (для Configuration Cache)
    val keystoreFile = releaseKeystoreFile
    val keyDir = releaseKeyDir
    val alias = releaseKeyAlias
    val password = releasePassword

    onlyIf { !keystoreFile.exists() }
    doFirst {
        if (!keyDir.exists()) {
            keyDir.mkdirs()
        }
    }

    val keytoolName = if (System.getProperty("os.name").lowercase().contains("win")) {
        "keytool.exe"
    } else {
        "keytool"
    }

    val javaHome = System.getProperty("java.home")
    val keytoolPath = File(javaHome, "bin/$keytoolName").takeIf { it.exists() }?.absolutePath ?: keytoolName

    commandLine(
        keytoolPath,
        "-genkeypair",
        "-v",
        "-keystore", keystoreFile.absolutePath,
        "-alias", alias,
        "-keyalg", "RSA",
        "-keysize", "2048",
        "-validity", "10000",
        "-storepass", password,
        "-keypass", password,
        "-dname", "CN=PLS Updater, OU=TV, O=App, L=City, S=State, C=RU"
    )
}

android {
    namespace = "com.example.plsupdater"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.plsupdater"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            storeFile = releaseKeystoreFile
            storePassword = releasePassword
            keyAlias = releaseKeyAlias
            keyPassword = releasePassword
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            // Удаляет неиспользуемые ресурсы (картинки, стили, XML) из библиотек
            isShrinkResources = true

            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "DebugProbesKt.bin"
        }
    }
}

androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        val appName = rootProject.name
        val versionName = variant.outputs.first().versionName.getOrElse("1.0")

        variant.outputs.forEach { output ->
            if (output is com.android.build.api.variant.impl.VariantOutputImpl) {
                output.outputFileName.set("$appName-v$versionName.apk")
            }
        }
    }
}

tasks.matching { it.name == "validateSigningRelease" }.configureEach {
    dependsOn(generateReleaseKeystore)
}

dependencies {
    implementation(libs.appcompat)
    implementation(libs.work.runtime)
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}