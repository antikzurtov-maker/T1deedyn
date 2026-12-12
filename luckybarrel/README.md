# LuckyBarrel

Standalone Paper plugin for Minecraft 1.16.5, Java 8.

## Build
Run from this directory:

```bash
gradle build
```

The plugin JAR is created in `build/libs/LuckyBarrel-1.0.0.jar`.

## Commands
- `/roulette` - open the menu
- `/luckybarrel set` - bind the targeted barrel
- `/luckybarrel remove` - remove the configured barrel
- `/luckybarrel reload` - reload config
- `/luckybarrel info` - show configured barrel

Permission: `luckybarrel.admin`.

## Safety / item handling
The multiplier is a visual result only. Submitted items are temporarily stored by the plugin and returned unchanged after the animation. At x0, decorative flowers/bushes appear in the display slots; they are not substituted for or consumed instead of the player's items. Pending returns are persisted across disconnects and server restarts.

## Installation
Copy the JAR from `build/libs` into the server's `plugins` folder and restart Paper 1.16.5.


Build status: compiled by the repository GitHub Actions workflow on pushes to this feature branch.
