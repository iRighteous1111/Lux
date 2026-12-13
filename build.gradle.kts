import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import java.awt.image.BufferedImage
import javax.imageio.ImageIO
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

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

    include("net.fabricmc.fabric-api:fabric-resource-loader-v1:$fabricResourceLoaderVersion")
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

val generatedParticlesDir = layout.buildDirectory.dir("generated/particles")

val generateParticleTextures = tasks.register("generateParticleTextures") {
    outputs.dir(generatedParticlesDir)

    doLast {
        val dir = generatedParticlesDir.get().dir("assets/lux/textures/particle").asFile
        dir.mkdirs()

        val halo = BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB)
        val ringCore = BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB)
        for (y in 0 until 256) {
            for (x in 0 until 256) {
                val dx = x - 127.5
                val dy = y - 127.5
                val r = hypot(dx, dy) / 128.0 - 0.66
                val ripple = 1.0 + 0.12 * sin(63.0 * atan2(dy, dx))
                val haloAlpha = (255.0 * exp(-52.0 * r * r * ripple)).toInt()
                val coreAlpha = (255.0 * exp(-680.0 * r * r * ripple)).toInt()
                halo.setRGB(x, y, (haloAlpha shl 24) or 0xffffff)
                ringCore.setRGB(x, y, (coreAlpha shl 24) or 0xffffff)
            }
        }
        ImageIO.write(halo, "png", dir.resolve("halo.png"))
        ImageIO.write(ringCore, "png", dir.resolve("ring_core.png"))

        listOf("ripple", "star").forEach { name ->
            val shapeHalo = BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB)
            val shapeCore = BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB)
            for (y in 0 until 256) {
                for (x in 0 until 256) {
                    val dx = x - 127.5
                    val dy = y - 127.5
                    val angle = atan2(dy, dx)
                    val radius = hypot(dx, dy) / 128.0
                    val edge = if (name == "star") {
                        0.61 + 0.21 * cos(8.0 * angle)
                    } else {
                        0.65 + 0.045 * cos(12.0 * angle)
                    }
                    val delta = radius - edge
                    val haloAlpha = (255.0 * exp(-52.0 * delta * delta)).toInt()
                    val coreAlpha = (255.0 * exp(-620.0 * delta * delta)).toInt()
                    shapeHalo.setRGB(x, y, (haloAlpha shl 24) or 0xffffff)
                    shapeCore.setRGB(x, y, (coreAlpha shl 24) or 0xffffff)
                }
            }
            ImageIO.write(shapeHalo, "png", dir.resolve("$name.png"))
            ImageIO.write(shapeCore, "png", dir.resolve("${name}_core.png"))
        }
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

    from(generateParticleTextures)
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
