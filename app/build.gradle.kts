plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.prdev.solidaryhands"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.prdev.solidaryhands"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    // Necesario para que el modelo local (.tflite) de 1000 objetos no se comprima en el APK
    androidResources {
        noCompress += "tflite"
    }

    providers.gradleProperty("fotosBenchmark").orNull?.let { carpeta ->
        sourceSets.getByName("androidTest").assets.directories.add(rootProject.file(carpeta).absolutePath)
    }
}

dependencies {
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)

    // Supabase REST (Retrofit + OkHttp + Gson)
    implementation(libs.retrofit)
    implementation(libs.retrofit.gson)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.gson)

    // Motor híbrido local: clasificador de 1000 objetos + Google ML Kit (etiquetas, detección de objeto, OCR y códigos)
    implementation(libs.tensorflow.lite)
    implementation(libs.mlkit.image.labeling)
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("com.google.mlkit:object-detection:17.0.2")
    implementation("com.google.mlkit:barcode-scanning:17.3.0")

    // Miniaturas de los videos de YouTube
    implementation(libs.glide)
    implementation(libs.palette)

    // Reproducción de videos dentro de la aplicación
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.ui)

    // Cámara dentro de la aplicación (CameraX)
    implementation(libs.camera.core)
    implementation(libs.camera.camera2)
    implementation(libs.camera.lifecycle)
    implementation(libs.camera.view)

    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}
