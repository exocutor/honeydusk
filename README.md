<p align="center"><img src="docs/art/banner.png" width="1000" alt="Honeydusk. A faster renderer. A sweeter world."></p>

<p align="center">
  <b>A renderer for Minecraft that outruns Sodium, with more than eighty visual effects on top.</b>
</p>

<p align="center">
  <a href="https://github.com/exocutor/honeydusk/releases">Download</a> · <a href="#install">Install</a>
</p>

<h3 align="center"><a href="https://youtu.be/HzcXd_G2Jro"><b>Click to watch the trailer</b></a></h3>

<p align="center"><a href="https://youtu.be/HzcXd_G2Jro"><img src="docs/trailer.jpg" width="1000" alt="Watch the trailer of Honeydusk 1.2 on YouTube"></a></p>

Drop in one mod and the world looks different: clouds in layers, a real night sky, shadows from the sun, rain in gusts,
leaves on the wind. And you still get more frames than the game without mods.

Every effect has its own switch. F8 takes away everything that changes the look of the world at once.

<p align="center"><img src="docs/menu.jpg" width="1000" alt="The mod's menu: four looks and cards of effects with pictures"></p>

<p align="center"><img src="docs/art/head-new.png" width="760" alt="New in 1.2"></p>

<table>
  <tr>
    <td width="50%"><img src="docs/storm.jpg" alt="Lightning strikes beside the players"></td>
    <td width="50%"><b>Storms</b><br>Clouds roll in from the edge of the sky, rain comes in gusts and runs off roofs. Drops land differently on earth, leaves and water.</td>
  </tr>
  <tr>
    <td width="50%"><b>Water</b><br>Jump in and a crown of spray rises around you. Then it falls, and foam spreads over the water.</td>
    <td width="50%"><img src="docs/splash.jpg" alt="A crown of spray under a cliff"></td>
  </tr>
  <tr>
    <td width="50%"><img src="docs/end.jpg" alt="Violet clouds and stars over an island of the End"></td>
    <td width="50%"><b>The sky of the End</b><br>Clouds, stars, and flashes that light the clouds from inside.</td>
  </tr>
  <tr>
    <td width="50%"><b>Sun shadows</b><br>They follow the sun all day, and the moon leaves faint ones at night. Integrated graphics pay about a quarter of their frames for them, so only the Cinema look turns them on.</td>
    <td width="50%"><img src="docs/shadows.jpg" alt="Long shadows of players at sunrise"></td>
  </tr>
  <tr>
    <td width="50%"><img src="docs/hands.jpg" alt="A block bursts into bits under a plate with its name"></td>
    <td width="50%"><b>Plates and bits</b><br>See what you are looking at and which tool breaks it, what you picked up, how long your armour and effects will last. A broken block bursts into bits of its own texture, and so do mobs.</td>
  </tr>
  <tr>
    <td width="50%"><b>Tooltips in the inventory</b><br>Point at a map, food or a shulker box and see what is in it.</td>
    <td width="50%"><img src="docs/bags.jpg" alt="A map opens right in the tooltip"></td>
  </tr>
  <tr>
    <td width="50%"><img src="docs/photo.jpg" alt="Photo mode: the spray and the jump hang in the air"></td>
    <td width="50%"><b>Photo mode, F7</b><br>The world stops and the camera flies free. Change the hour, the weather, the filter, the frame and the pose.</td>
  </tr>
</table>

Also in 1.2:

- light from a torch in the hand glides along with the player instead of stepping from block to block
- doors and trapdoors swing on their hinges, lanterns sway, moths gather round them at night
- after a teleport the land around you is there in a second, it took almost two before
- the menu has a search on Ctrl+F, and a card under the pointer shows its effect in motion
- `/honeydusk measure` tells how many milliseconds each effect costs on your own PC

Some of this is off at first, so have a look in the menu.

<p align="center"><img src="docs/art/head-fast.png" width="760" alt="How fast"></p>

<h3 align="center">VULKAN + HIDDEN LAND = UP TO 3.8 TIMES THE FPS (26.2+)</h3>

In Video Settings set Graphics API to Vulkan and restart the game, then turn on Hidden land on the Renderer page. From
26.4 on the game starts with Vulkan by itself. This is 26.4.1 at 32 chunks on Intel UHD 770 with the visuals off:

| | Hidden land off | Hidden land on |
|---|---|---|
| Town | 89 fps | 338 fps |
| Forest | 163 fps | 336 fps |
| Open land | 161 fps | 377 fps |

The farther you see, the more you gain. At 12 chunks the town still runs twice as fast, and in a cave nothing changes.

<p align="center"><img src="docs/art/chart-race.png" width="1000" alt="Frames per second on Intel UHD 770: Minecraft 191, Honeydusk 1.1 in the Pretty look 217, Honeydusk 1.2 in the Pretty look 265"></p>

That is integrated graphics. Against Sodium on an RTX 3050 it goes like this:

