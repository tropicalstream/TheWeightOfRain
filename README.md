# The Weight of Rain

A story tour of the galaxy for RayNeo X3 Pro glasses, and the sequel to AstraX3Tour. By gomie.

**[Watch the trailer](film/trailer/The%20Weight%20of%20Rain%20-%20trailer%202.mp4)** (96 seconds, with sound)

Forty-one dark objects are falling toward Earth. Six people leave from a ship built in secret under the North Sea to find out who sent them, and why. You are the ambassador.

Thirteen chapters, five side journeys, three endings.

Between tasks there is always time to sit back and look: at least 14 seconds, with a note on what is in the window. A quiet voyage with three views follows every side journey. Tap to move on sooner. While you look, the machines and creatures out there look after one another: a tug tows a ship that is not hers, three Keepers stand in the way of a flare, a convoy stops for a mother and her young.

Two of those places are staged second by second in `Scene.kt`: `road()` opens the Rail (the gate goes dark, its lamps come up horn by horn, the thread strikes, the dark tears, and the Opus flies in), and `Tending` runs the Keepers, who carry plates to one another, weld them on with their tending arms, then change places and are mended in turn. `WorkTest` checks both. `Lives.kt` does the same for everyone else, and each people moves the way it thinks: the Choir's young lie against whoever is hurt and play once she is well, boats give way to one another in the Wayport, the Chart draws every road before you take one, the orchard leans toward you, Ashe and Oru bow and leave each other parcels, Passenger Nine's two boats mirror each other exactly, the house keeps its rounds, the Tidelands hand their lamps along, and everyone goes the long way round the quiet barge except one. Bodies bend in `gl/bend.glsl`, one gait for each kind; parts that move on their own are spin groups in the forge, set through `Obj.limbs`. `LivesTest` fails if any of these places stands still. `python tools/score.py PIANO_DIR fx:rend` remakes the sound of the tear on its own.

The journey opens with a short film: the evening news, and a rooftop. The world has been told to expect forty-one shooting stars, and one student is counting the stars that go out. The film ends with a first look at the Opus. Double tap to skip it, or triple tap to pause it and open the menu.

## Install

