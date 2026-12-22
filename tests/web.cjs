const assert=require('node:assert/strict'), fs=require('node:fs'), vm=require('node:vm');
const html=fs.readFileSync('assets/index.html','utf8');
const script=html.split('<script>')[1].split('</script>')[0];
let raw='';
function open(){
  const nodes={};
  function node(type){return {type,children:[],append(x){this.children.push(x)},add(x){this.append(x)},replaceChildren(){this.children=[]}}}
  for(const [,id] of html.matchAll(/id="([^"]+)"/g)) nodes[id]=node(['enabled','replace'].includes(id)?'checkbox':'div');
  vm.runInNewContext(script,{document:{getElementById:k=>nodes[k],createElement:node},Option:class {},KF:{read:()=>JSON.stringify({names:{torch:'手电筒'},raw,files:[]}),save:x=>{raw=x;return 'saved'}}});
  return nodes;
}
let ui=open(); assert.equal(ui.enabled.checked,false);ui.enabled.checked=true;ui.enabled.oninput();
for(let i=0;i<5;i++){
  ui.tabs.children[i].onclick();assert.equal(ui.rows.children.length,[4,4,3,2,3][i]);
  for(const row of ui.rows.children){const sel=row.children[0];sel.value='torch';sel.onchange()}
}
ui.save.onclick();assert.equal(Object.keys(JSON.parse(raw).map).length,16);
ui=open();assert.equal(ui.enabled.checked,true);assert.equal(ui.rows.children[0].children[0].value,'torch');
ui.reset.onclick();assert.equal(ui.enabled.checked,false);assert.equal(JSON.parse(raw).enabled,true);
ui.save.onclick();assert.deepEqual(JSON.parse(raw).map,{});console.log('WebUI mock: 16 bindings, save/reopen and reset passed');
