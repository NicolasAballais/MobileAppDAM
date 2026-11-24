import java.net.URI

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    jacoco
}

val usuariosDebugBaseUrl = providers.gradleProperty("usuariosDebugBaseUrl")
    .orElse("http://10.0.2.2:8081/").get()
val usuariosReleaseBaseUrl = providers.gradleProperty("usuariosReleaseBaseUrl").orElse("").get()
val solicitudesReleaseBaseUrl = providers.gradleProperty("solicitudesReleaseBaseUrl").orElse("").get()

fun urlBackend(valor: String, desarrollo: Boolean): String {
    if (valor.isEmpty() && !desarrollo) return "\"\""
    val uri = try {
        URI(valor)
    } catch (_: java.net.URISyntaxException) {
        throw GradleException("La URL del backend tiene un formato inválido.")
    }
    val esquemaValido = if (desarrollo) uri.scheme == "http" && uri.host == "10.0.2.2"
        else uri.scheme == "https" && uri.host != null
    require(esquemaValido && uri.userInfo == null && uri.rawQuery == null &&
            uri.rawFragment == null && uri.rawPath in setOf("", "/")) {
        "La URL del backend debe indicar solo el origen del servicio. Release requiere HTTPS."
    }
    return "\"" + valor.trimEnd('/') + "/\""
}

android {
    namespace = "com.example.evaluacion"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.evaluacion"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            buildConfigField("String", "USUARIOS_BASE_URL", urlBackend(usuariosDebugBaseUrl, true))
            buildConfigField("String", "SOLICITUDES_BASE_URL", urlBackend("http://10.0.2.2:8082/", true))
        }
        release {
            buildConfigField("String", "USUARIOS_BASE_URL", urlBackend(usuariosReleaseBaseUrl, false))
            buildConfigField("String", "SOLICITUDES_BASE_URL", urlBackend(solicitudesReleaseBaseUrl, false))
            optimization {
                enable = false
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

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}

jacoco {
    toolVersion = "0.8.16"
}

tasks.register<JacocoReport>("coberturaLogicaDebug") {
    group = "verification"
    description = "Genera la cobertura JaCoCo de la lógica Kotlin con las pruebas unitarias debug."
    dependsOn("testDebugUnitTest")
    executionData(layout.buildDirectory.file("jacoco/testDebugUnitTest.exec"))
    // Bytecode Kotlin de la variante debug del compilador integrado de AGP.
    classDirectories.setFrom(fileTree(layout.buildDirectory.dir("intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes")) {
        include("**/data/repository/**", "**/ui/**/*ViewModel.class", "**/ui/**/*ViewModel\$*.class", "**/ui/**/*ViewModelKt*.class")
        include("**/BorradorRemoto*", "**/ErroresBorrador*", "**/ValidacionesRemotasKt*")
        include("**/data/remote/backend/FiltrosRemotos*.class", "**/ui/solicitud/SolicitudUiState*.class")
        include("**/OperacionRemota*", "**/OperacionesRemotasKt*", "**/CategoriaSolicitud*")
        include("**/BorradoresFotosRemotas*", "**/FotoPendiente*")
    })
    sourceDirectories.setFrom(layout.projectDirectory.dir("src/main/java"))
    reports {
        html.required = true
        xml.required = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    // Animaciones de Jetpack Compose.
    implementation("androidx.compose.animation:animation")

    // Iconos Material utilizados en botones y navegación.
    implementation("androidx.compose.material:material-icons-extended")
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
    // Navegación entre pantallas
    implementation(libs.androidx.navigation.compose)

    // ViewModel
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    // Persistencia local con Room
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // CameraX + ML Kit para leer códigos QR en tiempo real.
    implementation("androidx.camera:camera-core:1.4.2")
    implementation("androidx.camera:camera-camera2:1.4.2")
    implementation("androidx.camera:camera-lifecycle:1.4.2")
    implementation("androidx.camera:camera-view:1.4.2")
    implementation("com.google.mlkit:barcode-scanning:17.3.0")
    implementation("com.google.zxing:core:3.5.4")

    // Retrofit y Gson Converter
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")

    testImplementation(libs.junit)
    testImplementation(platform("org.junit:junit-bom:5.14.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("io.kotest:kotest-runner-junit5-jvm:6.0.7")
    testImplementation("io.kotest:kotest-assertions-core-jvm:6.0.7")
    testImplementation("io.mockk:mockk-jvm:1.14.9")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testRuntimeOnly("org.junit.vintage:junit-vintage-engine")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test-jvm:1.10.2")
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // Carga las fotografías almacenadas localmente.
    implementation("io.coil-kt:coil-compose:2.7.0")
}
