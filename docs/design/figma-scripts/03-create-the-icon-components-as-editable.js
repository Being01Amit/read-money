// Create the icon components as editable vectors from the Material Symbols Rounded font
// Already run in the Figma file. Kept for reference, do not run twice.
const pg=figma.root.children[1];await figma.setCurrentPageAsync(pg);
const V={};(await figma.variables.getLocalVariablesAsync()).forEach(v=>{if(v.variableCollectionId!=="VariableCollectionId:3:3")V[v.name]=v});
await Promise.all([["Material Symbols Rounded","Regular"],["Anek Latin","Medium"],["Anek Latin","SemiBold"],["Anek Latin","Regular"]].map(([family,style])=>figma.loadFontAsync({family,style})));
const P=n=>[figma.variables.setBoundVariableForPaint({type:"SOLID",color:{r:0,g:0,b:0}},"color",V[n])];
const icons={home:"home",list:"receipt_long",chart:"bar_chart",bank:"account_balance",add:"add",search:"search",filter:"tune",back:"arrow_back",close:"close",check:"check",next:"chevron_right",previous:"chevron_left",expand:"expand_more",collapse:"expand_less",settings:"settings",alert:"notifications_active","alert-off":"notifications_off",edit:"edit",delete:"delete",more:"more_vert",calendar:"calendar_month",card:"credit_card",cash:"payments",tap:"contactless",phone:"smartphone",food:"restaurant",groceries:"shopping_basket",travel:"directions_bus",bills:"bolt",shopping:"shopping_bag",health:"medical_services",entertainment:"movie",house:"cottage",uncategorised:"help",salary:"work",income:"south_west",transfer:"sync_alt",refund:"undo",lock:"lock",offline:"cloud_off",save:"save",restore:"settings_backup_restore",warning:"warning",error:"error",info:"info",recurring:"event_repeat",budget:"savings",backspace:"backspace",sms:"sms",mail:"mail",link:"link",category:"category",shield:"shield",battery:"battery_saver",sort:"swap_vert",empty:"inbox",done:"task_alt"};
const sec=figma.createSection();sec.name="Icons";sec.x=0;sec.y=0;
const ids={};let i=0;const bad=[];
for(const [n,g] of Object.entries(icons)){
  const c=figma.createComponent();c.name="Icon/"+n;c.resize(24,24);c.fills=[];c.clipsContent=false;
  const t=figma.createText();t.fontName={family:"Material Symbols Rounded",style:"Regular"};t.fontSize=24;t.lineHeight={unit:"PIXELS",value:24};t.characters=g;c.appendChild(t);t.x=0;t.y=0;
  if(Math.abs(t.width-24)>1)bad.push(n+":"+t.width);
  const v=figma.flatten([t],c);v.name="Glyph";v.fills=P("text/primary");v.constraints={horizontal:"SCALE",vertical:"SCALE"};
  c.description="Material Symbols Rounded, "+g+". 24 dp. In Compose: Icons or the symbol font.";
  sec.appendChild(c);c.x=40+(i%12)*72;c.y=64+Math.floor(i/12)*72;ids[n]=c.id;i++;
}
sec.resizeWithoutConstraints(40+12*72,64+Math.ceil(i/12)*72+24);
await sec.screenshot({scale:1});
return {count:i,bad,section:sec.id,sample:ids.home};
