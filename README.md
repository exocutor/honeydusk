<p align="center"><img src="docs/art/banner.png" width="1000" alt="Honeydusk — a faster renderer, a sweeter world"></p>

<p align="center">
  <b>A Minecraft renderer that runs faster than Sodium, with sixty-odd small visual effects on top, in one mod.</b>
</p>

<p align="center">
  <a href="https://www.youtube.com/watch?v=SkVdB7stw6c">Watch the trailer</a> · <a href="README.ru.md">Русский</a>
</p>

<p align="center"><img src="docs/art/divider.png" width="640" alt=""></p>

The renderer draws the land in fewer, bigger batches and skips what the camera cannot see: hidden faces, leaves, caves.
What it worked out for one frame it keeps for the next.

The effects are called Sweet Visuals. Clouds in layers, a real night sky, fog that knows its biome, coloured light,
falling leaves, foam under waterfalls. Each one has its own switch in the settings, with a small picture of what it
does. F8 turns all of them off at once when you only want frames.

<p align="center"><img src="docs/menu.png" width="1000" alt="The settings screen: every effect is a card with a small picture of what it does"></p>

> [!NOTE]
> The main version is the latest one, 26.3 and up. For comfortable play use that.
> The builds for 26.1 and 26.2 are backports with the same features. The
> backporting and some of the art were done by AI, so if something is broken there, please open an issue.

<p align="center"><img src="docs/art/head-new.png" width="760" alt="What's new in 1.1"></p>

- **A new settings screen.** Pastel plates on a dark ground. Every page has its own colour, each group of effects
  stands under a honey heading, and what a card does comes up beside it when you point at it.
- **Flowing cape.** A cape hangs in strips that follow one another. It bends as you run, ripples in the wind of it
  and swings after you when you stop.
- **Things at rest.** A dropped thing stops turning when it lands. A flat one tips over onto its face, a block stands
  on its base.
- **Sway.** A slider on the Tuning page for how far grass, flowers and leaves move in the wind, from still to three
  times as far.
- **Keys you can see.** When F8 or Cat's eyes (G) flips a switch, a small plate drops in at the top of the screen and
  the switch flips on it.

<p align="center"><img src="docs/art/divider.png" width="640" alt=""></p>

<p align="center"><img src="docs/art/head-fast.png" width="760" alt="How fast"></p>

The more there is to draw, the further ahead of Sodium Honeydusk gets.

<p align="center"><img src="docs/art/chart-distance.png" width="1000" alt="Frames per second by view distance: Sodium 728, 545, 430, 263. Honeydusk with visuals off 857, 768, 663, 472. Honeydusk in the Pretty look 558, 527, 471, 368"></p>

With the visuals off Honeydusk leads at every distance: by 18% at 8 chunks, by 80% at 24. The Pretty look (shaders,
clouds, light and the rest) costs the same slice of every frame, so on a short view it is behind Sodium, and from 16
chunks up it is ahead.

Scenes that fill the frame with other things go the same way:

<p align="center"><img src="docs/art/chart-scenes.png" width="1000" alt="Frames per second at 16 chunks, Sodium against Honeydusk with visuals off and in the Pretty look: a crowd of 512 creatures 83, 164, 129, a field of chests 332, 562, 418, flying over new land 440, 626, 438, a herd of 512 animals 67, 90, 68, 256 armed mobs 33, 36, 34"></p>

<sub>Minecraft 26.3, 1920×1080, a birch forest at noon, RTX 3050. The numbers come from the game's own frame times with nothing else running, one run each. On another machine and in another world they will be different. The settings screen shows the frame rate live, and F3 lists what Honeydusk drew in the current frame.</sub>

<p align="center"><img src="docs/art/head-why.png" width="760" alt="What makes it fast"></p>

- Sections of land that share a buffer go to the graphics card together. A frame that looks at the same land as the
  last one reuses its whole list of draws.
- Faces you cannot see are not drawn: the backs of sections, the insides of leaf canopies far away, small details that
  would cover less than a few pixels.
- Caves under your feet and land behind a hill are not drawn either, nor the creatures in them. The sight lines for this
  are traced against the ground on a worker thread.
- A cow that has not moved is not posed again every frame. The same goes for every other creature.
- Shaders are made ready while the game loads, not the first time an effect shows.

<p align="center"><img src="docs/art/divider.png" width="640" alt=""></p>

<p align="center"><img src="docs/art/head-visuals.png" width="760" alt="Sweet Visuals"></p>

There are four looks: Speed, Balanced, Pretty and Cinema. Each sets every switch at once, and after that any switch can still be flipped by hand.

<p align="center"><img src="docs/art/cards.png" width="1000" alt="Fifteen of the effects as the settings screen shows them: cloud layers, aurora, starry sky, biome atmosphere, coloured light, dynamic lights, bloom, light shafts, waterfall foam, boat wake, falling leaves, fireflies, shooting stars, Nether mist, glinting ores"></p>

