// Builds assets/index.html from ../index.html, so the phone app and the web page share one source.
import fs from 'node:fs';
let s=fs.readFileSync(new URL('../index.html',import.meta.url),'utf8').replace(/\r/g,'');
const sub=(a,b)=>{if(!s.includes(a))throw Error('Not found: '+a.slice(0,70));s=s.replace(a,()=>b)};
const cut=(a,z)=>{const i=s.indexOf(a),j=s.indexOf(z,i);if(i<0||j<0)throw Error('Not found: '+a);s=s.slice(0,i)+s.slice(j)};
cut('<link href="https://fonts','<style>');cut('<meta name="claude:search"','<meta name="viewport"');
// Yellow in both themes, matching the app's frame and block card; also avoids light-dark() on older phones.
s=s.replace(/light-dark\((#\w+),#\w+\)/g,'$1').replace('color-scheme:light dark','color-scheme:light');
sub(':root[data-theme=light]{color-scheme:light}:root[data-theme=dark]{color-scheme:dark}\n','');
s=s.replaceAll('Gabarito,system-ui,sans-serif','sans-serif').replace(/line-height:1\.05;font-weight:700/,'line-height:1.08;font-weight:900;letter-spacing:-.02em');
sub('</style>',`#blocks .on{display:flex;gap:14px;align-items:center;justify-content:space-between}
#batt{display:grid;gap:12px}#limits{grid-template-columns:1fr;display:grid}#limits select{width:auto;max-width:46%}
.off{background:var(--ink);color:var(--field);border-radius:18px;padding:20px;display:grid;gap:12px}.off button{border-color:var(--bg);background:var(--bg);color:var(--ink)}.off .quiet{background:none;color:var(--field);border:0}
</style>`);
sub('<section class="band low"><div class="col" style="gap:32px">',`<section class="band low" id="blocks"><div class="two">
  <div class="col"><h2>Blocks and limits</h2>
    <div id="offLite" class="off" hidden><h3>Limits are off</h3><p>Android needs two permissions from you. Usage access shows Instead which app is open, not what’s on the screen. Display over other apps lets it cover an app when your time is up. Instead has no internet access, so nothing leaves your phone.</p>
      <div class="row"><button id="bUsage">1. Allow usage access</button><button id="bOver">2. Allow display over apps</button></div></div>
    <div id="off" class="off" hidden><h3>Blocking is off</h3><p>Android needs your OK in Accessibility settings. It lets Instead see when Shorts is open and count time in your social apps. Instead has no internet access, so nothing leaves your phone.</p>
      <div class="row"><button id="bOn">Turn on blocking</button></div>
      <p>If Android says the setting is restricted: open App info, tap the three dots, choose “Allow restricted settings”, then come back here.</p>
      <div class="row"><button class="quiet" id="bInfo">Open App info</button></div></div>
    <p id="bState"></p>
    <div id="batt" hidden><p><button id="bDemo">Test the lock screen now</button></p><p id="bGap" hidden style="font-weight:600"></p><p>If your phone stops Instead in the background, the limits stop too. Find Instead in the battery list and choose “Don’t optimize”.</p><p><button id="bBatt">Open battery settings</button></p></div>
    <label id="shortsRow">YouTube Shorts and Instagram Reels<select id="bShorts"><option value="0">Blocked</option><option value="1">Allowed</option></select></label>
    <p id="bShortsNote"></p>
    <label>Lock after 5 minutes of scrolling<select id="bPause"><option value="0">On for all apps</option><option value="1">On for all apps except YouTube</option><option value="2">Off</option></select></label>
    <p id="bPauseNote"></p>
    <p style="font-size:14px">The lock covers the app until you solve three short thinking tasks. Each time you unlock in a day, they get harder. Switching between apps doesn’t reset the 5 minutes.</p>
    <p style="font-size:14px">A stricter setting starts right away. A looser one starts tomorrow, so a weak moment can’t undo it.</p></div>
  <div class="col"><h2>Daily limits</h2><ul id="limits"></ul></div>
</div></section>
<section class="band"><div class="col" style="gap:32px">`);
sub('<section class="band"><div class="two">\n  <div class="col"><h2>Your activities','<section class="band low"><div class="two">\n  <div class="col"><h2>Your activities');
sub('<section class="band low"><div class="col">\n  <h2>Make scrolling harder','<section class="band"><div class="col">\n  <h2>Make scrolling harder');
sub('This page can’t block other apps. Your phone can, and a few minutes of setup does more than willpower. Menu names vary a little between versions.','Blocking does the heavy lifting. These habits help too.');
cut(" ['limit-android'"," ['push'");cut("['limit-ios'"," ['push'");
sub(" ['push'","...(Blocker.lite()?[['shorts','Limit Shorts inside YouTube','This version can’t block only Shorts. In the YouTube app’s settings, look under Time management for the Shorts feed limit.']]:[]),\n ['push'");
sub('  <button class="quiet" id="pScroll">Scroll for 10 minutes, then stop</button>\n','');
cut("$('pScroll').onclick","\n/* Lists and forms */");
sub("status('Saved on this device.')","status('Saved only on this phone. Uninstalling the app deletes it.')");
sub('</script>\n</body>',`</script>
<script>
{
const $=i=>document.getElementById(i),T=[[0,'Blocked'],[5,'5 min'],[10,'10 min'],[15,'15 min'],[30,'30 min'],[45,'45 min'],[60,'1 hour'],[120,'2 hours'],[9999,'No limit']],L=Object.fromEntries(T);
function paint(){
 const s=JSON.parse(Blocker.state());if(!s.apps)return;
 const lite=Blocker.lite();$('off').hidden=s.on||lite;$('offLite').hidden=s.on||!lite;$('batt').hidden=!(s.on&&lite);$('shortsRow').hidden=lite;
 const hm=t=>new Date(t).toLocaleTimeString([],{hour:'numeric',minute:'2-digit'}),gap=s.gapTo>Date.now()-864e5;$('bGap').hidden=!gap;if(gap)$('bGap').textContent='Your phone closed Instead between '+hm(s.gapFrom)+' and '+hm(s.gapTo)+', so nothing was limited then. Change the battery setting below.';
 $('bDemo').disabled=!s.running;
 $('bUsage').disabled=s.usage;$('bOver').disabled=s.overlay;$('bState').textContent=s.on&&!s.running?'Limits are allowed but not running yet. This should change in a few seconds.':s.on?(lite?'Limits are on. ':'Blocking is on. ')+(s.blocked?'Stopped '+s.blocked+(s.blocked===1?' time':' times')+' today.':'Nothing stopped yet today.'):'';
 $('bShorts').value=s.shorts.value;$('bShortsNote').textContent=s.shorts.next>=0?'Allowed from tomorrow.':'';$('bShortsNote').hidden=lite||s.shorts.next<0;
 $('bPause').value=s.pause.value;$('bPauseNote').textContent=s.pause.next>=0?$('bPause').options[s.pause.next].text+' from tomorrow.':'';$('bPauseNote').hidden=s.pause.next<0;
 $('limits').innerHTML=s.apps.map(a=>'<li><div><b>'+a.name+'</b><small>'+a.used+' min today'+(a.next>=0?'. '+L[a.next]+' from tomorrow':'')+'</small></div><select aria-label="'+a.name+' daily limit" data-k="'+a.key+'">'+T.map(([v,n])=>'<option value="'+v+'"'+(v===a.value?' selected':'')+'>'+n+'</option>').join('')+'</select></li>').join('')||'<li>None of the supported social apps are installed.</li>';
}
$('bShorts').onchange=e=>{Blocker.set('shorts',+e.target.value);paint()};
$('bPause').onchange=e=>{Blocker.set('pause',+e.target.value);paint()};
$('limits').onchange=e=>{Blocker.set(e.target.dataset.k,+e.target.value);paint()};
$('bUsage').onclick=()=>Blocker.openAccess();$('bOver').onclick=()=>Blocker.openOverlay();$('bDemo').onclick=()=>Blocker.demo();$('bBatt').onclick=()=>Blocker.openBattery();
$('bOn').onclick=()=>Blocker.openAccess();$('bInfo').onclick=()=>Blocker.openInfo();
window.onBlocker=()=>{paint();setTimeout(paint,1500)};
window.onBack=()=>{const d=$('pauseDlg');if(d.open){d.close();return true}return false};
paint();setInterval(()=>{if(!document.hidden&&document.activeElement?.tagName!=='SELECT')paint()},15000);
}
</script>
</body>`);
// Give the block card the person's own activities.
sub(' const st=all(\'setup\');'," Blocker.ideas(JSON.stringify(hs.flatMap(h=>h.s.map(x=>h.n+': '+x))));\n const st=all('setup');");
fs.writeFileSync(new URL('assets/index.html',import.meta.url),s);
