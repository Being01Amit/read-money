// Rename the chosen-day chart variant and set its heading
// Already run in the Figma file. Kept for reference, do not run twice.
const pg=figma.root.children[1];await figma.setCurrentPageAsync(pg);
await Promise.all([["Noto Sans","Medium"],["Anek Latin","Medium"]].map(([family,style])=>figma.loadFontAsync({family,style})));
const set=pg.findAllWithCriteria({types:["COMPONENT_SET"]}).find(c=>c.name==="Month strip");
const order=["Data=All spending","Data=12 December chosen","Data=Groceries","Data=HDFC Bank","Data=Google Pay"];
const byPos=[...set.children].sort((a,b)=>a.y-b.y||a.x-b.x);byPos.forEach((v,i)=>v.name=order[i]);
const v=set.children.find(c=>c.name==="Data=12 December chosen");const ts=v.findAllWithCriteria({types:["TEXT"]});
ts.find(t=>t.name==="Day label").characters="Saturday 12 December";ts.find(t=>t.name==="Day amount").characters="₹2,840";
return {variants:set.children.map(c=>c.name+" | "+c.findAllWithCriteria({types:["TEXT"]}).filter(t=>t.name.startsWith("Day ")).map(t=>t.characters).join(" ")),defs:Object.entries(set.componentPropertyDefinitions).map(([k,d])=>k+":"+(d.variantOptions||[]).join("/"))};
