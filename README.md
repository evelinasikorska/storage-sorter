# Storage Sorter

Make a plan for sorting your Minecraft storage. Open the containers you want to organize and see what you have, where it was last recorded, and how many chests you need for each category.

[Download the JAR](https://github.com/evelinasikorska/storage-sorter/releases/latest) · [Project page](https://evelinasikorska.github.io/mods/storage-sorter/)

## Install

Put `storage-sorter-0.1.5.jar` in your client's `mods` folder. You need Minecraft Java 26.3, Java 25, Fabric Loader 0.20.1 or later, and Fabric API 0.166.0 or later for Minecraft 26.3. The mod runs on the client.

## Use

1. Open the pause menu and select **Start storage recording**.
2. Open the containers you want to include. Wait for the items to load before closing each container.
3. Select **Finish recording** in the pause menu to open your sorting plan. The plan lists items, slots, and counts of single and double chests for each group and for the whole plan.
4. Turn on **Families** to group variants of the same material while keeping each variant's count visible.
5. Select an item to see its recorded sources and last known quantities. Use **Highlight chests** or **Highlight group** to mark sources in the current dimension within 64 blocks. When you open a marked container, matching slots are outlined as its contents change. Use **Clear markers** in the pause menu to remove the markers.

**History** keeps the three most recent completed recordings that captured at least one container, even after a restart. Reopening a recorded container refreshes its source quantities. The original plan remains a snapshot of the recording.

Storage Sorter supports single and double chests, trapped and copper chests, barrels, and placed shulker boxes with their default titles. You move the items yourself. The plan counts items in the slots of containers you open, including shulker boxes as items.

The in-game interface is available in English, Russian, and Ukrainian.

## Build

With JDK 25, run `gradlew.bat build` on Windows or `sh gradlew build` on macOS and Linux. The JAR is written to `build/libs/`.
