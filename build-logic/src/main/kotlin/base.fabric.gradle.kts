// https://github.com/florianreuth/BaseProject

plugins {
    id("base.java")
    id("net.fabricmc.fabric-loom")
    id("idea")
}

// Precompiled script plugins have no type-safe accessors for the consumer's catalog
val libs = the<VersionCatalogsExtension>().named("libs")

dependencies {
    minecraft(libs.findLibrary("minecraft").get())
    implementation(libs.findLibrary("fabric-loader").get())
}

val classTweakerFile = file("src/main/resources/${project.name.lowercase()}.classtweaker")
if (classTweakerFile.exists()) {
    loom {
        accessWidenerPath = classTweakerFile
    }
}

idea {
    module {
        excludeDirs.add(file("run"))
    }
}

val supportedMcVersion = (findProperty("supported_minecraft_versions") as String?)?.takeIf {
    it.isNotEmpty()
} ?: libs.findVersion("minecraft").get().requiredVersion
tasks.processResources {
    val projectName = project.name
    val projectVersion = project.version
    val projectDescription = project.description
    val mcVersion = supportedMcVersion
    val latestCommitHash = latestCommitHash()
    val metadata = mapOf(
        "version" to projectVersion.toString(),
        "implVersion" to "git-${projectName}-${projectVersion}:${latestCommitHash}",
        "description" to projectDescription.orEmpty(),
        "mcVersion" to mcVersion,
        "commitHash" to latestCommitHash,
        "shortCommitHash" to latestCommitHash.take(7)
    )
    // Incremental builds must refresh both the mod and nested API manifests.
    inputs.properties(metadata)
    filesMatching("fabric.mod.json") {
        expand(metadata)
    }
}
