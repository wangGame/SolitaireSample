FreeCell Clean Solver

This directory contains a standalone FreeCell solver rewritten from scratch.
It does not depend on the legacy `solver_freecell` code and only keeps the
parts required for FreeCell:

- deal file parsing
- state modeling
- move generation
- search
- readable solution output

Build:

```powershell
javac -encoding UTF-8 -d out src\com\solvitaire\freecellclean\*.java
```

Run:

```powershell
java -cp out com.solvitaire.freecellclean.FreeCellMain path\to\cards.txt
```

Input format:

- Standard initial deal:

```text
freecell
As,2h,...
...
```

- Partial state:

```text
freecell,7:7:7:7:6:6:6:6
...
Ah,0,0,0
5s,4h,3d,2c
```

The solver writes a readable solution file next to the input with a `_clean`
suffix so it does not clash with the legacy solver output.
