# MTBG
My Turn Based Game engine U4-U6 style with some U7 in there

Features:

animation threads for

- background images
- weather effects
- npcs
- missile weapons
- spellBookListModel

- Full drag'n'drop support as in U7
- Keyboard command framework as in U6

- Visibility calculation based on tile type
- night/day cycle
- MUSE type music system -> changes with location, but also with combat and combat situation
- scheduling system
- containers
- brightness calculation

Dialogs share the `FantasyPanel` shell in `AbstractDialog`. Populate its `contentPanel`
and use `addButtons()` rather than replacing the content pane. Constructors build the
dialog without showing it; use `DialogFactory.createDialog(...)` for top-level dialogs
or `showDialog()` on the Swing event-dispatch thread for a dialog owned by another dialog.
Modal calls return after the dialog closes. Map and NPC editor property dialogs currently
display their fields but do not save changes.
