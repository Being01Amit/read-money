// Give the chosen-day state its own legend and a button to that day's payments, then review Home at full size
// Already run in the Figma file. Kept for reference, do not run twice.
const p2=figma.root.children[1];await p2.loadAsync();const pg=figma.root.children[2];await figma.setCurrentPageAsync(pg);
await Promise.all([["Anek Latin","Medium"],["Anek Latin","SemiBold"],["Noto Sans","Medium"],["Noto Sans","SemiBold"]].map(([family,style])=>figma.loadFontAsync({family,style})));
const f=await figma.getNodeByIdAsync("10:642");const home=await figma.getNodeByIdAsync("10:397");
const lg=f.findOne(n=>n.name==="Legend");const items=lg.children;
const setP=(i,k,v)=>{const kk=Object.keys(i.componentProperties).find(q=>q===k||q.startsWith(k+"#"));i.setProperties({[kk]:v})};
setP(items[0],"Label","Chosen day");items[1].visible=false;setP(items[2],"Label","Day money came in");
const bset=p2.findAllWithCriteria({types:["COMPONENT_SET"]}).find(c=>c.name==="Button");
const b=bset.children.find(c=>c.name==="Kind=Secondary, State=Default").createInstance();setP(b,"Label","See 3 payments on this day");b.name="See this day";
const block=lg.parent;block.insertChild(block.children.indexOf(lg)+1,b);b.layoutSizingHorizontal="FILL";
const c=home.findOne(n=>n.name==="Content");
await home.screenshot({scale:1.2});
await c.screenshot({scale:.75});
return {ok:true,id:b.id};
