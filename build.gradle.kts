import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    id("net.fabricmc.fabric-loom")
    kotlin("jvm")
    idea
}

val mavenGroup = property("maven_group") as String
val modName = property("mod_name") as String
val modVersion = property("mod_version") as String
val minecraftVersion = property("minecraft_version") as String
val loaderVersion = property("loader_version") as String
val fabricKotlinVersion = property("fabric_kotlin_version") as String
val fabricResourceLoaderVersion = property("fabric_resource_loader_version") as String
val fabricApiBaseVersion = property("fabric_api_base_version") as String
val fabricCommandApiVersion = property("fabric_command_api_version") as String

group = mavenGroup
version = "$modVersion+$minecraftVersion"

base {
    archivesName.set(modName)
}

repositories {
    mavenCentral()
}

dependencies {
    minecraft("com.mojang:minecraft:$minecraftVersion")
    implementation("net.fabricmc:fabric-loader:$loaderVersion")
    implementation("net.fabricmc:fabric-language-kotlin:$fabricKotlinVersion")
    implementation("net.fabricmc.fabric-api:fabric-resource-loader-v1:$fabricResourceLoaderVersion")
    implementation("net.fabricmc.fabric-api:fabric-command-api-v2:$fabricCommandApiVersion")

    include("net.fabricmc.fabric-api:fabric-resource-loader-v1:$fabricResourceLoaderVersion")
    include("net.fabricmc.fabric-api:fabric-command-api-v2:$fabricCommandApiVersion")
    include("net.fabricmc.fabric-api:fabric-api-base:$fabricApiBaseVersion")
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.release.set(25)
}

tasks.withType<KotlinCompile>().configureEach {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_25)
    }
}

tasks.named<ProcessResources>("processResources") {
    inputs.property("version", project.version)
    inputs.property("minecraft_version", minecraftVersion)
    inputs.property("loader_version", loaderVersion)
    inputs.property("fabric_kotlin_version", fabricKotlinVersion)

    filesMatching("fabric.mod.json") {
        expand(
            "version" to project.version,
            "minecraft_version" to minecraftVersion,
            "loader_version" to loaderVersion,
            "fabric_kotlin_version" to fabricKotlinVersion
        )
    }
}

sourceSets {
    create("harness") {
        compileClasspath += sourceSets["main"].compileClasspath + sourceSets["main"].output
        runtimeClasspath += sourceSets["main"].runtimeClasspath
    }
}

loom {
    runs {
        named("client") {
            runDir = "lab"
            val motionReview = project.hasProperty("motionReview")
            programArgs("--username", "LocalTest", "--width", if (motionReview) "960" else "1600", "--height", if (motionReview) "540" else "900")
            if (motionReview) vmArg("-Dlux.motion=true")
            vmArg("-Dlux.capture=true")
        }
    }
}

val captureJar = tasks.register<Jar>("captureJar") {
    archiveClassifier.set("harness")
    destinationDirectory.set(layout.buildDirectory.dir("harness"))
    from(sourceSets["harness"].output)
}

tasks.named<JavaExec>("runClient") {
    dependsOn("harnessClasses", captureJar)
    jvmArgs(
        "-Dorg.lwjgl.system.SharedLibraryExtractPath=${file("lab/natives").absolutePath}",
        "-Dfabric.addMods=${captureJar.get().archiveFile.get().asFile.absolutePath}"
    )
    environment("SDL_AUDIO_DRIVER", "dummy")
    environment("ALSOFT_DRIVERS", "null")
}

val verifyProfiles = tasks.register<JavaExec>("verifyProfiles") {
    dependsOn("testClasses")
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("dev.lux.VerifyKt")
    enableAssertions = true
}

tasks.named("check") {
    dependsOn(verifyProfiles)
}

tasks.named<Test>("test") {
    failOnNoDiscoveredTests = false
}