Download [TheWeightOfRain.apk](https://github.com/tropicalstream/TheWeightOfRain/releases/latest/download/TheWeightOfRain.apk) (180 MB). Turn on USB debugging on the glasses, connect them to a computer with `adb`, then run:

```bash
adb install -r TheWeightOfRain.apk
```

## Play

| Do this | To do this |
|---|---|
| Turn your head | Look, aim, steer |
| Slide on the right temple | Choose, turn a ship round, tune, throttle |
| Tap | Select, read a part, act |
| Tilt your head | Peel a hull back, layer by layer, or roll the ship |
| Nod / shake | Say yes / stay silent |
| Double tap | Go back, or pause. In the middle of a task: ask for arrows, then for the answer |
| Triple tap | Open the menu: replay, save, help, settings, quit |
| Tap the left temple | Ask the crew to explain the task |

No step needs a vertical slide or a long press. Nothing can be failed so badly that the story stops. After each failed attempt, or a long wait, the crew explain a little more of the science, but nothing points at the answer until you ask. Once you have had a fair try (20 seconds, or two failed attempts), a double tap brings arrows. They start faint and grow plainer with each further failed attempt. Nobody says the same explanation twice unless you ask to hear it all again.

Double tap once more and the crew say the answer and carry it out while you watch, then the story goes on. Tap to cut that short, or double tap to take the controls back.

The menu opens with a triple tap anywhere. It can replay the task or the chapter, save, point the way, explain or solve the task, straighten the view, open the settings, leave for the title, or quit. The game also saves by itself after every task and choice.

Each part of each ship has a name and a job. Some parts carry a *trace*. Three traces open a question in the Casebook, and a solved question gives you new things to say.

## Build

```bash
./gradlew --offline assembleDebug
```

```bash
tools/glasses.sh install
```

Needs JDK 17 and Android SDK 35. The RayNeo SDK is not included here. Get `MercuryAndroidSDK-v0.2.2-20250717110238_48b655b3.aar` from RayNeo and put it in `app/libs` first. The first build also needs the network, so leave out `--offline`.

## Check

| Command | What it does |
|---|---|
| `tools/test.sh` | Runs the tests. An automated player finishes the whole game using only head, horizontal slide and tap. |
| `tools/tour.py out.jpg scene[:shot[:at]] chapter/act@secs` | Photographs scenes and interactions on the glasses |
| `tools/walk.py out.jpg x r t w2 p` | Uses the menus with real taps and slides, and photographs them |
| `tools/perf.sh scene ...` | Measures frame rate per scene |
| `tools/listen.py` | Checks every sound for silence, clipping and level |

`tour.py`, `walk.py` and `listen.py` need Python with Pillow, and `listen.py` also needs numpy and ffmpeg.

## Where things are

| Path | Contents |
|---|---|
| `app/src/main/assets/story.txt` | The whole script: scenes, lines, choices, mysteries |
| `app/src/main/assets/codex.txt` | Every part any model may contain, and what it does. The forge refuses geometry that is not listed here. |
| `Game.kt`, `Acts.kt`, `Story.kt`, `Scene.kt` | The game. No Android code, so it can be tested on a computer. |
| `Painter.kt`, `assets/gl` | The renderer |
| `Projector.kt`, `assets/film` | Plays the opening film, in step with the game's clock |
| `film/intro` | How the opening film was made: stills, clips and cut |
| `Controls.kt`, `Audio.kt` | Head, temples and spatial sound |
| `tools/forge` | Builds the ships, sets (Blender) and people (MakeHuman data) |
| `tools/voice.py`, `tools/score.py` | Record the voices, and compose the score and effects |

If you change a spoken line, change it in `tools/acting.txt` too, then run `tools/voice.py all`. A test fails while any line has no recording.

`tools/acting.txt` says how every line is performed, and `tools/voices.json` lists the voices. `tools/voice.py` records each line three times with Fish Audio and keeps the best take. It needs:

- a Fish Audio key, in the Mac's keychain (service `fish-audio`) or in `FISH_API_KEY`
- `whisper-cli`, with `ggml-small.bin` and `ggml-turbo.bin` in the folder named by `WHISPER_DIR`

## The film

The finished film (2.4 GB), its takes and the raw voice recordings are too large for this repository. The scripts that made them are here.

`film/Someone in the Garden.mp4` is a 28-minute film made from the game (3440×1440, 30 fps). It gives away every ending.

The ones who tend ask for a year to think of a question. The film is that year: ten chapters, each one question the journey asks, told by them.

Every picture is the game running on the glasses, played by the automated player from a shot list. Titles, narration captions and the edit were added afterwards.

| Step | Command |
|---|---|
| Rehearse the shot list on the computer | `tools/test.sh` (writes the logs to `app/build/takes`) |
| Film takes on the glasses | `tools/film_shoot.sh all`, then `tools/film_fetch.sh` |
| Finish the narration | `tools/voice.py narrate`, once `tools/voice.py` has recorded it |
| Check the cut for clashes | `tools/film_edit.py plan` |
| Render it | `tools/film_edit.py all` |

The takes are kept in `film/takes` (about 8 GB). The trailer is cut from them too.

`film/shots.txt` is the shot list, `film/narration.txt` the narration, and `film/cut.py` the cut. The editor needs Python with numpy, scipy, soundfile and Pillow, and ffmpeg on a Mac.

## The opening film

`assets/film/opening.mp4` is 100 seconds long, 640×360 at 24 fps, and silent. The game plays the recorded voices, the music, the subtitles and the headlines over it, so they pause and stop together with the picture.

In `story.txt` the film is a `reel` block. Each `at` line is something the game does at that second. After `old` comes the same scene played by the game itself. It is used if the film is missing or cannot be decoded, and it takes over from the last spoken line if the film breaks halfway.

| Step | Command |
|---|---|
| Place the voice lines for the video model | `film/intro/lines.sh` |
| Find where the lips are in a clip | `film/intro/lips.py clip.wav recording.wav` (both 16 kHz mono) |
| Cut the film into the game | `film/intro/make.py --check sheet.jpg` |

If you move a cut in `make.py`, move the times in `story.txt` too. `make.py` and `lips.py` need Python with numpy, and `make.py` also needs Pillow and ffmpeg.

## The trailer

`film/trailer/The Weight of Rain - trailer 2.mp4` is the current one, 96 seconds long (1920×1080, 30 fps). It keeps only the rooftop and the asteroids from the opening film. The rest is the game: the Opus and Zuri, the drying Earth, the road opening, and each people moving. It ends on a question.

`film/trailer/trailer2.py out.mp4` cuts it and `film/trailer/music2.py` composes its score. `film/trailer/shots.txt` lists its takes, except the black hole at the end, which is in `film/shots.txt`.

The first trailer, `film/trailer/The Weight of Rain - trailer.mp4`, is 98 seconds long (1920×1080, 30 fps). It tells the opening up to Zuri's introduction, then shows 27.5 seconds of other scenes and the title card.

`film/trailer/trailer.py out.mp4` cuts it from the opening film's clips and `film/takes`. `film/trailer/music.py` composes its score on the instruments in `tools/score.py`. Both work to the same beat: 120 a minute, with a downbeat on every even second. The words on the title card are at the top of `trailer.py`. It needs Python with numpy, scipy, soundfile and Pillow, and ffmpeg on a Mac.

## A drying world

Before the Opus leaves home, the crew cut a block out of the Earth's skin and read it (`act inspect survey`, model `strata`). It comes back at the end: the ones who tend saw a real drought, and never saw who was causing it. The science is James Hansen's, except where it says otherwise.

| In the ground | What it says | Source |
|---|---|---|
| Reefs that climbed | Late in the last warm age, about 120,000 years ago, the sea rose several metres, within a century by Hansen's reading | [Hansen et al. 2025](https://doi.org/10.1080/00139157.2025.2434494), citing Blanchon et al. 2009 |
| Ice in a hole | West Antarctica's ice sits on rock far below the sea. It is the likely source of that rise | Hansen et al. 2025; [2016](https://acp.copernicus.org/articles/16/3761/2016/) |
| Old rain | Gases dissolved in ice age groundwater show the land was about 6 °C colder. Hansen takes this as support for 4 to 5 °C of warming for doubled carbon dioxide | Seltzer et al. 2021, discussed in Hansen et al. 2025 and [2023](https://academic.oup.com/oocc/article/3/1/kgad008/7335889) |
| The sea's diary | Seafloor mud records the Atlantic's great current stopping at the end of that warm age | Hansen et al. 2025, citing Irvali et al. 2016 |
| A darker Earth | The share of sunlight sent back to space has fallen by about 0.5% of all that arrives, since 2010 | Hansen et al. 2025, from the CERES satellites |
| Emptied ground | Water pumped from 1993 to 2010 shifted the Earth's axis by about 80 cm | [Seo et al. 2023](https://agupubs.onlinelibrary.wiley.com/doi/10.1029/2023GL103509), not Hansen |

Hansen's estimate of warming is higher than the central one of the Intergovernmental Panel on Climate Change (3 °C), and many colleagues dispute it, and how soon the ice and the Atlantic current could go. The storm rocks on Eleuthera are [disputed too](https://www.pnas.org/doi/full/10.1073/pnas.1712433114). The game says so. The 203 days without rain, the jingle and the crew's family wells are invented.

## Real and invented

These notes also appear on the chapter cards.

- **BY ALL MEANS, LOOK UP** (Earth, the evening news). Something dark gives itself away when it passes in front of a star. It is called an occultation, and amateurs with small telescopes really do time them.
- **THE FIFTY-SIXTH WORK** (Halite Station, 1,100 metres under the North Sea). Real laboratories hide from cosmic rays in salt mines like this one. Halite Station is invented.
- **DARK ICE** (Object One, 2.1 million kilometres from home). Dark comets are real: small bodies that accelerate like comets but show no tail. Their cause is still debated.
- **THE YARD AT CERES** (Ceres Yard, main belt, 2.8 AU). Ceres has salty water under its crust, and gravity one thirty-sixth of Earth's. The shipyard is invented.
- **THE RAIL** (Saturn, inside the Cassini Division). The Cassini Division is a real 4,700 km gap in the rings. The Rail is speculation: a fold that shortens the road instead of speeding the traveller.
- **THOSE WHO KEEP** (Proxima Centauri, 4.24 light years). Proxima is a flare star. Its flares can brighten it a hundredfold in ultraviolet within seconds.
- **SEVENFOLD** (The Wayport, TRAPPIST-1, 40.7 light years). Seven rocky worlds circle this star in a resonant chain. Their orbits keep time with each other like a chord.
- **THE ONE WHO SINGS** (Orion Nebula, 1,344 light years). New stars here are wrapped in discs of gas and dust that will become planets. Hubble has photographed over 150 of them.
- **SECOND EARTH** (Kepler-442 b, about 1,200 light years). Kepler-442 b is real, about 1.3 times Earth's width, and in its star's habitable zone. Its air and seas are invented here.
- **THE LIGHTHOUSE** (The Crab Pulsar, 6,500 light years). The Crab Pulsar is a city-sized ball of neutrons that turns thirty times a second. Its supernova was recorded in the year 1054.
- **THE SECOND DAWN** (Eta Carinae, about 7,500 light years). Eta Carinae threw off ten Suns' worth of gas in the 1840s and survived. It may go supernova tomorrow, or in a hundred thousand years.
- **THE ONES WHO TEND** (Sagittarius A*, 26,700 light years). Four million Suns in a space smaller than Mercury's orbit. Near a black hole, time runs slow. The size of the slowdown here is dramatised.
- **THE WEIGHT OF RAIN** (Home). Mars once had rivers. Its ancient channels, deltas and lake beds are still there, waiting.
- **THE POLITE WAR** (Twin habitats of Ashe and Oru, TRAPPIST-1 e). TRAPPIST-1 e receives about two thirds of the starlight that Earth does.
- **THE HOUSE THAT KEEPS** (A lone habitat above Proxima b). Proxima b is at least 1.07 Earth masses and circles its star every 11.2 days. Nobody knows whether it has air.
- **PASSENGER NINE** (The liner Halcyon, Wayport roads). The question is real philosophy. If every plank of a ship is replaced, is it the same ship?
- **THE GIFT OF NAMES** (Tidelands of Oru Minor, TRAPPIST-1 f). On a tide-locked world, one side always faces the star. People might live in the band of endless dusk between.
- **THE QUIET BARGE** (Quarantine anchorage, Ceres). Quarantine comes from the Venetian for forty days, the time that ships once waited at anchor.

## Credits

- Voices in the game: synthetic, made with Fish Audio S3 Pro, using voices designed from written descriptions. The film still has the earlier voices, made with Kokoro v1.0 (Apache 2.0). No real person's voice was copied.
- Opening film: pictures generated with Seedance 2.6 through HeyGen, from stills of the game's own ship. The presenters and Pia are invented people.
- Piano: Salamander Grand V3 by Alexander Holm, CC BY 3.0
- Planet maps: Solar System Scope, CC BY 4.0
- Nebula images: NASA, ESA, STScI
- Fornax A and Abell 3128: Roman Space Telescope, NASA, STScI, Caltech/IPAC. No endorsement is implied.
- Faces: built on MakeHuman base meshes, CC0
- Glasses support: RayNeo Mercury SDK

The crew are original characters. They nod to the archetypes of classic science fiction, but use no names, likenesses or lines from it.
