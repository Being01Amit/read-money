// Create the six named pages, test whether a second variable mode is allowed, and list the fonts needed
// Already run in the Figma file. Kept for reference, do not run twice.
const out = { pages: [], errors: [] };
const names = ["1 Design Research","2 Foundations and Design Tokens","3 Components and Variants","4 Application Screens","5 Interactive Prototypes","6 Design Documentation"];
figma.root.children[0].name = names[0];
for (const n of names.slice(1)) {
  try { const p = figma.createPage(); p.name = n; } catch (e) { out.errors.push(n + ": " + e.message); }
}
out.pages = figma.root.children.map(p => ({ id: p.id, name: p.name }));
const c = figma.variables.createVariableCollection("Color");
c.renameMode(c.modes[0].modeId, "Light");
try { c.addMode("Dark"); out.darkMode = "allowed"; } catch (e) { out.darkMode = "refused: " + e.message; }
out.collection = { id: c.id, modes: c.modes };
const fonts = await figma.listAvailableFontsAsync();
const want = ["Anek Latin","Material Symbols Rounded","Noto Sans","Mukta","Hind"];
out.fonts = Object.fromEntries(want.map(w => [w, fonts.filter(f => f.fontName.family === w).map(f => f.fontName.style)]));
return out;
