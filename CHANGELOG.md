# Changelog

## 1.8.0

**New**
- New `/recipe` commands for operators:
  - `/recipe unlock` and `/recipe lock` work on one recipe, every recipe for an item, or all recipes.
  - `/recipe info` shows how many recipes a player has unlocked and how many items they've found.
  - `/recipe check` shows whether a player has a recipe and which ingredients they've found.
- Unlocked recipes now show in a toast, and that includes recipes only your recipe viewer knows about. You can switch it to chat, the action bar or nothing.
- Locked recipes now show how many of their ingredients you've found.
- New server settings:
  - Always unlock recipes from chosen mods, recipe types or recipe IDs.
  - Hide which ingredients of a locked recipe you've already found.
  - Change how often inventories are checked for new items.

**Fixed**
- Works with Just Enough Threads. Recipes it merges together no longer unlock too early.
## 1.7.0

**New**
- JEI support! Needs JEI 19.27.0.335 or newer. If you have both EMI and JEI installed, EMI is used.
  - Locked recipes show as a card with what they make, plus the ingredients you've already found. You can't fill the crafting grid with them from JEI.
  - "Hide locked recipes" also hides items in the item list, bookmarks and lookup history.
  - "New" markers show on items and recipe tabs, and new items are listed first.
  - Multiplayer servers learn modded recipes from players who have JEI, the same as with EMI.
  - The "Unviewed" tab needs REMI, which only works with EMI, so it isn't available with JEI.

**Changed**
- Brewing recipes in EMI now unlock once you've found their ingredients. Before, they always stayed locked.

**Fixed**
- With EMI or JEI, "new" markers now only show on the exact potion you unlocked, not on every potion. This also works for other items that come in variants, and the REMI "Unviewed" tab now lists those exact variants too.
- Recipes that can't be unlocked, like composting or tag listings, are no longer shown as locked forever.
- EMI recipes that use or make no items (for example, fluids only) are no longer locked forever.
- The "recipes unlocked" message no longer counts recipes that only other players' recipe viewers have.
- With EMI or JEI, recipes you already qualify for now unlock when you join a server, even ones it learned while you were offline. This also covers switching to another recipe viewer.

## 1.6.0

**New**
- Recipe tabs in EMI now show a "new" marker, so you can see where your newly unlocked recipes are.
- "New" markers now track each recipe instead of each item. If you unlock another way to make something, it gets its own marker.
- Modded recipes that only show up in EMI now get "new" markers too.

**Improved**
- Multiplayer servers now learn modded recipes from players who have EMI, so those recipes unlock properly.
- If mods or datapacks add recipes, you'll unlock any you already qualify for. No need to pick the items up again.
- Creative mode now shows every item, even with "hide locked recipes" turned on.

**Fixed**
- Browsing EMI by category no longer reveals recipes you haven't unlocked.
- Fixed a server issue when REMI is installed.

**Updating**
- Your unlocked recipes are safe, but existing "new" markers will be cleared once.
- Servers and players both need to update to this version.
