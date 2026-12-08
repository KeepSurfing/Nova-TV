# Composants tiers du relief des cartes

Ils entrent dans le build quand le fichier du modèle est présent sur la machine qui construit (voir plus bas), et dans
la variante labo `-Pnova.tflite=true`. `-Pnova.tflite=false` construit NOVA sans eux, sans l’effet de relief.

## TensorFlow Lite 2.16.1

- `org.tensorflow:tensorflow-lite` et `tensorflow-lite-api` 2.16.1, depuis Maven Central.
- Licence Apache 2.0, compatible avec la GPLv3 de NOVA : [texte](tensorflow-lite-LICENSE.txt). © The TensorFlow Authors.
- AAR vérifiés le 7 décembre 2026 contre les empreintes SHA-1 publiées : `de6bec83f05a8b68c43333ba30e2aa5a0c728048`
  (6 230 530 octets) et `12775e5f5b11df06890a178993bfab66fae222f7` (23 844 octets).
- Ses bibliothèques arm64 ne sont pas alignées sur 16 Kio (avertissement lint `Aligned16KB`) : sans effet sur la TCL,
  qui est en 32 bits, à revoir avant une distribution pour des appareils à pages de 16 Kio.

## Modèle de profondeur MiDaS v2.1 small, INT8

**Pas dans ce dépôt.** Le build le prend dans `artifacts/models/midas-v2.1-small/` (ou `-Pnova.depthModel=<fichier>`),
vérifie son empreinte et le place dans l’APK sous `assets/depth/`. Un autre fichier arrête le build.

- `midas_v2_1_small_quant.tflite`, conversion publiée par NXP :
  [nxp/midas-v2-imx](https://huggingface.co/nxp/midas-v2-imx), commit `ed12c843c670641e2a203e4565d12234734d5880`,
  dossier `assets/quantized_tflite_model`.
- 17 779 248 octets, SHA-256 `a8e71bf6201e5f4af9ef236282672dcb3fc3dd4e4c3d3c22f3786fb919f00a27`. NOVA ne charge que ce
  fichier exact.
- Licence MIT : [texte](midas-LICENSE.txt). Modèle d’origine : [isl-org/MiDaS](https://github.com/isl-org/MiDaS),
  © 2019 Intel ISL.
- La fiche NXP annonce RGB et son script lit en BGR. NOVA suit le MiDaS d’origine : **RGB**, valeurs de 0 à 1, sans
  moyenne ni écart type.

Distribuer un APK qui les contient demande de joindre cette notice, les deux licences et les sources de NOVA.
