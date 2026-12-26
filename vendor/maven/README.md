# WebRTC M152 for NetherNet

The Java wrapper and all five native libraries come from [one GitHub Actions run](https://github.com/Peaks2000/webrtc-java/actions/runs/51992513114)
of [Peaks2000/webrtc-java](https://github.com/Peaks2000/webrtc-java/tree/8641a0824787bcb2ade7a3af3556105fd5edfa0b). This fork preserves SendableMetatype's
[M152 changes](https://github.com/Kas-tle/webrtc-java/pull/4) at
`04a3d55ca22254a3d508173ac7fa250f44ff2151`. The older M138 implementation rejects
the SDP sent by iOS Bedrock hosts.

The [workflow](https://github.com/Peaks2000/webrtc-java/blob/8641a0824787bcb2ade7a3af3556105fd5edfa0b/.github/workflows/webrtc-m152.yml) checks out
[WebRTC](https://webrtc.googlesource.com/src/+/e1991d7f7bd00eaa701dcdd8d6786b746c623c30) with
[depot_tools](https://chromium.googlesource.com/chromium/tools/depot_tools/+/6f354aad03b5f78cb9377016f86bf928abbaa80c),
builds from source for five platforms, and runs the upstream Java tests on each target
with its new native library before signing the outputs. The Linux x86-64 job supplies
`wrapper.jar`. Linux and Windows each supply x86-64 and arm64 JARs. macOS arm64 supplies
its own `native.jar`. The Linux and Windows arm64 libraries are cross-compiled on x86-64 and tested
on native arm64 JVMs. The local Maven filenames retain the existing module and classifier names.
The JARs are copied without repacking.

Gradle resolves the WebRTC group exclusively from `vendor/maven`. Missing WebRTC artifacts fail
dependency resolution. The Build workflow verifies the signed inputs and checks the nested JARs
against them before uploading a distribution.

## Verify a mod file

Check out the ViaFabricPlusPeaks commit for the file. From the repository root, run
the following with Python 3 and GitHub CLI, replacing the path with the downloaded mod.

```sh
python3 .github/scripts/verify-webrtc.py --attest --mod /path/to/ViaFabricPlusPeaks.jar
```

The verifier checks the [SHA-256 hashes and commits](webrtc.lock.json) and the
[signed build record](webrtc.sigstore.json) against the expected repository, workflow
and source commit. Fabric Loom adds `fabric.mod.json` inside the nested JARs. The check
compares every original entry, including each shared library, byte for byte and rejects
other additions. Compare the final mod hash to the output of the corresponding
ViaFabricPlusPeaks Build workflow. Both records also ship under `META-INF/` in the mod.

To update, download all six artifacts from one successful run of the linked workflow.
Check the five `sources.txt` files against the workflow and the `SHA256SUMS` files against
the outputs. Compare the wrapper classes across the five jobs. Copy the six JARs
as described above, save the provenance bundle, update the lock file, POM, notices and
links, then repeat verification on a clean build. Verify each update independently.
Compiler and runner changes can affect hashes across separate runs.

The [licenses and notices](licenses/webrtc-java-m152/) cover the Apache-2.0 wrapper,
WebRTC and the BSD-3-Clause JNI helper. They ship in `META-INF/licenses/webrtc-java-m152/`.
