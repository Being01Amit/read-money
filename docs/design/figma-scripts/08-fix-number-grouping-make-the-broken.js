// Fix number grouping, make the broken column resize correctly, and lay the component sections out without overlap
// Already run in the Figma file. Kept for reference, do not run twice.
const pg=figma.root.children[1];await figma.setCurrentPageAsync(pg);
await Promise.all([["Noto Sans","Medium"],["Noto Sans","SemiBold"],["Anek Latin","Medium"]].map(([family,style])=>figma.loadFontAsync({family,style})));
const g=n=>{const s=String(n);if(s.length<=3)return s;const l=s.slice(-3);return s.slice(0,-3).replace(/\B(?=(\d{2})+(?!\d))/g,",")+","+l};
const ch=pg.children.find(s=>s.name==="Charts with sample data");
let fixed=0;
const all=pg.findAllWithCriteria({types:["COMPONENT"]});
const br=all.find(c=>c.name==="Broken chart bar");
br.layoutSizingVertical="FIXED";br.layoutSizingHorizontal="FIXED";
br.children[0].layoutSizingHorizontal="FILL";br.children[1].layoutSizingHorizontal="FILL";br.children[0].resize(br.width,14);br.children[0].layoutSizingHorizontal="FILL";br.children[1].layoutSizingVertical="FILL";
for(const c of ch.findAllWithCriteria({types:["COMPONENT"]})){
  for(const t of c.findAllWithCriteria({types:["TEXT"]})){
    const m=t.characters.match(/^₹(\d{4,})$/);
    if(m){const ref=t.componentPropertyReferences&&t.componentPropertyReferences.characters;const v="₹"+g(+m[1]);t.characters=v;fixed++;}
  }
}
// layout columns of sections
const by=n=>pg.children.find(s=>s.type==="SECTION"&&s.name===n);
const col=(x,names)=>{let y=0;for(const n of names){const s=by(n);s.x=x;s.y=y;y+=s.height+120}};
col(0,["Icons","Actions and controls","Navigation and bars"]);
col(1700,["Transactions","Charts and comparisons","Charts with sample data"]);
col(3560,["Inputs, lists and sheets","Feedback and states"]);
await ch.screenshot({scale:.8});
return {fixed,layout:pg.children.map(s=>[s.name,s.x,s.y,s.width,s.height])};
