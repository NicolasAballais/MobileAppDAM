plugins {
    id("org.springframework.boot") version "4.2.0" apply false
}

subprojects {
    apply(plugin = "java")
    apply(plugin = "org.springframework.boot")

    group = "com.mobileappdam"
    version = "0.1.0-SNAPSHOT"

    repositories {
        mavenCentral()
    }

    configure<JavaPluginExtension> {
        toolchain.languageVersion = JavaLanguageVersion.of(25)
        sourceSets.named("main") {
            java.srcDir(rootProject.file("shared/src/main/java"))
        }
    }

    dependencies {
        add("implementation", platform("org.springframework.boot:spring-boot-dependencies:4.2.0"))
        add("implementation", "org.springframework.boot:spring-boot-starter-webmvc")
        add("implementation", "org.springframework.boot:spring-boot-starter-data-mongodb")
        add("implementation", "org.springframework.boot:spring-boot-starter-validation")
        if (project.name == "usuarios-service") {
            add("implementation", "org.springframework.security:spring-security-crypto")
        }
        add("testImplementation", "org.springframework.boot:spring-boot-starter-test")
        add("testImplementation", "org.springframework.boot:spring-boot-starter-webmvc-test")
        add("testRuntimeOnly", "org.junit.platform:junit-platform-launcher")
    }

    tasks.withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
        options.compilerArgs.add("-parameters")
    }

    tasks.withType<Test>().configureEach {
        useJUnitPlatform()
    }
}
