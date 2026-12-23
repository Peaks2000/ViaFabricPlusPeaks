plugins {
    id("base.fabric_subproject")
    id("via.maven_publish")
}

dependencies {
    api(libs.viaversion.common)
    api(libs.viabackwards.common)
    api(libs.viaaprilfools.common)
    // ViaLegacyPeaks handles translation for 1.7.10 and older servers.
    api("net.raphimc:ViaLegacy") {
        version {
            branch = property("vialegacy_branch") as String
        }
    }
}
