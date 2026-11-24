// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
}

tasks.register<Exec>("prepararBackendLocal") {
    group = "application"
    description = "Comprueba y prepara los servicios locales para ejecutar Android."
    workingDir(layout.projectDirectory.asFile)
    commandLine(
        "powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "RemoteSigned",
        "-File", layout.projectDirectory.file("scripts/Iniciar-Backend.ps1").asFile.absolutePath,
        "-JavaHome", providers.environmentVariable("JAVA_HOME").orElse(System.getProperty("java.home")).get()
    )
}