There is more than fits on the picture:

- **Sky and weather.** Cloud layers with a fine stroke, cloud shadows, sky glow, shooting stars, aurora, morning mist,
  slanted rain, lightning flashes, sandstorms.
- **Shaders.** A fast pipeline for weak graphics cards and a full one: bloom, light shafts, ambient occlusion, colour
  grading, underwater light, heat haze, edge smoothing, depth of field.
- **Light.** Held torches light the way, lamps colour what they shine on, ores glint, fireflies, lava bubbles, portal
  and End motes.
- **Nature.** Biome air and tints, plants and leaves in the wind, falling leaves and petals, leaf litter, shore lines,
  murky swamp water, ripples, splashes, boat wake, waterfall foam, cave dust, Nether mist.
- **Interface.** Items that answer the hand in an inventory, a peek inside shulker boxes, chat lines that slide, pop
  or type themselves in, and a pointer of the mod's own with a trail and sounds. The chat and the pointer are off
  until you switch them on.
- **Extras.** The second layer of skins in relief, chest lids that swing, zoom, a menu panorama.

<p align="center"><img src="docs/art/head-looks.png" width="760" alt="In the game"></p>

<table>
  <tr>
    <td width="50%" align="center"><img src="docs/dusk.jpg" alt="Dusk over the forest: cloud layers, sky glow, the first stars"><br><sub>Dusk over the forest: cloud layers, sky glow, the first stars</sub></td>
    <td width="50%" align="center"><img src="docs/aurora.jpg" alt="Aurora and a starry sky"><br><sub>Aurora and a starry sky</sub></td>
  </tr>
  <tr>
    <td width="50%" align="center"><img src="docs/clouds.jpg" alt="Three layers of clouds at noon"><br><sub>Three layers of clouds at noon</sub></td>
    <td width="50%" align="center"><img src="docs/lamps.jpg" alt="Lanterns in the night forest"><br><sub>Lanterns in the night forest</sub></td>
  </tr>
</table>

<p align="center"><img src="docs/art/divider.png" width="640" alt=""></p>

<p align="center"><img src="docs/art/head-tuning.png" width="760" alt="Tuning"></p>

Some effects need more than a switch. The Tuning page has sliders for them: how many cloud layers there are and how
fast they drift, how strong the bloom and the light shafts are. One button puts everything back as the mod comes, and
the right mouse button does the same for a single slider.

<p align="center"><img src="docs/tuning.png" width="1000" alt="The Tuning page: sliders for cloud layers, cloud speed, bloom and more, and a Reset button"></p>

<p align="center"><img src="docs/art/head-install.png" width="760" alt="Installing"></p>

1. Take the jar for your version of the game from the releases. `honeydusk-1.1.0.jar` is for 26.3, the others name
   their version, as in `honeydusk-1.1.0+mc26.2.jar`.
2. Drop it into `mods`. Every build runs on Fabric and on NeoForge.
3. Open Options → Video Settings. That is Honeydusk's screen now, and the game's own options are on its first two
   pages.

Honeydusk draws the land itself, so it does not run together with Sodium.

Settings live in `config/honeydusk.properties`.

| | 26.1.2 | 26.2 | 26.3 |
|---|---|---|---|
| Fabric | ✓ | ✓ | ✓ |
| NeoForge | ✓ | ✓ | ✓ |

All three have the whole of Honeydusk: the terrain renderer and every effect. The speed figures above were measured on 26.3.

<p align="center"><img src="docs/art/head-next.png" width="760" alt="What is next"></p>

- Support for Iris shader packs.
- Sliders on the Tuning page for the rest of the effects.

<p align="center"><img src="docs/art/head-build.png" width="760" alt="Building"></p>

`build.sh` builds one jar for one version of the game and needs nothing but a JDK, the game's client jar with its libraries, and the libraries of Fabric Loader and NeoForge.

```sh
JAVA_HOME=... MINECRAFT_JAR=... MINECRAFT_LIBRARIES=... FABRIC_LIBRARIES=... NEOFORGE_LIBRARIES=... ./build.sh
GAME_VERSION=26.2 ... ./build.sh
```

The main sources are written against 26.3. Each folder under `versions/` adapts them to another version of the game, and the head of `build.sh` says how.

<p align="center"><img src="docs/art/head-licence.png" width="760" alt="Licence"></p>

<p align="center">
  <a href="LICENSE">LGPL-3.0-only</a><br>
  You can put it in a modpack, fork it and learn from the code. What you change has to stay open.
</p>

<p align="center"><img src="docs/art/divider.png" width="640" alt=""></p>

<p align="center"><sub>Made by Exocutor.</sub></p>

<p align="center"><img src="docs/art/pinch-of-ai.png" width="280" alt="Created by humans, with a pinch of AI"></p>
