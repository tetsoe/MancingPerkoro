# Third-Party Assets

All bundled artwork lives in `app/src/main/assets`. Every PNG is loaded from the APK
at runtime; code only positions, moves, tints and composes images and draws text.
No shapes, gradients, paths or other artwork are drawn in code.

## Asset licenses at a glance

| Where | What | Author / origin | License |
| --- | --- | --- | --- |
| `kit/a1`, `kit/a2`, `kit/a3` | Menus, panels, icons, world tiles, buildings, characters, decorations, effects and badges (458 files, listed by folder below) | UI and map kit supplied for this project; rights stay with the original authors | Included with the project; not covered by the MIT license |
| `art/char_male.png`, `art/char_female.png` | Player character sprites | Hapiel and Open Pixel Project contributors | CC0 1.0 |
| `art/animal_goat.png`, `art/animal_dog.png` | Animal sprites | Hapiel and Open Pixel Project contributors | CC0 1.0 |
| `art/fish_*.png` (9 files) | Fish and sea creature sprites | See fish sections below | CC0 1.0 |
| `art/tree_*.png`, `art/bush_01.png` | Isometric plants | dread-knight / yughues | CC0 1.0 |
| `art/bg_village.png`, `art/bg_room.png` | Background paintings | Hapiel and Open Pixel Project contributors | CC0 1.0 |
| `art/badge_gm.png` | Composed badge: star from `kit/a3/ongame/star.png` with "GM" text added | Project composition of kit asset | Same as kit asset |
| Launcher icon (`res/drawable/ic_launcher_foreground.xml`, `ic_launcher_background.xml`, `mipmap-anydpi-v26`) | App icon | Original to this project | MIT |

## Kit folders (`app/src/main/assets/kit`)

The kit is used for all game UI and world visuals. Code only draws these PNGs.
All rights stay with the original authors of the kit.

| Folder | Contents used |
| --- | --- |
| `kit/a1/effect`, `kit/a1/main` | Chat bubbles (`b_p.png`), title bars and effects |
| `kit/a2/ikon_perintah` | Menu, HUD and panel icons (numbered PNGs, e.g. `001.png`) |
| `kit/a2/perabot_dekorasi_siang` | Ground, water, sand, path, wood, soil, tree, fence and furniture tiles (numbered PNGs) |
| `kit/a2/perabot_dekorasi_variasi` | Alternate furniture and decoration tiles |
| `kit/a2/kebun` | Farm tiles |
| `kit/a3/home` | Shop and house buildings (`19.png`, `7.png`, `8.png`, `9.png`, `20.png`, `13.png`, `11.png`, etc.) |
| `kit/a3/card` | Panel and button cards (`cb.png`, `cb2.png`, etc.) drawn as 9-patch |
| `kit/a3/ongame` | Wood header, star, banner and in-game widgets |
| `kit/a3/bg`, `kit/a3/data` | Backgrounds and decorative sheets |

## OPP 2017 - Sprites, Characters, Objects, Effects

- Author: Hapiel and the Open Pixel Project contributors
- Source: https://opengameart.org/content/opp2017-sprites-characters-objects-effects
- License: CC0 1.0 Universal (the archive includes `license cc0 - public domain.txt`)
  https://creativecommons.org/publicdomain/zero/1.0/
- Files used:
  - `art/char_male.png` (spr_m_native_tallface)
  - `art/char_female.png` (spr_f_ayla)
  - `art/animal_goat.png` (spr_ram)
  - `art/animal_dog.png` (spr_dog)
- Changes: cropped to a 64 px sprite and kept as PNG.

## OPP 2017 - Village and Room

- Author: Hapiel and the Open Pixel Project contributors
- Source: https://opengameart.org/content/opp2017-village-and-room
- License: CC0 1.0 Universal (the archive includes `license cc0 - public domain.txt`)
- Files used:
  - `art/bg_village.png`
  - `art/bg_room.png`
- Changes: cropped and resized to 800x320 for the menu and login background. The village
  and room tiles are not used as a tileset because the world uses the kit tiles; they
  remain in the archive only for reference and are not bundled.

## OPP 2017 - Jungle and Temple set

- Author: Hapiel and the Open Pixel Project contributors
- Source: https://opengameart.org/content/opp2017-jungle-and-temple-set
- License: CC0 1.0 Universal
- Files used: none at this time. The set was reviewed and not bundled.

## LPC House Interior and Decorations

- Author: Reemax (and contributors listed on the page)
- Source: https://opengameart.org/content/lpc-house-interior-and-decorations
- License: CC-BY-SA 3.0
- Files used: none. The set was reviewed but not bundled because of its share-alike
  condition; the house uses the kit tiles and furniture instead.

## Fish sprites

- Author: William.Thompsonj (compilation of public domain clipart; original sources are
  listed in `References.txt` inside the archive)
- Source: https://opengameart.org/content/fish-pack
- License: CC0 1.0 Universal (public domain dedication)
- Files used:
  - `art/fish_tompel.png` (yellow gourami)
  - `art/fish_merah.png` (red aquarium fish)
  - `art/fish_cendro.png` (generic fish)
  - `art/fish_badut.png` (clownfish)
  - `art/fish_todak.png` (side view swordfish)
  - `art/fish_hiu.png` (blue shark)
- Changes: downscaled to a maximum of 128 px on the longest side and reduced to a 128-colour palette.

## Fish Pack (cartoon fish)

- Author: Andrew Tidey (andrewtidey.blogspot.co.uk)
- Source: https://opengameart.org/content/fish-set (file `Fish Pack.zip`, `PNG/Medium`)
- License: CC0 1.0 Universal (stated in `License.txt` inside the archive)
- Files used:
  - `art/fish_guppy.png` (Guppy Medium Normal)
  - `art/fish_ubur.png` (Jellyfish1)
  - `art/fish_gabus.png` (Predator Normal)
- Changes: downscaled to a maximum of 128 px on the longest side and reduced to a 128-colour palette.

## v0.2.1 assets (Godot)

- Top-down tiles and characters: vinish.dev (https://vinish.dev/free-2d-game-assets), CC BY 4.0.
  Grassland top-down tiles, cartoon UI kit, top-down people sprites.
- UI sounds: Kenney (https://kenney.nl/assets/ui-audio), CC0 1.0.

## Free isometric plants pack

- Author: dread-knight (models and textures by yughues, CC0)
- Source: https://opengameart.org/content/free-isometric-plants-pack
- License: CC0 1.0 Universal
- Files used:
  - `art/tree_01.png` (bigtree01)
  - `art/tree_02.png` (bigtree03)
  - `art/bush_01.png` (bush01)
- Changes: downscaled to a maximum of 140 px on the longest side and reduced to a 128-colour palette.