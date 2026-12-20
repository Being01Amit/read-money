// Give each chart variant its own heading text by unlinking the shared text properties
// Already run in the Figma file. Kept for reference, do not run twice.
const pg=figma.root.children[1];await figma.setCurrentPageAsync(pg);
await Promise.all([["Noto Sans","Medium"],["Anek Latin","Medium"]].map(([family,style])=>figma.loadFontAsync({family,style})));
const ch=pg.children.find(s=>s.name==="Charts with sample data");
const want={"Month strip":{"Data=All spending":["Today, Tuesday 15 December","₹920"],"Data=All spending, 12 December chosen":["Saturday 12 December","₹2,840"],"Data=Groceries":["Highest day, Sunday 6 December","₹1,436"],"Data=HDFC Bank":["Highest day, Tuesday 1 December","₹12,000"],"Data=Google Pay":["Highest day, Sunday 6 December","₹1,976"]},"Week chart":{"Chosen=None":["Today, Tuesday 15 December","₹920"],"Chosen=Monday":["Monday 14 December","₹2,140"]}};
const out={};
for(const [sn,vs] of Object.entries(want)){const set=ch.children.find(c=>c.name===sn);
  for(const k of Object.keys(set.componentPropertyDefinitions))if(set.componentPropertyDefinitions[k].type==="TEXT")set.deleteComponentProperty(k);
  for(const v of set.children){const w=Object.entries(vs).find(([k])=>k===v.name);if(!w){out["missing "+v.name]=1;continue}const ts=v.findAllWithCriteria({types:["TEXT"]});const a=ts.find(t=>t.name==="Day label"),b=ts.find(t=>t.name==="Day amount");a.characters=w[1][0];b.characters=w[1][1];out[v.name]=a.characters+" "+b.characters;}
  out[sn+" props"]=Object.keys(set.componentPropertyDefinitions);
}
// check other sets for wrong shared defaults
const rows=pg.findAllWithCriteria({types:["COMPONENT_SET"]}).find(c=>c.name==="Transaction row");
out.rowTexts=rows.children.map(v=>v.findAllWithCriteria({types:["TEXT"]}).map(t=>t.characters).join(" | "));
await ch.children.find(c=>c.name==="Month strip").screenshot({scale:.7});
return out;
