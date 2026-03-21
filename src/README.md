Solitaire Rewrite

This directory is a self-contained solver workspace.

Current routing:

- FreeCell: local clean solver sources live in this folder
- Pyramid: pure rewrite here
- TriPeaks: pure rewrite here
- Klondike: local rewrite bridge over bundled legacy-compatible sources
- Spider: local rewrite bridge over bundled legacy-compatible sources

Source layout:

- `src/com/solvitaire/rewrite`: unified rewrite entrypoint and new Pyramid/TriPeaks solvers
- `src/com/solvitaire/freecellclean`: bundled clean FreeCell solver sources
- `src/com/solvitaire/app`: bundled compatibility layer for Klondike/Spider and related legacy runtime

Build:

```powershell
.\build.bat
```

Run:

```powershell
.\run.bat path\to\cards.txt
```

Output:

- All variants write `*_rewrite_solution.txt`
- No external source directories are required to compile this folder
