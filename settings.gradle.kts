pluginManagement {
    includeBuild("build-logic")

    repositories {
        gradlePluginPortal()
        maven("https://maven.fabricmc.net/")
    }
}

plugins {
    id("base.fabric_settings")
}

dependencyResolutionManagement {
    repositories {
        exclusiveContent {
            forRepository { maven(rootDir.resolve("vendor/maven")) }
            filter { includeGroup("dev.kastle.webrtc") }
        }
        maven("https://maven.lenni0451.net/everything")
        maven("https://jitpack.io") {
            content { includeGroup("com.github.oryxel1"); includeGroup("com.github.oryxel1.CubeConverter") }
        }
        maven("https://repo.viaversion.com")
        maven("https://maven.terraformersmc.com/releases")
        mavenLocal() // Uncomment during Minecraft updates for preview VV/VB builds
    }
}

rootProject.name = "viafabricplus"

sourceControl {
    gitRepository(uri("https://github.com/Peaks2000/ViaBedrockPeaks.git")) {
        producesModule("net.raphimc:ViaBedrock")
    }
    gitRepository(uri("https://github.com/Peaks2000/ViaLegacyPeaks.git")) {
        producesModule("net.raphimc:ViaLegacy")
    }
}

include("viafabricplus-api")
