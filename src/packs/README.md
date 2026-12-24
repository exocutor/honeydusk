# Shader packs in Honeydusk

This folder is a fork of [Iris](https://github.com/IrisShaders/Iris) 1.12.3. It runs OptiFine and Iris shader packs with
Honeydusk's own terrain renderer. It is unstable, and it is not made, supported or endorsed by the Iris team. Please bring
its problems to Honeydusk and never to them.

It is part of the jars for 26.3, 26.4 and 26.4.1 and does nothing until "Shader packs" is turned on in Honeydusk's settings
and the game is restarted. It also stays out of the way when Iris or Sodium is installed.

## What it is made of

| Part | From | Licence |
|---|---|---|
| `honeydusk.packs.iris` | Iris by coderbot, IMS212 and the [Iris contributors](https://github.com/IrisShaders/Iris/graphs/contributors) | LGPL-3.0-only |
| `JcppProcessor` and `PropertiesPreprocessor` in it | after GlShader in [Canvas](https://github.com/grondag/canvas) by grondag | LGPL-3.0 |
| `honeydusk.packs.stareval` | the expression parser in Iris by Kroppeb | LGPL-3.0-only |
| `honeydusk.packs.digraph` | de.odysseus.ithaka.digraph by Odysseus Software | Apache-2.0 |
| `honeydusk.packs.glsl`, `honeydusk.packs.land`, `honeydusk.packs.start`, `iris/mixin/land` | Honeydusk | LGPL-3.0-only |
| `honeydusk.packs.lib` | jcpp 1.4.14 | Apache-2.0 |
| `mipmaps/ffx_core.h`, `mipmaps/ffx_spd.h` | FidelityFX SPD by Advanced Micro Devices, the notice stands in the files | MIT |

The text of the Apache-2.0 is in `LICENSE-APACHE`.

What is changed against Iris: it needs no other renderer, and the land is drawn by the game's own terrain pipelines, which
Honeydusk uses. The way corners and faces are read, marked and picked for the shadow map is written for that. The support
for Distant Horizons, the API for other mods, the update check and the key bindings are left out. No code of Sodium is used
here.

## Building

`build.sh` takes this folder in for the versions listed in `games`. `PACKS=0 ./build.sh` leaves it out, and the rest of
Honeydusk is whole without it.
