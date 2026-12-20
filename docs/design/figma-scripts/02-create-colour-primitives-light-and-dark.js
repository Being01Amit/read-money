// Create colour primitives, light and dark semantic colours, spacing, corner and size variables, text styles and shadow styles
// Already run in the Figma file. Kept for reference, do not run twice.
const hex=h=>({r:parseInt(h.slice(1,3),16)/255,g:parseInt(h.slice(3,5),16)/255,b:parseInt(h.slice(5,7),16)/255});
const prim={"white":"#FFFFFF","paper/50":"#F2F5FC","paper/100":"#E9EEF9","paper/200":"#DCE3F8","paper/300":"#C9D3EC","ink/300":"#95A4D6","ink/500":"#7480A8","ink/600":"#55608A","ink/800":"#23307A","ink/700":"#33429A","ink/950":"#161D3F",
"night/950":"#0F1530","night/900":"#182044","night/800":"#222C57","night/700":"#2E3A6E","night/600":"#33407A","night/500":"#56649C","night/400":"#7C88BC","night/200":"#A3ADD3","night/100":"#AEBBFF","night/75":"#C9D2FF","night/50":"#E9ECFA",
"marigold/50":"#FDF1D6","marigold/400":"#F0B544","marigold/500":"#E5A11C","marigold/800":"#8A5A00","marigold/950":"#3B2F12","green/50":"#DDF2EA","green/300":"#5FD0AE","green/700":"#0B7A5E","green/950":"#12382F","red/50":"#FBE4E1","red/200":"#FFB4AB","red/700":"#B3261E","red/950":"#4A1F1D",
"source/blue-l":"#3F51C8","source/amber-l":"#C77A00","source/purple-l":"#8E3FA8","source/olive-l":"#5B8C1E","source/plum-l":"#A83A6E","source/grey-l":"#7E88A8","source/blue-d":"#7688F0","source/amber-d":"#C08A1C","source/purple-d":"#A765C4","source/olive-d":"#7BA03A","source/plum-d":"#C75F93","source/grey-d":"#8D97BD"};
const sem={ // name:[light,dark,scopes]
"bg/page":["paper/50","night/950","bg"],"bg/surface":["white","night/900","bg"],"bg/sunken":["paper/100","night/800","bg"],"bg/selected":["paper/200","night/700","bg"],"bg/ink":["ink/800","night/100","bg"],"bg/ink-pressed":["ink/700","night/75","bg"],"bg/attention":["marigold/500","marigold/400","bg"],"bg/attention-soft":["marigold/50","marigold/950","bg"],"bg/in-soft":["green/50","green/950","bg"],"bg/error":["red/700","red/200","bg"],"bg/error-soft":["red/50","red/950","bg"],"bg/inverse":["ink/950","night/50","bg"],
"text/primary":["ink/950","night/50","tx"],"text/secondary":["ink/600","night/200","tx"],"text/ink":["ink/800","night/100","tx"],"text/on-ink":["white","night/950","tx"],"text/attention":["marigold/800","marigold/400","tx"],"text/on-attention":["ink/950","night/950","tx"],"text/in":["green/700","green/300","tx"],"text/error":["red/700","red/200","tx"],"text/on-error":["white","night/950","tx"],"text/on-inverse":["paper/50","ink/950","tx"],"text/inverse-action":["marigold/400","ink/800","tx"],
"border/rule":["paper/300","night/600","st"],"border/strong":["ink/500","night/400","st"],"border/focus":["ink/800","night/100","st"],"border/error":["red/700","red/200","st"],
"chart/spend":["ink/800","night/100","ch"],"chart/previous":["ink/300","night/500","ch"],"chart/in":["green/700","green/300","ch"],"chart/today":["marigold/500","marigold/400","ch"],"chart/track":["paper/100","night/800","ch"],
"source/kotak-bank":["source/blue-l","source/blue-d","ch"],"source/hdfc-bank":["source/amber-l","source/amber-d","ch"],"source/kotak-card":["source/purple-l","source/purple-d","ch"],"source/iob":["source/olive-l","source/olive-d","ch"],"source/cash":["source/plum-l","source/plum-d","ch"],"source/unknown":["source/grey-l","source/grey-d","ch"],
"source/google-pay":["source/blue-l","source/blue-d","ch"],"source/paytm":["source/amber-l","source/amber-d","ch"],"source/samsung-pay":["source/purple-l","source/purple-d","ch"],"source/no-app":["source/olive-l","source/olive-d","ch"]};
const SC={bg:["FRAME_FILL","SHAPE_FILL"],tx:["TEXT_FILL","SHAPE_FILL"],st:["STROKE_COLOR","SHAPE_FILL","FRAME_FILL"],ch:["FRAME_FILL","SHAPE_FILL","STROKE_COLOR"]};
const camel=s=>s.replace(/[\/-](.)/g,(_,c)=>c.toUpperCase());
const cl=await figma.variables.getVariableCollectionByIdAsync("VariableCollectionId:1:4");
cl.name="Color";
const pc=figma.variables.createVariableCollection("Primitives"); pc.renameMode(pc.modes[0].modeId,"Value");
const cd=figma.variables.createVariableCollection("Color Dark"); cd.renameMode(cd.modes[0].modeId,"Dark");
const pv={};
for(const [n,h] of Object.entries(prim)){const v=figma.variables.createVariable(n,pc,"COLOR");v.setValueForMode(pc.modes[0].modeId,{...hex(h),a:1});v.scopes=[];pv[n]=v;}
for(const [n,[l,d,s]] of Object.entries(sem)){
  for(const [coll,src,obj] of [[cl,l,"light"],[cd,d,"dark"]]){const v=figma.variables.createVariable(n,coll,"COLOR");v.setValueForMode(coll.modes[0].modeId,{type:"VARIABLE_ALIAS",id:pv[src].id});v.scopes=SC[s];v.setVariableCodeSyntax("ANDROID","ReadMoneyTheme.colors."+camel(n));}
}
for(const [coll] of [[cl],[cd]]){const v=figma.variables.createVariable("bg/scrim",coll,"COLOR");v.setValueForMode(coll.modes[0].modeId,{...hex("#0F1530"),a:0.56});v.scopes=["FRAME_FILL","SHAPE_FILL"];v.setVariableCodeSyntax("ANDROID","ReadMoneyTheme.colors.bgScrim");}
const sc=figma.variables.createVariableCollection("Space and shape"); sc.renameMode(sc.modes[0].modeId,"Value");
const num=(n,val,scopes,code)=>{const v=figma.variables.createVariable(n,sc,"FLOAT");v.setValueForMode(sc.modes[0].modeId,val);v.scopes=scopes;v.setVariableCodeSyntax("ANDROID",code);};
for(const s of [4,8,12,16,24,32,48])num("space/"+s,s,["GAP"],"ReadMoneyTheme.space.s"+s);
for(const [n,r] of [["bar",4],["surface",12],["sheet",24],["full",999]])num("corner/"+n,r,["CORNER_RADIUS"],"ReadMoneyTheme.shapes."+n);
num("size/touch",48,["WIDTH_HEIGHT"],"ReadMoneyTheme.size.touch"); num("size/icon",24,["WIDTH_HEIGHT"],"ReadMoneyTheme.size.icon");
const A="Anek Latin",N="Noto Sans";
const styles=[["Amount/Hero",A,"SemiBold",40,44],["Amount/Large",A,"SemiBold",28,32],["Title/Screen",A,"SemiBold",22,28],["Title/Section",A,"SemiBold",18,24],["Body/Large",A,"Regular",16,24],["Body/Large strong",A,"Medium",16,24],["Body/Small",A,"Regular",14,20],["Label/Large",A,"SemiBold",16,24],["Label/Medium",A,"Medium",14,20],["Label/Small",A,"Medium",12,16],["Figures/Row",N,"SemiBold",15,24],["Figures/Small",N,"Medium",13,20],["Figures/Axis",N,"Medium",12,16]];
await Promise.all([[A,"SemiBold"],[A,"Medium"],[A,"Regular"],[N,"SemiBold"],[N,"Medium"]].map(([family,style])=>figma.loadFontAsync({family,style})));
for(const [n,f,s,sz,lh] of styles){const t=figma.createTextStyle();t.name=n;t.fontName={family:f,style:s};t.fontSize=sz;t.lineHeight={unit:"PIXELS",value:lh};t.letterSpacing={unit:"PERCENT",value:0};}
const e1=figma.createEffectStyle();e1.name="Shadow/Raised";e1.effects=[{type:"DROP_SHADOW",color:{...hex("#161D3F"),a:0.24},offset:{x:0,y:4},radius:12,spread:0,visible:true,blendMode:"NORMAL"}];
const e2=figma.createEffectStyle();e2.name="Shadow/Sheet";e2.effects=[{type:"DROP_SHADOW",color:{...hex("#161D3F"),a:0.18},offset:{x:0,y:-4},radius:24,spread:0,visible:true,blendMode:"NORMAL"}];
return {primitives:Object.keys(pv).length,collections:{light:cl.id,dark:cd.id,prim:pc.id,space:sc.id},light:cl.variableIds.length,dark:cd.variableIds.length,textStyles:styles.length};