<p align="center"><img src="docs/art/chart-distance.png" width="1000" alt="Frames per second by view distance: Sodium 728, 545, 430, 263. Honeydusk with visuals off 857, 768, 663, 472. Honeydusk in the Pretty look 558, 527, 471, 368"></p>

With the visuals off Honeydusk leads at every distance. With them on it passes Sodium from 16 chunks up, and at 8 and 12
Sodium is faster. The chart was measured on version 1.0.

Where the speed comes from:

- land goes to the graphics card in big batches, and while the camera looks the same way the last list is reused
- what you cannot see is not drawn: caves under your feet, land behind a hill, back faces, the insides of far trees
- mobs, chests, signs and frames that nothing happens to are not worked out again every frame
- shaders are built while the game starts, so an effect does not stutter when it first shows

<p align="center"><img src="docs/art/head-visuals.png" width="760" alt="Sweet Visuals"></p>

<p align="center"><img src="docs/art/cards.png" width="1000" alt="Fifteen cards of effects from the menu: cloud layers, aurora, starry sky, shooting stars, coloured light, dynamic lights, bloom, light shafts, underwater light, waterfall foam, falling leaves, fireflies, swaying lanterns, soft glint, glinting ores"></p>

That is what the effects are called in the game. The easiest start is a look: Speed, Balanced, Pretty or Cinema. It sets
the switches for you, and from there you change what you like. The Tuning page has 33 sliders, from the number of cloud
layers to the speed of doors.

<table>
  <tr>
    <td width="50%"><img src="docs/aurora.jpg" alt="Flying under the aurora"></td>
    <td width="50%"><img src="docs/savanna.jpg" alt="Sunset in the savanna"></td>
  </tr>
  <tr>
    <td width="50%"><img src="docs/cherry.jpg" alt="A cherry grove at noon"></td>
    <td width="50%"><img src="docs/city.jpg" alt="Flying to an End ship"></td>
  </tr>
</table>

<p align="center"><img src="docs/art/head-packs.png" width="760" alt="Shader packs"></p>

<p align="center"><img src="docs/packs.jpg" width="1000" alt="Complementary Unbound on Honeydusk's renderer"></p>

Honeydusk can run shader packs made for Iris and OptiFine, and needs neither Iris nor Sodium for it. Turn the support on
on the Shader packs page, restart the game, put a pack into `shaderpacks` and pick it in the list. It takes 26.3 or newer.

This is still unstable. It is built on a fork of [Iris](https://github.com/IrisShaders/Iris) (LGPL-3.0). The Iris team
has nothing to do with it, so report trouble with packs here.

Packs are made by other people and are not part of Sweet Visuals. How many frames one eats depends on the pack and on
your graphics card.

<a id="install"></a>

<p align="center"><img src="docs/art/head-install.png" width="760" alt="Installing"></p>

1. Download the jar for your version of the game. `honeydusk-1.2.0.jar` is for 26.4 and 26.4.1, the others have the
   version in their name, as in `honeydusk-1.2.0+mc26.3.jar`.
2. Put it into the `mods` folder. The same file works on Fabric and on NeoForge.
3. Open Options → Video Settings. That is Honeydusk's menu now.

| | 26.1.2 | 26.2 | 26.3 | 26.4, 26.4.1 |
|---|---|---|---|---|
| Renderer and effects | ✓ | ✓ | ✓ | ✓ |
| Shader packs | | | ✓ | ✓ |

The main version is 26.4, the others are backports. If something is broken, open an
[issue](https://github.com/exocutor/honeydusk/issues).

With Sodium installed, Sodium draws the land and the mobs, and Honeydusk keeps the effects. With Iris, packs are picked in Iris.

<p align="center"><img src="docs/art/head-build.png" width="760" alt="Building"></p>

`build.sh` builds one jar for one version of the game. It needs a JDK, the game's client jar with its libraries, and the libraries of Fabric Loader and NeoForge.

```sh
JAVA_HOME=... MINECRAFT_JAR=... MINECRAFT_LIBRARIES=... FABRIC_LIBRARIES=... NEOFORGE_LIBRARIES=... ./build.sh
GAME_VERSION=26.2 ... ./build.sh
```

The sources are written for 26.4.1, and the folders in `versions/` adapt them to the other versions. The head of `build.sh` has the details.

<p align="center"><img src="docs/art/head-licence.png" width="760" alt="Licence"></p>

<p align="center">
  <a href="LICENSE">LGPL-3.0-only</a><br>
  Put it in a modpack, fork it, take the code apart. Keep your changes to it open.
</p>

<p align="center"><img src="docs/art/pinch-of-ai.png" width="280" alt="Created by humans, with a pinch of AI"></p>

<p align="center">
  <sub>AI experimented with the game here, helped with the backports and helped get shader packs running:<br>
  the library that translates their GLSL and some of the code around it were rewritten with it.</sub>
</p>

<p align="center"><sub>Made by Exocutor</sub></p>
