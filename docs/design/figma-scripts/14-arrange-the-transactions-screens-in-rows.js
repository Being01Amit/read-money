// Arrange the Transactions screens in rows of six and review four of them closely
// Already run in the Figma file. Kept for reference, do not run twice.
const pg=figma.root.children[2];await figma.setCurrentPageAsync(pg);
const s=await figma.getNodeByIdAsync("11:6982");
s.children.forEach((f,i)=>{f.x=48+(i%6)*448;f.y=80+Math.floor(i/6)*912});
s.resizeWithoutConstraints(48+6*448-16,80+Math.ceil(s.children.length/6)*912);
for(const id of ["11:1128","11:2773","11:5382","11:6511"]){const n=await figma.getNodeByIdAsync(id);await n.screenshot({scale:.85})}
return {h:s.height,w:s.width};
