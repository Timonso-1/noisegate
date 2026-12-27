import net.fabricmc.loom.task.prod.ClientProductionRunTask
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm")
    id("net.fabricmc.fabric-loom")
}

val minecraftVersion = property("minecraft_version") as String
val loaderVersion = property("loader_version") as String
val fabricApiVersion = property("fabric_api_version") as String
val fabricKotlinVersion = property("fabric_kotlin_version") as String
val modMenuVersion = property("modmenu_version") as String

version = "$version+$minecraftVersion"
base.archivesName = "noisegate"

repositories {
    maven("https://maven.terraformersmc.com/") {
        name = "TerraformersMC"
        content { includeGroup("com.terraformersmc") }
    }
}

dependencies {
    minecraft("com.mojang:minecraft:$minecraftVersion")
    implementation("net.fabricmc:fabric-loader:$loaderVersion")
    implementation("net.fabricmc.fabric-api:fabric-api:$fabricApiVersion")
    implementation("net.fabricmc:fabric-language-kotlin:$fabricKotlinVersion")
    // Optional at runtime, only adds the settings button in the mod list.
    compileOnly("com.terraformersmc:modmenu:$modMenuVersion") { isTransitive = false }

    productionRuntimeMods("net.fabricmc.fabric-api:fabric-api:$fabricApiVersion")
    productionRuntimeMods("net.fabricmc:fabric-language-kotlin:$fabricKotlinVersion")
}

fabricApi {
    configureTests {
        createSourceSet = true
        modId = "noisegate-test"
        enableGameTests = false
        enableClientGameTests = true
        eula = true
    }
}

// Everything outside of this folder is shared between the Minecraft versions.
for (name in listOf("main", "test", "gametest")) {
    val shared = rootDir.resolve("src/$name")
    sourceSets.named(name) {
        java.srcDir(shared.resolve("java"))
        kotlin.srcDir(shared.resolve("kotlin"))
        resources.srcDir(shared.resolve("resources"))
    }
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(25)
    withSourcesJar()
}

kotlin {
    compilerOptions.jvmTarget = JvmTarget.JVM_25
}

testing {
    suites {
        named<JvmTestSuite>("test") { useKotlinTest("2.5.0") }
    }
}

tasks {
    withType<JavaCompile>().configureEach { options.release = 25 }

    processResources {
        val values = mapOf(
            "version" to project.version,
            "minecraft_version" to minecraftVersion,
            "loader_version" to loaderVersion,
            "fabric_kotlin_version" to fabricKotlinVersion,
        )
        inputs.properties(values)
        filesMatching("fabric.mod.json") { expand(values) }
    }

    jar {
        from(rootDir.resolve("LICENSE")) { rename { "${it}_noisegate" } }
    }

    val gametestJar = register<Jar>("gametestJar") {
        archiveClassifier = "gametest"
        destinationDirectory = layout.buildDirectory.dir("devlibs")
        from(sourceSets["gametest"].output)
    }

    // Starts the real game, plays through src/gametest and takes screenshots.
    register<ClientProductionRunTask>("runProductionClientGameTest") {
        mods.from(gametestJar)
        runDir = layout.projectDirectory.dir("build/run/clientGameTest")
        jvmArgs.add("-Dfabric.client.gametest")
        useXVFB = true
    }
}
