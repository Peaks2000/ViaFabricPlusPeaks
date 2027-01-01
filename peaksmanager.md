# PeaksManager releases for ViaFabricPlusPeaks

PeaksManager reads this file to find public Fabric JARs from stable GitHub releases. It selects the most recently published stable release whose `minecraft` predicate matches the client. Use the exact mod `version` from `fabric.mod.json`, the GitHub release's `published_at` timestamp, the JAR download URL, and its SHA-256. Keep earlier entries so PeaksManager can recognize installed versions.

```json
{
  "schema": 1,
  "id": "viafabricplus",
  "releases": [
    {
      "minecraft": "26.4.1",
      "version": "6.12.23",
      "publishedAt": "2027-01-01T22:41:39Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.12.23/ViaFabricPlusPeaks-6.12.23.jar",
      "sha256": "eb22e2b2c7c984447075ca59dc13d50522bbf5fbc0efce4599026c521c15ae26"
    },
    {
      "minecraft": "26.4.1",
      "version": "6.12.22",
      "publishedAt": "2027-01-01T00:46:09Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.12.22/ViaFabricPlusPeaks-6.12.22.jar",
      "sha256": "725291102ab3ae6d51b3bbc6dcb365e85f79c66499764a0222bdfe03d67ef70c"
    },
    {
      "minecraft": "26.4.1",
      "version": "6.12.21",
      "publishedAt": "2026-12-29T17:23:26Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.12.21/ViaFabricPlusPeaks-6.12.21.jar",
      "sha256": "dcc16fe54e924c017012a7f1ae10734015d30c3a2db4904cd9a019f284cedf32"
    },
    {
      "minecraft": "26.4.1",
      "version": "6.12.20",
      "publishedAt": "2026-12-29T16:19:57Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.12.20/ViaFabricPlusPeaks-6.12.20.jar",
      "sha256": "1092c77781eddf88772f541d5d1378500b58b4f9bdc48dd26b3994626922fd69"
    },
    {
      "minecraft": "26.4.1",
      "version": "6.12.19",
      "publishedAt": "2026-12-29T12:18:57Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.12.19/ViaFabricPlusPeaks-6.12.19.jar",
      "sha256": "f7b18dcd848402c766bf75645d7e1d09933332fdedc2eb270735b95287020586"
    },
    {
      "minecraft": "26.4.1",
      "version": "6.12.18.1",
      "publishedAt": "2026-12-28T17:06:45Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.12.18.1/ViaFabricPlusPeaks-6.12.18.1.jar",
      "sha256": "88f395545ec8220028d01acaa4a50a444b6f25e3ad54765bc9fa135f9d680c3e"
    },
    {
      "minecraft": "26.4.1",
      "version": "6.12.18",
      "publishedAt": "2026-12-27T01:14:15Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.12.18/ViaFabricPlusPeaks-6.12.18.jar",
      "sha256": "6ccaef6ff7b6d06c0597a56dda07f51e5fd11bcf65d912e7f4e033c777d32121"
    },
    {
      "minecraft": "26.4.1",
      "version": "6.12.17",
      "publishedAt": "2026-12-26T21:03:19Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.12.17/ViaFabricPlusPeaks-6.12.17.jar",
      "sha256": "5243932ed4e447620005853baaa249959a778027afabe15397bf08270775ad66"
    },
    {
      "minecraft": "26.4.1",
      "version": "6.12.16",
      "publishedAt": "2026-12-25T11:55:39Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.12.16/ViaFabricPlusPeaks-6.12.16.jar",
      "sha256": "ca3a26f6908cce792d34a9ee4d484e4ec16f86b0b0df86c2321006d84030b21c"
    },
    {
      "minecraft": "26.4.1",
      "version": "6.12.15",
      "publishedAt": "2026-12-24T21:14:55Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.12.15/ViaFabricPlusPeaks-6.12.15.jar",
      "sha256": "82b8d50738a859b979b4f7707b7db4b8ef864648ca46b4eb5934513ed995c248"
    },
    {
      "minecraft": "26.4.1",
      "version": "6.12.14",
      "publishedAt": "2026-12-24T02:24:43Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.12.14/ViaFabricPlusPeaks-6.12.14.jar",
      "sha256": "3e8888dceb15e27e4f9662db07a0d8011b77de5f488335ca62ba30a23115fcf1"
    },
    {
      "minecraft": "26.4.1",
      "version": "6.12.13",
      "publishedAt": "2026-12-23T23:02:44Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.12.13/ViaFabricPlusPeaks-6.12.13.jar",
      "sha256": "5f054ed74acc78ffcf0329bb3a77f70a425e62e2f719e1cb8d61786ac28347c8"
    },
    {
      "minecraft": "26.4.1",
      "version": "6.12.12",
      "publishedAt": "2026-12-23T20:57:58Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.12.12/ViaFabricPlusPeaks-6.12.12.jar",
      "sha256": "7143929400ce6e1034a19a3ae54490990629ccb1dfbaebab5d4ab23cf647e5c4"
    },
    {
      "minecraft": "26.4.1",
      "version": "6.12.11",
      "publishedAt": "2026-12-23T16:56:07Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.12.11/ViaFabricPlusPeaks-6.12.11.jar",
      "sha256": "daefe0970dc3749c8f651c6da25adab2d7ddfcc6ee98c2941bcf63c5bd1f5d2d"
    },
    {
      "minecraft": "26.4.1",
      "version": "6.12.10",
      "publishedAt": "2026-12-23T16:02:33Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.12.10/ViaFabricPlusPeaks-6.12.10.jar",
      "sha256": "e9208d2bdcec93d4374f3036757be118fe0cf77059b4a99944689d8ac87d65a5"
    },
    {
      "minecraft": "26.4.1",
      "version": "6.12.9",
      "publishedAt": "2026-12-22T23:45:10Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.12.9/ViaFabricPlusPeaks-6.12.9.jar",
      "sha256": "9dbdafc722d4ab61c57efeced530901e05acd971d93b69196962d3cc003cd3f7"
    },
    {
      "minecraft": "26.4.1",
      "version": "6.12.8",
      "publishedAt": "2026-12-22T21:45:02Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.12.8/ViaFabricPlusPeaks-6.12.8.jar",
      "sha256": "8a1c9410ee83a7e892b2e4e87b2f01eecd70c88269ae1013837b9bf3014e0208"
    },
    {
      "minecraft": "26.4.1",
      "version": "6.12.6",
      "publishedAt": "2026-12-22T19:57:00Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.12.6/ViaFabricPlusPeaks-6.12.6.jar",
      "sha256": "5ce33047dcaf2ed283121b63b6d16fc43baba571e38caea58c072dec526e1e5a"
    },
    {
      "minecraft": "26.4.1",
      "version": "6.12.5",
      "publishedAt": "2026-12-22T11:20:13Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.12.5/ViaFabricPlusPeaks-6.12.5.jar",
      "sha256": "368966b3f18c5c1b512e17e52aee1244b8425f36a976d8614ffb191f4d29c49a"
    },
    {
      "minecraft": "26.4.1",
      "version": "6.12.4",
      "publishedAt": "2026-12-21T21:53:07Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.12.4/ViaFabricPlusPeaks-6.12.4.jar",
      "sha256": "50ffd87abf510d4274c2e7a81afef350e81e56f6138be4e386c7b46cef536ffd"
    },
    {
      "minecraft": "26.4.1",
      "version": "6.12.3",
      "publishedAt": "2026-12-21T20:32:35Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.12.3/ViaFabricPlusPeaks-6.12.3.jar",
      "sha256": "4e1bbefb3c71faf2f1525a0db0be36a12591a4462d3c85f608a775023a3ca6d3"
    },
    {
      "minecraft": "26.4.1",
      "version": "6.12.2",
      "publishedAt": "2026-12-21T18:47:31Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.12.2/ViaFabricPlusPeaks-6.12.2.jar",
      "sha256": "bb816ea7cf9ca2f897c24258bc98a13dfa53959b40e2820b0581d48201549f9b"
    },
    {
      "minecraft": "26.4.1",
      "version": "6.12.1",
      "publishedAt": "2026-12-20T20:14:12Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.12.1/ViaFabricPlusPeaks-6.12.1.jar",
      "sha256": "f481a452319b6e5a43aa4625859823a2df08db4ac5f0b83f196444e3890118e4"
    },
    {
      "minecraft": "26.4.1",
      "version": "6.12.0",
      "publishedAt": "2026-12-20T19:19:28Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.12.0/ViaFabricPlusPeaks-6.12.0.jar",
      "sha256": "eb5367c338d1ffad2198f6d1e64790560ecf7148610d41489931e72bc6f2960c"
    },
    {
      "minecraft": "26.4.1",
      "version": "6.11.3",
      "publishedAt": "2026-12-20T17:06:28Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.11.3/ViaFabricPlusPeaks-6.11.3.jar",
      "sha256": "52c91bc6e4cff57045cd13933a6c41b8c62bbd68867dd8d62586f7dc9da593ce"
    },
    {
      "minecraft": "26.4.1",
      "version": "6.11.2",
      "publishedAt": "2026-12-20T15:32:30Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.11.2/ViaFabricPlusPeaks-6.11.2.jar",
      "sha256": "0a16a88599c0808c004ab91c9050954bd092f03a048dcb49a421c954e2da63b5"
    },
    {
      "minecraft": "26.4.1",
      "version": "6.11.1",
      "publishedAt": "2026-12-20T14:02:09Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.11.1/ViaFabricPlusPeaks-6.11.1.jar",
      "sha256": "7ccd368b124258d608bb5d3a25f21d3c6c2fe9db778e6c44a360a3ccff5450ad"
    },
    {
      "minecraft": "26.4.1",
      "version": "6.11.0",
      "publishedAt": "2026-12-20T10:28:04Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.11.0/ViaFabricPlusPeaks-6.11.0.jar",
      "sha256": "8a8eabd88d47bc0b928e6780e72ac40669606d2aed5cb168df0f27474951564b"
    },
    {
      "minecraft": "26.4.1",
      "version": "6.10.8",
      "publishedAt": "2026-12-20T01:03:16Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.10.8/ViaFabricPlusPeaks-6.10.8.jar",
      "sha256": "4832d2c673f5a11ca64278175c2a814536c8285d39914513f7549d3b527b9a1a"
    },
    {
      "minecraft": "26.4.1",
      "version": "6.10.7",
      "publishedAt": "2026-12-19T23:30:10Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.10.7/ViaFabricPlusPeaks-6.10.7.jar",
      "sha256": "8303cf73ab49794ca6ef1742a89ec5372be5cef24736d4373ea40c334830b400"
    },
    {
      "minecraft": "26.4.1",
      "version": "6.10.6",
      "publishedAt": "2026-12-19T21:53:28Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.10.6/ViaFabricPlusPeaks-6.10.6.jar",
      "sha256": "90e2068a8a324d495cf099e404b0491f6b68dfca9e27c8faae0c727e1716d2bc"
    },
    {
      "minecraft": "26.4.1",
      "version": "6.10.5",
      "publishedAt": "2026-12-19T17:41:55Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.10.5/ViaFabricPlusPeaks-6.10.5.jar",
      "sha256": "b7256b034b11f25ed7c35dbc33c5ab7b332d0287cc39d5f7f1ca069df4ad11f7"
    },
    {
      "minecraft": "26.4.1",
      "version": "6.10.4",
      "publishedAt": "2026-12-19T12:24:00Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.10.4/ViaFabricPlusPeaks-6.10.4.jar",
      "sha256": "4fb141f5aed2a169cce911ff9f1c1bf96e46afb53d621a7ad82243f0070b949f"
    },
    {
      "minecraft": "26.4.1",
      "version": "6.10.3",
      "publishedAt": "2026-12-19T11:06:15Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.10.3/ViaFabricPlusPeaks-6.10.3.jar",
      "sha256": "1eea546351035728410111bcde290c6bc39746f36ed48a8c4b671c9a3a5ccd60"
    },
    {
      "minecraft": "26.4.1",
      "version": "6.10.2",
      "publishedAt": "2026-12-17T23:16:57Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.10.2/ViaFabricPlusPeaks-6.10.2.jar",
      "sha256": "9bd60add903d15920624d2c76dc6f89279a7920c043444b23151586fede31656"
    },
    {
      "minecraft": "26.4",
      "version": "6.10.1",
      "publishedAt": "2026-12-17T21:56:47Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.10.1/ViaFabricPlusPeaks-6.10.1.jar",
      "sha256": "b7841dc56bc81d61b5fbe84d22cf7fa3f125c9ae5607c14c90f2b4671d8f253b"
    },
    {
      "minecraft": "26.4",
      "version": "6.10.0",
      "publishedAt": "2026-12-17T18:56:22Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.10.0/ViaFabricPlusPeaks-6.10.0.jar",
      "sha256": "351f0c60cd3e8a55139173938eadc41a44bc7461d35da5973f56d7ddb2a27496"
    },
    {
      "minecraft": "26.4",
      "version": "6.9.1",
      "publishedAt": "2026-12-17T17:38:01Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.9.1/ViaFabricPlusPeaks-6.9.1.jar",
      "sha256": "218c828710a10cd5053b353f37ec012dc4d1a69a26c6168a3b57df36de339720"
    },
    {
      "minecraft": "26.4",
      "version": "6.9.0",
      "publishedAt": "2026-12-17T16:25:36Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.9.0/ViaFabricPlusPeaks-6.9.0.jar",
      "sha256": "45af7bb69af7695771f10dbe960430df0d8ca37e318fd7adcb4285eac3619ad3"
    },
    {
      "minecraft": "26.4",
      "version": "6.8.4",
      "publishedAt": "2026-12-17T00:13:09Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.8.4/ViaFabricPlusPeaks-6.8.4.jar",
      "sha256": "80e8f380f4849f13eaeba63272e2174f66caa94dcb39d62cd6b93f25ffbe088b"
    },
    {
      "minecraft": "26.4",
      "version": "6.8.2",
      "publishedAt": "2026-12-16T20:58:15Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.8.2/ViaFabricPlusPeaks-6.8.2.jar",
      "sha256": "cacb9be70c9cca584ee220c6a50a17b7ab79fa62a3f3250d13a9220e54ee39c1"
    },
    {
      "minecraft": "26.4",
      "version": "6.8.1",
      "publishedAt": "2026-12-16T20:12:05Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.8.1/ViaFabricPlusPeaks-6.8.1.jar",
      "sha256": "40e08d4200ab9b47ec690e72b222d5416096d6b94c1c299d0b2b722b01a8459b"
    },
    {
      "minecraft": "26.4",
      "version": "6.8.0",
      "publishedAt": "2026-12-16T17:54:47Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.8.0/ViaFabricPlusPeaks-6.8.0.jar",
      "sha256": "b26f349cc9f4ed248b63ef8a147fae300b86fb861b75240cc90d5744da808f93"
    },
    {
      "minecraft": "26.4",
      "version": "6.7.3",
      "publishedAt": "2026-12-16T16:55:30Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.7.3/ViaFabricPlusPeaks-6.7.3.jar",
      "sha256": "d26d4f3cf8736662667b00482ab8f8b9376d6ba10360e8af3defa31c44acafa4"
    },
    {
      "minecraft": "26.4",
      "version": "6.7.2",
      "publishedAt": "2026-12-16T00:01:07Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.7.2/ViaFabricPlusPeaks-6.7.2.jar",
      "sha256": "489b543260cd43c6b3f92262f32c20a1b85f45b30dc1f721879c107fb6d6d95c"
    },
    {
      "minecraft": "26.4",
      "version": "6.7.1",
      "publishedAt": "2026-12-15T23:32:05Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.7.1/ViaFabricPlusPeaks-6.7.1.jar",
      "sha256": "656025a6c14fab1ceaca745228eda042f1f377d86a4323d0e92d359349ad6962"
    },
    {
      "minecraft": "26.4",
      "version": "6.7.0",
      "publishedAt": "2026-12-15T21:24:50Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.7.0/ViaFabricPlusPeaks-6.7.0.jar",
      "sha256": "8bc4959d60ca15a5a375d60167fd23f3cd0283e8f3d30f115ecb0ef8843452c5"
    },
    {
      "minecraft": "26.4",
      "version": "6.6.1",
      "publishedAt": "2026-12-15T20:01:21Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.6.1/ViaFabricPlusPeaks-6.6.1.jar",
      "sha256": "a3b2cbbbcd0b39932c18edfec8a38e41db4c5ffb523071a9e2a972cd8ba5ab81"
    },
    {
      "minecraft": "26.4",
      "version": "6.6.0",
      "publishedAt": "2026-12-15T18:31:16Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.6.0/ViaFabricPlusPeaks-6.6.0.jar",
      "sha256": "f0e8a08eeef4acf1101e45c5288f1656331b05df41b4488f0f477201db8cb4fc"
    },
    {
      "minecraft": "26.4",
      "version": "6.5.0",
      "publishedAt": "2026-12-14T17:58:07Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.5.0/ViaFabricPlusPeaks-6.5.0.jar",
      "sha256": "da883a0a7b05ff121a8e6e714f3a2f2418c69464b3a1d756a4269e3202bb4dc3"
    },
    {
      "minecraft": "26.4",
      "version": "6.4.1",
      "publishedAt": "2026-12-12T23:35:58Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.4.1/ViaFabricPlusPeaks-6.4.1.jar",
      "sha256": "98b4fd9a2c3ecef9668a28538998c468c5a769b02285a31197843e3228145419"
    },
    {
      "minecraft": "26.4",
      "version": "6.4.0",
      "publishedAt": "2026-12-12T18:15:43Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.4.0/ViaFabricPlusPeaks-6.4.0.jar",
      "sha256": "799c2534df68e0e29d60678d1e6dd61b14002e0c1c2998875aa95916ecffa724"
    },
    {
      "minecraft": "26.4",
      "version": "6.3.1",
      "publishedAt": "2026-12-12T12:44:03Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.3.1/ViaFabricPlusPeaks-6.3.1.jar",
      "sha256": "4dd43afdcce68adbfd626474bbd5cd525306ab85d8ca6d4ed3d164bfece192bc"
    },
    {
      "minecraft": "26.4",
      "version": "6.3.0",
      "publishedAt": "2026-12-12T12:19:04Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.3.0/ViaFabricPlusPeaks-6.3.0.jar",
      "sha256": "1af38f125c40320e8d1dbca39c71b898d0346f6812ed483135e6134a9ada19eb"
    },
    {
      "minecraft": "26.3",
      "version": "6.2.0",
      "publishedAt": "2026-12-03T23:28:38Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.2.0/ViaFabricPlusPeaks-6.2.0.jar",
      "sha256": "aaff8dc326efea9548c42c7a21e0dd3860708f0cfc5595a883c9cf6e5360128e"
    },
    {
      "minecraft": "26.3",
      "version": "6.1.0",
      "publishedAt": "2026-11-30T23:39:09Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.1.0/ViaFabricPlusPeaks-6.1.0.jar",
      "sha256": "008fc05d83d7a94abd07b9ced05d491d03c03b938da6c08ebfbdac7a46a16ee7"
    },
    {
      "minecraft": "26.3",
      "version": "6.0.1",
      "publishedAt": "2026-11-30T23:19:24Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.0.1/ViaFabricPlusPeaks-6.0.1.jar",
      "sha256": "00ae6689a566b7c17a1593f8a30fe533e1d7551c1af6158a3017fe6fd19c1ee8"
    },
    {
      "minecraft": "26.3",
      "version": "6.0.0",
      "publishedAt": "2026-11-27T17:18:36Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.0.0/ViaFabricPlusPeaks-6.0.0.jar",
      "sha256": "13dcde8ad5916dfc54c956fd949e662b8855e7a5ac9f80a4a72deed0983990ab"
    },
    {
      "minecraft": "26.3",
      "version": "6.0.0-beta.4",
      "publishedAt": "2026-11-26T21:46:47Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/6.0.0-beta.4/ViaFabricPlusPeaks-6.0.0-beta.4.jar",
      "sha256": "65c5ffce5590acf5c5a410de9ebb07ca8403ef44f2b0810aed96dc75368f85ab"
    },
    {
      "minecraft": "26.3",
      "version": "5.6.10",
      "publishedAt": "2026-11-14T22:26:39Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/5.6.10/ViaFabricPlusPeaks-5.6.10.jar",
      "sha256": "5e4696aa79a8b39f09a5641f1688f6760e986b10960544ff52e27343cc54ebc3"
    },
    {
      "minecraft": "26.3",
      "version": "5.6.8",
      "publishedAt": "2026-11-14T21:11:50Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/5.6.8/ViaFabricPlusPeaks-5.6.8.jar",
      "sha256": "8d8a3caed5ee72ab1d0b21d399879b82196e4623af3ec54f4cd1b43c034376be"
    },
    {
      "minecraft": "26.3",
      "version": "5.6.7",
      "publishedAt": "2026-11-14T18:09:21Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/5.6.7/ViaFabricPlusPeaks-5.6.7.jar",
      "sha256": "ae6d807407c50fdcd72686a4447b2616bde17cb1efa36ebd6775281df533cb26"
    },
    {
      "minecraft": "26.3",
      "version": "5.2.6",
      "publishedAt": "2026-11-14T16:41:29Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/5.2.6/ViaFabricPlusPeaks-5.2.6.jar",
      "sha256": "376d84cb15f409c2683da3bbcc3fda7a5ecd64a367c1307b481bdf3f679a9ca1"
    },
    {
      "minecraft": "26.3",
      "version": "5.2.5",
      "publishedAt": "2026-11-14T14:56:51Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/5.2.5/ViaFabricPlusPeaks-5.2.5.jar",
      "sha256": "d03e8736ec999e6aa4a3fecd37670ff5f210ad1f18a97cd75aebcac3d00e9a8a"
    },
    {
      "minecraft": "26.3",
      "version": "5.2",
      "publishedAt": "2026-11-14T14:00:33Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/5.2/ViaFabricPlusPeaks-5.2.jar",
      "sha256": "2b0294c8f17ca8d0291c432482960620b5946916bc2385ae72af8475ee7a05c6"
    },
    {
      "minecraft": "26.3",
      "version": "5.1.3-peaks.1",
      "publishedAt": "2026-11-12T20:16:58Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/5.1.3-peaks.1/ViaFabricPlusPeaks-5.1.3-peaks.1.jar",
      "sha256": "ed795a7f41d5ce9275477ade28f64f526e2c33d9617808fac360c68d183cd9a5"
    },
    {
      "minecraft": "26.3",
      "version": "5.1.3",
      "publishedAt": "2026-11-11T23:38:57Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/5.1.3/ViaFabricPlusPeaks-5.1.3.jar",
      "sha256": "2ea5dd7d4ccbfac26e7082120ce6a8e8eb2fc5bb8fa4db8558eaa8814445afc6"
    },
    {
      "minecraft": "26.2",
      "version": "4.8.6",
      "publishedAt": "2026-09-10T18:11:12Z",
      "url": "https://github.com/Peaks2000/ViaFabricPlusPeaks/releases/download/4.8.6/ViaFabricPlusPeaks-4.8.6.jar",
      "sha256": "c15fdb1a3ac98e59a7bab4a9c22dda4526218c71c280e2fc43d8401e56e01e5c"
    }
  ]
}
```
