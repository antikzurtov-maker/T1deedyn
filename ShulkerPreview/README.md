# ShulkerPreview

Client-only Fabric mod for Minecraft Java 1.21.0.

- Hover a shulker box in a handled inventory screen to preview its 27 slots.
- Reads vanilla `minecraft:container` data; does not modify items or send packets.
- Reads the auction price from the item's Lore component (Russian/English labels and common currency markers).
- Press **F** to toggle the preview and print the status in chat.
- Dark purple compact panel with item counts and a highlighted price line.

## FunTime compatibility note

The official FunTime documentation confirms that shulker contents can be viewed in the auction. This build reads them only if the server sends them to the client in the item's vanilla container component. Price is read from the item's Lore. If the server uses a custom packet or hides the data until its own preview screen is opened, a live packet capture and a sample auction item are needed to support that path; the mod does not invent missing contents.

## Build

Use Java 21 and run `gradle build` in this directory. Output: `build/libs/shulkerpreview-1.0.0.jar`.
