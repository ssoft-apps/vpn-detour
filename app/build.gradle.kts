plugins {
    id("com.android.application")
}

val releaseKeystore = rootProject.file("secrets/release.jks")
val releasePassword = rootProject.file("secrets/release.pass")

android {
    namespace = "org.vpndetour.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "org.vpndetour.app"
        minSdk = 28
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
    }

    signingConfigs {
        if (releaseKeystore.exists() && releasePassword.exists()) {
            create("release") {
                val password = releasePassword.readText().trim()
                storeFile = releaseKeystore
                storePassword = password
                keyAlias = "vpndetour"
                keyPassword = password
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
    }

    packaging {
        resources.excludes += "org/bouncycastle/pqc/**"
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("com.github.MuntashirAkon:libadb-android:3.1.1")
    implementation("org.conscrypt:conscrypt-android:2.5.3")
    implementation("org.bouncycastle:bcprov-jdk15to18:1.87")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("androidx.test:core:1.7.0")
}

// Robolectric brings the desktop build of the same classes, whose native library runs on the build machine.
configurations.matching { it.name.endsWith("UnitTestRuntimeClasspath") }.configureEach {
    exclude(group = "org.conscrypt", module = "conscrypt-android")
}

tasks.withType<Test>().configureEach {
    javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(21) }
    maxHeapSize = "4g"
}

tasks.register("checkReleaseKey") {
    val keystore = releaseKeystore
    val password = releasePassword
    doLast {
        check(keystore.exists() && password.exists()) {
            "The release is signed with secrets/release.jks and secrets/release.pass, which are missing"
        }
    }
}

tasks.matching { it.name == "preReleaseBuild" }.configureEach { dependsOn("checkReleaseKey") }
