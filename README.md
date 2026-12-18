# AimFIXER (Fabric, Minecraft 1.21.11)

Client-side mod. Join any world and press **K** (rebindable: Options > Controls > Key Binds > Miscellaneous).

1. Enter your current sensitivity (%, as shown in Options > Controls > Mouse Settings) and your mouse DPI.
2. Press **Start aim trainer**. A 6-target warm-up runs, then 5 scored rounds of 12 targets.
3. Each round silently changes your sensitivity (about 0.55x to 1.8x your turning speed, in random order).
   Left-click the red targets that appear around you. Esc cancels and restores your sensitivity.
4. A quadratic fit over your time-to-hit + miss penalty picks the sensitivity where you were fastest and most accurate.
   Click **Apply** on the results screen to save it.

Math: Minecraft turns `1.2 * (s*0.6+0.2)^3` degrees per mouse count (s = slider 0..1, shown as s*200 %),
so cm/360 = 360 / (that) / DPI * 2.54. Vanilla caps sensitivity at 200 %.

## Build

Requires JDK 21.

    ./gradlew build        # Windows: gradlew.bat build

The mod jar is `build/libs/aimfixer-1.0.0.jar`. Put it in `.minecraft/mods` with Fabric Loader 0.20.1+ and Fabric API for 1.21.11.
For development: `./gradlew runClient`.

## Tips for accurate results

- Turn **Raw Input** on and mouse acceleration off.
- Stay put in a quiet spot; results vary with how warmed up you are, so run it twice.
