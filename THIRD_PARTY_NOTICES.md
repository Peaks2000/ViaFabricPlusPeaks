# Fork-specific third-party notices

ViaFabricPlusPeaks and its ViaBedrock fork are distributed under GPL-3.0-or-later. Their modified
source and history are available in the corresponding Peaks2000 GitHub repositories.

- [ViaBedrockPeaks](https://github.com/Peaks2000/ViaBedrockPeaks) is based on
  [RaphiMC/ViaBedrock](https://github.com/RaphiMC/ViaBedrock). Inventory concepts adapted from
  [Exterminate5573/ViaBedrock PR #3](https://github.com/Exterminate5573/ViaBedrock/pull/3) remain
  under ViaBedrock's GPL terms and are credited in the adapting commit history.
- [ViaLegacyPeaks](https://github.com/Peaks2000/ViaLegacyPeaks) is based on
  [ViaVersion/ViaLegacy](https://github.com/ViaVersion/ViaLegacy). The chat and sign filter was written by
  KryptonKara in [ViaLegacy PR #189](https://github.com/ViaVersion/ViaLegacy/pull/189).
- The vendored [WebRTC M152 Java and JNI builds](https://github.com/Peaks2000/webrtc-java/tree/8641a0824787bcb2ade7a3af3556105fd5edfa0b)
  are based on [Kas-tle/webrtc-java PR 4](https://github.com/Kas-tle/webrtc-java/pull/4)
  by SendableMetatype. The wrapper is Apache-2.0. WebRTC and the JNI helper are BSD-3-Clause.
  See [build provenance](vendor/maven/README.md) and
  [licenses and notices](vendor/maven/licenses/webrtc-java-m152/).
- [Geyser](https://github.com/GeyserMC/Geyser) (MIT) and
  [Cloudburst Protocol](https://github.com/CloudburstMC/Protocol) (Apache-2.0) are protocol and
  behavioral references for the current fork patches; those changes do not copy their source files.

- [CubeConverter 2.1.4](https://github.com/AlexProgrammerDE/CubeConverter/tree/8a2b62aa59dc640d8027697008d309619c7a99c5) provides the `vv-json` and `molang` modules under the GNU General Public License v3. See `META-INF/licenses/viafabricplus/LICENSE`. The MoLang module includes the notices for Mocha and the Bedrock sine table in its `META-INF/licenses` directory.

This file records fork-specific additions and references. Existing upstream dependencies remain
subject to their respective licences and notices.
