pluginManagement {
    repositories {
        maven("https://maven.fabricmc.net/") { name = "Fabric" }
        gradlePluginPortal()
    }
}

rootProject.name = "noisegate"

// One project per Minecraft version. They share the code in src/ and the build script mod.gradle.kts.
for (name in listOf("fabric-26.3", "fabric-26.4")) {
    include(name)
    project(":$name").buildFileName = "../mod.gradle.kts"
}
