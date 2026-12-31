'use strict';
const $=id=>document.getElementById(id);
const q=(s,root=document)=>root.querySelector(s);
const qa=(s,root=document)=>Array.from(root.querySelectorAll(s));
const esc=value=>String(value??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'})[c]);
const iconPaths={
 home:'<path d="m3 10 9-7 9 7v10a1 1 0 0 1-1 1h-5v-7H9v7H4a1 1 0 0 1-1-1z"/>',
 compass:'<circle cx="12" cy="12" r="9"/><path d="m15.5 8.5-2.1 4.9-4.9 2.1 2.1-4.9z"/>',
 shield:'<path d="M12 22c6-3 9-7 9-13V5l-9-3-9 3v4c0 6 3 10 9 13z"/><path d="m9 12 2 2 4-4"/>',
 'shield-alert':'<path d="M12 22c6-3 9-7 9-13V5l-9-3-9 3v4c0 6 3 10 9 13z"/><path d="M12 7v6m0 3h.01"/>',
 activity:'<path d="M2 12h5l3-8 4 16 3-8h5"/>',
 sparkles:'<path d="M12 3 13.8 8.2 19 10l-5.2 1.8L12 17l-1.8-5.2L5 10l5.2-1.8L12 3zM19 13l1 3 3 1-3 1-1 3-1-3-3-1 3-1zM5 3l.7 2.3L8 6l-2.3.7L5 9l-.7-2.3L2 6l2.3-.7z"/>',
 user:'<circle cx="12" cy="8" r="3.5"/><path d="M5 21v-2a7 7 0 0 1 14 0v2"/>',
 sun:'<circle cx="12" cy="12" r="4"/><path d="M12 2v2m0 16v2M2 12h2m16 0h2M5 5l1.5 1.5m11 11L19 19m0-14-1.5 1.5m-11 11L5 19"/>',
 moon:'<path d="M20.9 13.4A9 9 0 0 1 10.6 3.1 9 9 0 1 0 20.9 13.4z"/>',
 download:'<path d="M12 3v12m-5-5 5 5 5-5M4 17v4h16v-4"/>',
 battery:'<rect x="2" y="6" width="18" height="12" rx="3"/><path d="M23 10v4M5 10h10v4H5z"/>',
 locate:'<circle cx="12" cy="12" r="7"/><circle cx="12" cy="12" r="2.2"/><path d="M12 2v3m0 14v3M2 12h3m14 0h3"/>',
 phone:'<path d="M21 16.5v3a2 2 0 0 1-2.2 2A18 18 0 0 1 2.6 5.2 2 2 0 0 1 4.6 3h3l1.6 5-2 2a15 15 0 0 0 6.8 6.8l2-2z"/>',
 users:'<circle cx="9" cy="8" r="3"/><path d="M2 21v-2a7 7 0 0 1 14 0v2m1-15a3 3 0 0 1 0 6m2 2a6 6 0 0 1 3 5v2"/>',
 chevron:'<path d="m9 6 6 6-6 6"/>',
 lock:'<rect x="4" y="10" width="16" height="12" rx="3"/><path d="M8 10V6a4 4 0 0 1 8 0v4m-4 5v3"/>',
 search:'<circle cx="10.5" cy="10.5" r="6.5"/><path d="m16 16 5 5"/>',
 cross:'<path d="M9 3h6v6h6v6h-6v6H9v-6H3V9h6z"/>',
 plus:'<path d="M12 5v14M5 12h14"/>',minus:'<path d="M5 12h14"/>',
 globe:'<circle cx="12" cy="12" r="9"/><path d="M3 12h18M12 3a13 13 0 0 1 0 18m0-18a13 13 0 0 0 0 18"/>',
 x:'<path d="m6 6 12 12M18 6 6 18"/>',
 route:'<circle cx="6" cy="5" r="2"/><circle cx="18" cy="19" r="2"/><path d="M6 7v7a3 3 0 0 0 3 3h3a3 3 0 0 0 0-6h-1a3 3 0 0 1 0-6h5a2 2 0 0 1 2 2v10"/>',
 toolkit:'<rect x="3" y="7" width="18" height="14" rx="3"/><path d="M8 7V4h8v3M3 12h18m-12 0v3h6v-3"/>',
 info:'<circle cx="12" cy="12" r="9"/><path d="M12 11v6m0-10h.01"/>',
 watch:'<rect x="6" y="6" width="12" height="12" rx="3"/><path d="M9 6V2h6v4m-6 12v4h6v-4m-3-8v3h2"/>',
 bluetooth:'<path d="M12 2v20l6-6L6 8l12 8M12 2l6 6-12 8"/>',
 heart:'<path d="M20.8 8.6c0 4.8-8.8 10.8-8.8 10.8S3.2 13.4 3.2 8.6A4.6 4.6 0 0 1 12 7a4.6 4.6 0 0 1 8.8 1.6z"/>',
 drop:'<path d="M12 2S5 11 5 15a7 7 0 0 0 14 0c0-4-7-13-7-13z"/>',
 steps:'<ellipse cx="7.5" cy="6" rx="3" ry="4" transform="rotate(-20 7.5 6)"/><path d="m6 11 3 1 1 3-3 1z"/><ellipse cx="16.5" cy="15" rx="3" ry="4" transform="rotate(20 16.5 15)"/><path d="m15 20 3-1 1 2-3 1z"/>',
 back:'<path d="m14 6-6 6 6 6"/>',refresh:'<path d="M20 7v5h-5M4 17v-5h5M5 10a7 7 0 0 1 12-5l3 7M4 12l3 7a7 7 0 0 0 12-5"/>',
 send:'<path d="m3 3 19 9-19 9 4-9zM7 12h15"/>',siren:'<path d="M5 21h14v-3H5zM7 18v-7a5 5 0 0 1 10 0v7M12 2v3M3 8l2 2m16-2-2 2"/>',
 flashlight:'<path d="M8 3h8v5l-2 3v11h-4V11L8 8zM8 8h8"/>',
 message:'<path d="M21 11a8 8 0 0 1-8 8H7l-4 3V7a4 4 0 0 1 4-4h10a4 4 0 0 1 4 4z"/><path d="M7 9h10m-10 4h6"/>',
 trash:'<path d="M3 6h18M8 6V3h8v3M5 6l1 15h12l1-15m-10 4v7m4-7v7"/>'
};
const svg=name=>'<svg class="icon" viewBox="0 0 24 24" aria-hidden="true">'+(iconPaths[name]||iconPaths.info)+'</svg>';
function icons(root=document){qa('[data-icon]',root).forEach(el=>el.innerHTML=svg(el.dataset.icon))}
icons();
const tabs=[['home','home','Home'],['explore','compass','Explore'],['safety','shield','Safety'],['activity','activity','Activity'],['help','sparkles','Help AI']];
for(const nav of qa('.rail-nav,.bottom-nav')){
 for(const [id,ic,title] of tabs){const b=document.createElement('button');b.className='nav-button';b.dataset.go=id;b.innerHTML='<span class="nav-icon">'+svg(ic)+'</span><span>'+title+'</span>';nav.append(b);}
}
let currentPage='home', toastTimer;
function toast(message){$('toast').textContent=message;$('toast').hidden=false;clearTimeout(toastTimer);toastTimer=setTimeout(()=>$('toast').hidden=true,3500)}
function go(page){
 if(!$(page)||!$(page).classList.contains('page'))return;
 if(currentPage==='toolkit'&&page!=='toolkit'){stopSiren();stopTorch()}
 currentPage=page;qa('.page').forEach(el=>el.hidden=el.id!==page);
 const active=page==='contacts'||page==='medical'||page==='toolkit'?'safety':page==='profile'?'home':page;
 qa('.nav-button').forEach(el=>{el.classList.toggle('active',el.dataset.go===active);el.setAttribute('aria-current',el.dataset.go===active?'page':'false')});
 $('page-title').textContent=(tabs.find(t=>t[0]===page)?.[2]||({profile:'Profile',contacts:'Emergency contacts',medical:'Medical ID',toolkit:'Survival toolkit'})[page]||'RescueLink');
 $('page-context').textContent=page==='explore'?'Map and navigation':'Personal safety';
 if(page==='explore')requestAnimationFrame(()=>window.rescueMap?.show());
 if(page==='medical'){cardBack=false;renderCard()}
 if(page==='profile'||page==='contacts'||page==='medical')renderProtected();
 if(page==='activity')renderHistory();
 window.scrollTo(0,0);
}
function setTheme(theme){
 document.documentElement.dataset.theme=theme;
 document.querySelector('meta[name=theme-color]').content=theme==='dark'?'#080808':'#f5f5f6';
 $('theme-toggle').innerHTML=svg(theme==='dark'?'sun':'moon');
 try{localStorage.setItem('rescuelink-theme',theme)}catch{}
}
try{setTheme(localStorage.getItem('rescuelink-theme')==='light'?'light':'dark')}catch{setTheme('dark')}
function modal(html){const d=$('dialog');$('dialog-inner').innerHTML=html;icons($('dialog-inner'));if(!d.open)d.showModal();return $('dialog-inner')}
function closeModal(){$('dialog').close();$('dialog-inner').replaceChildren()}
$('dialog').addEventListener('click',e=>{if(e.target===$('dialog'))closeModal()});
$('dialog').addEventListener('close',()=>{if(!$('dialog').open)$('dialog-inner').replaceChildren()});
function confirmAction(title,message,yes,action){
 modal('<h2>'+esc(title)+'</h2><p>'+esc(message)+'</p><div class="button-row"><button class="button outline" data-close>Cancel</button><button id="confirm-action" class="button primary">'+esc(yes)+'</button></div>');
 $('confirm-action').onclick=()=>{closeModal();action()};
}
let installPrompt=null;
window.addEventListener('beforeinstallprompt',e=>{e.preventDefault();installPrompt=e});
async function installApp(){
 if(installPrompt){try{await installPrompt.prompt();await installPrompt.userChoice}catch{}installPrompt=null;return}
 modal('<h2>Install RescueLink</h2><p><strong>Android:</strong> open this link in Chrome, tap the browser ⋮ menu and choose Install app or Add to Home screen.</p><p><strong>iPhone:</strong> open in Safari, tap Share and choose Add to Home Screen.</p><p>Offline access requires the first successful online load. Installation availability depends on your browser and host.</p><button class="button primary full" data-close>Got it</button>')
}

// Device-local AES-GCM encrypted vault. No credentials or personal records leave this browser.
const VAULT_KEY='rescuelink-vault-v1';
const blank=()=>({profile:{name:'',dob:'',phone:'',email:'',address:'',disability:'',photo:''},medical:{blood:'',allergies:'',conditions:'',medicines:'',notes:''},contacts:[],incidents:[],ids:{aadhaar:{number:'',front:'',back:''},abha:{number:'',front:'',back:''}}});
let state=blank(), key=null, salt=null, vaultBlob=null, saveChain=Promise.resolve(), photoDraft='', cardBack=false, vaultGeneration=0;
try{vaultBlob=JSON.parse(localStorage.getItem(VAULT_KEY)||'null')}catch{vaultBlob=null}
const b64=bytes=>{let s='';for(let i=0;i<bytes.length;i+=8192)s+=String.fromCharCode(...bytes.subarray(i,i+8192));return btoa(s)};
const unb64=text=>Uint8Array.from(atob(text),c=>c.charCodeAt(0));
const vaultOpen=()=>!!key;
async function derive(pass,saltBytes){
 const seed=await crypto.subtle.importKey('raw',new TextEncoder().encode(pass),'PBKDF2',false,['deriveKey']);
 return crypto.subtle.deriveKey({name:'PBKDF2',salt:saltBytes,iterations:310000,hash:'SHA-256'},seed,{name:'AES-GCM',length:256},false,['encrypt','decrypt']);
}
async function writeState(nextState,keyNow,saltNow){
 const iv=crypto.getRandomValues(new Uint8Array(12)), payload=new TextEncoder().encode(JSON.stringify(nextState));
 const cipher=await crypto.subtle.encrypt({name:'AES-GCM',iv},keyNow,payload);
 const record={v:1,salt:b64(saltNow),iv:b64(iv),data:b64(new Uint8Array(cipher))};
 localStorage.setItem(VAULT_KEY,JSON.stringify(record));vaultBlob=record;
}
async function saveState(next,success){
 if(!key){toast('Unlock your private vault first.');return false}
 const snapshot=JSON.parse(JSON.stringify(next)), k=key,s=salt,g=vaultGeneration;
 const job=saveChain.catch(()=>{}).then(async()=>{if(g!==vaultGeneration||k!==key)throw Error('Vault locked');await writeState(snapshot,k,s)});
 saveChain=job;
 try{await job;if(g!==vaultGeneration)return false;state=snapshot;if(success)toast(success);renderAll();return true}catch(e){toast('Could not save. Your storage may be full or unavailable.');return false}
}
function requireVault(){if(vaultOpen())return true;openVault();return false}
function openVault(){
 if(vaultOpen()){toast('Private vault is already unlocked');return}
 if(!window.isSecureContext||!crypto.subtle){modal('<h2>Secure storage unavailable</h2><p>Open RescueLink in an HTTPS browser to use encrypted storage.</p><button class="button primary" data-close>Close</button>');return}
 const existing=!!vaultBlob;
 modal('<h2>'+(existing?'Unlock private vault':'Create private vault')+'</h2><p>'+(existing?'Enter the passphrase you created on this device.':'Save your profile, emergency contacts and health card in this browser with AES-GCM encryption. Nothing is synced to a server. Use a strong passphrase you can remember; it cannot be recovered. SOS and the emergency dial remain available without unlocking.')+'</p><form id="vault-form" class="stack"><label>Passphrase<input id="vault-pass" type="password" required minlength="8" autocomplete="'+(existing?'current-password':'new-password')+'" placeholder="At least 8 characters"></label>'+(existing?'':'<label>Confirm passphrase<input id="vault-confirm" type="password" required minlength="8" autocomplete="new-password"></label>')+'<p id="vault-error" class="danger-text" role="alert"></p><button type="submit" class="button primary full">'+(existing?'Unlock':'Create vault')+'</button><button type="button" class="button outline full" data-close>Cancel</button></form>');
 $('vault-form').onsubmit=async e=>{
  e.preventDefault();const pass=$('vault-pass').value,err=$('vault-error'),btn=q('button[type=submit]',e.target);if(!existing&&pass!==$('vault-confirm').value){err.textContent='Passphrases do not match.';return}
  btn.disabled=true;btn.textContent='Please wait…';
  try{
   const newSalt=existing?unb64(vaultBlob.salt):crypto.getRandomValues(new Uint8Array(16)),newKey=await derive(pass,newSalt);
   let next=blank();
   if(existing){const decrypted=await crypto.subtle.decrypt({name:'AES-GCM',iv:unb64(vaultBlob.iv)},newKey,unb64(vaultBlob.data));const p=JSON.parse(new TextDecoder().decode(decrypted));next={...blank(),...p,profile:{...blank().profile,...p.profile},medical:{...blank().medical,...p.medical},ids:{aadhaar:{...blank().ids.aadhaar,...p.ids?.aadhaar},abha:{...blank().ids.abha,...p.ids?.abha}}}}
   else await writeState(next,newKey,newSalt);
   state=next;key=newKey;salt=newSalt;vaultGeneration++;photoDraft='';sessionSOS=state.incidents.find(i=>!i.end)||null;closeModal();renderAll();toast(existing?'Vault unlocked':'Private vault created');
  }catch{if(err.isConnected){err.textContent=existing?'Incorrect passphrase or damaged vault.':'Could not create secure storage.';btn.disabled=false;btn.textContent=existing?'Unlock':'Create vault'}}
 };
}
function lockVault(){
 if(!vaultOpen())return;
 if(sessionSOS&&!sessionSOS.end){toast('End the active emergency before locking the vault.');return}
 vaultGeneration++;key=null;salt=null;state=blank();photoDraft='';sessionSOS=null;closeModal();renderAll();toast('Vault locked')
}
function eraseVault(){
 if(!vaultBlob)return;
 confirmAction('Erase local data?','Your saved profile, contacts, incident history, and documents will be permanently removed from this browser. This cannot be undone.','Erase',()=>{saveChain.catch(()=>{}).finally(()=>{try{localStorage.removeItem(VAULT_KEY);vaultBlob=null;key=null;salt=null;vaultGeneration++;state=blank();photoDraft='';sessionSOS=null;renderAll();toast('Local data erased')}catch{toast('Could not erase local data')}})})
}
const phoneClean=value=>String(value||'').replace(/[^+0-9]/g,'');
function validPhone(value){const x=phoneClean(value);return /^\+?\d{7,15}$/.test(x)}
function age(dob){if(!dob)return null;const d=new Date(dob+'T00:00:00'),now=new Date();if(Number.isNaN(+d)||d>now)return null;let n=now.getFullYear()-d.getFullYear();if(now.getMonth()<d.getMonth()||now.getMonth()===d.getMonth()&&now.getDate()<d.getDate())n--;return n>=0&&n<=125?n:null}
function missingProfile(p){return [!p.photo&&'photo',!p.name.trim()&&'name',age(p.dob)===null&&'date of birth',!validPhone(p.phone)&&'phone',!/^\S+@\S+\.\S+$/.test(p.email)&&'email',!p.address.trim()&&'address'].filter(Boolean)}
function portrait(p){return p.photo?'<img src="'+esc(p.photo)+'" alt="Profile photo">':p.name?esc(p.name.split(/\s+/).slice(0,2).map(s=>s[0]).join('').toUpperCase()):svg('user')}
function idMask(value){return value?'•••• •••• '+value.slice(-4):'Not added'}
function cardBrand(){return '<div class="card-brand"><img src="./icon-192.png" alt=""><div><strong>RescueLink.</strong><small>Personal health card</small></div><span class="card-type">MEDICAL ID</span></div>'}
function field(label,value){return '<div><small>'+esc(label)+'</small><strong>'+esc(value||'Not added')+'</strong></div>'}
function cardHtml(back=false,home=false){
 const p=state.profile,m=state.medical;
 if(back)return cardBrand()+'<h2 class="back-label">Emergency information</h2><div class="card-fields">'+field('ALLERGIES',m.allergies)+field('KNOWN CONDITIONS',m.conditions)+field('MEDICATIONS',m.medicines)+field('ASSISTANCE',p.disability)+field('NOTES',m.notes)+field('TRUSTED CONTACT',state.contacts[0]?state.contacts[0].name+' · '+state.contacts[0].phone:'')+'</div><div class="card-footer">Personal record · Not an official medical document</div>';
 return cardBrand()+'<div class="card-person"><div class="card-photo">'+portrait(p)+'</div><div><h2>'+esc(p.name||'Your full name')+'</h2><p>'+esc([p.dob,age(p.dob)!==null?'Age '+age(p.dob):''].filter(Boolean).join(' · ')||'Date of birth · Age')+'</p><p class="blood">Blood group · '+esc(m.blood||'—')+'</p></div></div><div class="card-fields">'+field('PHONE',p.phone)+field('EMAIL',p.email)+field('AADHAAR',idMask(state.ids.aadhaar.number))+field('ABHA',idMask(state.ids.abha.number))+'</div><div class="card-footer">'+(home?'Tap to open your health card':'Personal record · Not an official identity document')+'</div>';
}
function renderCard(){$('home-card').innerHTML=cardHtml(false,true);$('medical-card').innerHTML=cardHtml(cardBack,false);$('flip-card').innerHTML=svg('refresh')+(cardBack?' Show front':' Flip card')}
function gate(id,phrase){$(id).innerHTML=vaultOpen()?'':'<div class="notice"><span>'+svg('lock')+'</span><div><strong>'+esc(vaultBlob?'Private vault locked':'Private vault required')+'</strong><p>'+esc(phrase)+'</p></div><button class="button primary compact" data-action="vault">'+(vaultBlob?'Unlock':'Set up')+'</button></div>'}
function renderProtected(){
 const isOpen=vaultOpen();
 qa('.protected').forEach(el=>el.hidden=!isOpen);
 gate('profile-gate','Save personal details in your encrypted local vault.');gate('contact-gate','Save trusted contacts privately.');gate('medical-gate','Save health details and original document images privately.');
 const p=state.profile, missing=missingProfile(p),complete=isOpen&&missing.length===0;
 $('avatar').classList.toggle('complete',complete);$('avatar').innerHTML=portrait(p);
 $('profile-photo').classList.toggle('complete',complete);$('profile-photo').innerHTML=portrait(p);
 $('profile-name').textContent=p.name||'Your name';
 $('completion-text').classList.toggle('complete',complete);$('completion-text').textContent=complete?'● Profile complete':isOpen?'● Profile incomplete':'● Profile not unlocked';
 $('completion-detail').textContent=isOpen&&missing.length?'Add '+missing.join(', ')+'.':'';
 $('vault-action').textContent=isOpen?'Vault unlocked':vaultBlob?'Unlock vault':'Set up vault';$('vault-action').disabled=isOpen;$('lock-button').hidden=!isOpen;$('delete-vault').hidden=!vaultBlob;
 $('vault-description').textContent=isOpen?'Encrypted local data is unlocked on this device. Lock before sharing the device.':vaultBlob?'Your data is encrypted and locked.':'Create an encrypted local vault. A forgotten passphrase cannot be recovered.';
 $('vault-notice').hidden=isOpen;
 $('vault-notice').querySelector('strong').textContent=vaultBlob?'Your private vault is locked.':'Your information stays on this device.';
 $('vault-notice').querySelector('p').textContent=vaultBlob?'Unlock to access saved contacts and personal details.':'Set up an encrypted local vault to save your profile and emergency contacts.';
 $('vault-notice').querySelector('button').textContent=vaultBlob?'Unlock':'Set up';
 for(const [k,v] of Object.entries(p)){const input=$('profile-form').elements.namedItem(k);if(input&&k!=='photo')input.value=v||''}
 for(const [k,v] of Object.entries(state.medical)){const input=$('medical-form').elements.namedItem(k);if(input)input.value=v||''}
 if(!isOpen){$('photo-input').value='';photoDraft=''}
 renderContacts();renderIdentity();renderCard()
}
async function resizePhoto(file,maxSide=960,limit=750000){
 if(!file||!/^image\/(jpeg|png|webp|heic|heif|avif)$/i.test(file.type)||file.size>16000000)throw Error('Choose a supported image under 16 MB');
 const url=URL.createObjectURL(file);
 try{
  const img=new Image();img.src=url;await img.decode();
  if(!img.width||!img.height)throw Error('Image unavailable');
  const s=Math.min(1,maxSide/Math.max(img.width,img.height)),canvas=document.createElement('canvas');canvas.width=Math.round(img.width*s);canvas.height=Math.round(img.height*s);const ctx=canvas.getContext('2d');ctx.fillStyle='#fff';ctx.fillRect(0,0,canvas.width,canvas.height);ctx.drawImage(img,0,0,canvas.width,canvas.height);
  let quality=.86,data=canvas.toDataURL('image/jpeg',quality);
  while(data.length>limit&&quality>.42){quality-=.1;data=canvas.toDataURL('image/jpeg',quality)}
  if(data.length>limit)throw Error('Image too large');
  return data;
 }finally{URL.revokeObjectURL(url)}
}
$('photo-input').addEventListener('change',async e=>{
 if(!key)return;
 try{photoDraft=await resizePhoto(e.target.files[0],480,250000);$('profile-photo').innerHTML='<img src="'+esc(photoDraft)+'" alt="Selected portrait">';toast('Photo ready. Save profile to keep it.')}catch(err){toast(err.message||'Image unavailable')}
});
$('profile-form').addEventListener('submit',async e=>{
 e.preventDefault();if(!requireVault())return;
 const f=new FormData(e.target),p={...state.profile};for(const k of ['name','dob','phone','email','address','disability'])p[k]=String(f.get(k)||'').trim();
 if(p.dob&&age(p.dob)===null){toast('Enter a valid date of birth');return}
 if(p.phone&&!validPhone(p.phone)){toast('Enter a valid phone number');return}
 if(photoDraft)p.photo=photoDraft;
 if(await saveState({...state,profile:p},'Profile saved')){$('photo-input').value='';photoDraft=''}
});
$('medical-form').addEventListener('submit',async e=>{e.preventDefault();if(!requireVault())return;const f=new FormData(e.target),m={};for(const k of Object.keys(state.medical))m[k]=String(f.get(k)||'').trim();await saveState({...state,medical:m},'Medical details saved')});
function renderContacts(){
 $('contact-count').textContent=vaultOpen()?state.contacts.length+' trusted contact'+(state.contacts.length===1?'':'s'):'Set up trusted contacts';
 if(!vaultOpen()){$('contact-list').replaceChildren();return}
 $('contact-list').innerHTML=state.contacts.length?state.contacts.map(c=>'<article class="panel contact-item"><div class="square-icon">'+svg('user')+'</div><div style="flex:1;min-width:0"><strong>'+esc(c.name)+'</strong><p>'+esc([c.relation,c.phone].filter(Boolean).join(' · '))+'</p></div><div class="row-actions"><a class="icon-btn" href="tel:'+esc(phoneClean(c.phone))+'" aria-label="Call contact">'+svg('phone')+'</a><button class="icon-btn" data-action="contact-sms" data-id="'+esc(c.id)+'" aria-label="Open SMS">'+svg('message')+'</button><button class="icon-btn" data-action="remove-contact" data-id="'+esc(c.id)+'" aria-label="Remove contact">'+svg('trash')+'</button></div></article>').join(''):'<div class="panel"><h2>No contacts yet</h2><p class="muted">Add someone you trust.</p></div>';
}
async function addContact(name,phone,relation=''){
 if(!requireVault())return false;
 name=name.trim();phone=phone.trim();
 if(!name||!validPhone(phone)){toast('Enter a name and valid phone number.');return false}
 if(state.contacts.length>=20){toast('Maximum 20 contacts.');return false}
 if(state.contacts.some(c=>phoneClean(c.phone)===phoneClean(phone))){toast('This number is already saved');return false}
 const id=crypto.randomUUID?.()||String(Date.now());
 return saveState({...state,contacts:[...state.contacts,{id,name,phone,relation:relation.trim()}]},'Trusted contact added');
}
$('contact-form').addEventListener('submit',async e=>{e.preventDefault();const f=new FormData(e.target);if(await addContact(String(f.get('name')),String(f.get('phone')),String(f.get('relation')||'')))e.target.reset()});
$('contact-picker').hidden=!(navigator.contacts&&navigator.contacts.select);
async function chooseContact(){try{const items=await navigator.contacts.select(['name','tel'],{multiple:false});const item=items[0];if(item)await addContact(item.name?.[0]||'Trusted contact',item.tel?.[0]||'')}catch{toast('Contact picker unavailable or cancelled')}}
function renderIdentity(){
 if(!key){$('identity-cards').replaceChildren();return}
 $('identity-cards').innerHTML=['aadhaar','abha'].map(group=>{
  const d=state.ids[group],name=group==='aadhaar'?'Aadhaar':'ABHA',saved=!!(d.front||d.back);
  return '<article class="panel identity-card"><div class="health-card"><div class="card-brand"><div><strong>'+name+'</strong><small>Original document</small></div><span class="card-type">'+(saved?'Saved':'Not added')+'</span></div><div class="card-person"><div class="card-photo">'+svg('lock')+'</div><div><h2>'+esc(idMask(d.number))+'</h2><p>'+(d.front?'Front saved':'Front not added')+' · '+(d.back?'Back saved':'Back not added')+'</p></div></div><div class="card-footer">Private local import · Not an issued ID</div></div><div class="button-row"><button class="button outline" data-action="id-number" data-group="'+group+'">Edit number</button><button class="button primary" data-action="id-view" data-group="'+group+'" '+(!saved?'disabled':'')+'>Open card</button></div><div class="button-row"><button class="button outline" data-action="id-import" data-group="'+group+'" data-side="front">'+(d.front?'Replace front':'Add front')+'</button><button class="button outline" data-action="id-import" data-group="'+group+'" data-side="back">'+(d.back?'Replace back':'Add back')+'</button></div><input class="id-file" data-group="'+group+'" data-side="front" type="file" accept="image/*" hidden><input class="id-file" data-group="'+group+'" data-side="back" type="file" accept="image/*" hidden></article>';
 }).join('');
}
function idNumber(group){
 if(!requireVault()||!state.ids[group])return;const title=group==='aadhaar'?'Aadhaar':'ABHA',max=group==='aadhaar'?12:14;
 modal('<h2>'+title+' number</h2><p>Optional. Saved encrypted on this device; only its last four digits appear on your health card.</p><form id="id-number-form" class="stack"><label>'+title+' number<input type="password" name="number" inputmode="numeric" maxlength="'+max+'" value="'+esc(state.ids[group].number)+'" autocomplete="off"></label><div class="button-row"><button class="button outline" type="button" data-close>Cancel</button><button class="button primary" type="submit">Save</button></div></form>');
 $('id-number-form').onsubmit=async e=>{e.preventDefault();const n=String(new FormData(e.target).get('number')||'').replace(/\s/g,'');if(n&&(!/^\d+$/.test(n)||n.length!==max)){toast('Enter '+max+' digits or leave blank.');return}const ids={...state.ids,[group]:{...state.ids[group],number:n}};if(await saveState({...state,ids},'Number saved'))closeModal()}
}
function viewId(group,side){
 if(!key||!state.ids[group])return;const d=state.ids[group],which=side||(d.front?'front':'back'),title=group==='aadhaar'?'Aadhaar':'ABHA';
 modal('<h2>'+title+' · '+which+'</h2><p>Original uploaded document. Keep this screen private.</p>'+(d[which]?'<img class="id-image" src="'+esc(d[which])+'" alt="'+title+' '+which+' document">':'<div class="panel center">No image uploaded</div>')+'<div class="button-row"><button class="button outline" data-action="id-view" data-group="'+group+'" data-side="front" '+(which==='front'?'disabled':'')+'>Front</button><button class="button outline" data-action="id-view" data-group="'+group+'" data-side="back" '+(which==='back'?'disabled':'')+'>Back</button></div><button class="text-btn danger-text" data-action="id-remove" data-group="'+group+'" data-side="'+which+'" '+(!d[which]?'disabled':'')+'>Remove this image</button><button class="button primary" data-close>Close</button>');
}
document.addEventListener('change',async e=>{
 const el=e.target;if(!el.classList.contains('id-file')||!key||!el.files?.[0])return;const {group,side}=el.dataset;
 if(!state.ids[group]||!['front','back'].includes(side))return;
 try{const image=await resizePhoto(el.files[0],1300,650000);if(!key)return;await saveState({...state,ids:{...state.ids,[group]:{...state.ids[group],[side]:image}}},'Document image saved privately')}catch(err){toast(err.message||'Could not save image')}
});

// GPS stays local unless explicitly included in a message or route.
let watchId=null,lastFix=null,gpsMessage='Enable GPS to see your position.';
function freshFix(){return lastFix&&Date.now()-lastFix.time<120000?lastFix:null}
function renderGps(){
 const f=freshFix(),on=watchId!==null,label=f?'GPS ready':on?'GPS locating':'GPS off';
 $('gps-status').textContent=label;$('gps-dot').className='status-dot '+(f?'':on?'orange':'neutral');$('gps-pill').textContent=f?'Live':on?'Locating':'Off';$('gps-details').textContent=f?'Location updated · accuracy ±'+Math.round(f.accuracy)+' m':gpsMessage;
 $('gps-coords').hidden=!f;if(f)$('gps-coords').textContent=f.lat.toFixed(5)+', '+f.lon.toFixed(5);
 $('gps-button').textContent=on?'Stop GPS':'Enable GPS';
}
function requestGps(){
 if(watchId!==null)return;
 if(!navigator.geolocation||!window.isSecureContext){toast('GPS needs a secure browser that supports location.');return}
 gpsMessage='Requesting location permission…';
 watchId=navigator.geolocation.watchPosition(p=>{
  lastFix={lat:p.coords.latitude,lon:p.coords.longitude,accuracy:p.coords.accuracy,time:p.timestamp};gpsMessage='Location available';renderGps();window.rescueMap?.updateGps(lastFix);
 },err=>{gpsMessage=err.code===1?'Location permission denied. Enable it in browser settings.':'GPS unavailable or timed out.';if(err.code===1){navigator.geolocation.clearWatch(watchId);watchId=null}renderGps();toast(gpsMessage)},{enableHighAccuracy:true,maximumAge:15000,timeout:16000});renderGps();
}
function stopGps(){if(watchId!==null)navigator.geolocation.clearWatch(watchId);watchId=null;lastFix=null;gpsMessage='Location tracking stopped.';renderGps();window.rescueMap?.updateGps(null)}
function renderNetwork(){const on=navigator.onLine;$('online-status').textContent=on?'Online':'Offline';$('rail-status').textContent=on?'Online':'Offline';for(const id of ['online-dot','rail-online'])$(id).className='status-dot '+(on?'':'neutral');window.rescueMap?.network(on)}
window.addEventListener('online',renderNetwork);window.addEventListener('offline',renderNetwork);
if(navigator.getBattery)navigator.getBattery().then(b=>{const update=()=>$('battery-status').textContent=Math.round(b.level*100)+'%';update();b.addEventListener('levelchange',update)}).catch(()=>{});

// SOS only prepares messages. The phone user must send or call.
let sessionSOS=null;
function makeMessage(includeLocation=false){const n=state.profile.name||'I';const f=includeLocation?freshFix():null;return 'EMERGENCY: '+(n==='I'?'I need help.':n+' needs help.')+' Please contact me immediately.'+(f?' Location: https://www.openstreetmap.org/?mlat='+f.lat.toFixed(5)+'&mlon='+f.lon.toFixed(5)+'#map=16/'+f.lat.toFixed(5)+'/'+f.lon.toFixed(5):'')}
function smsUri(phone,text){return 'sms:'+phoneClean(phone)+( /iPhone|iPad|iPod/i.test(navigator.userAgent)?'&body=':'?body=')+encodeURIComponent(text)}
async function copyText(text){try{await navigator.clipboard.writeText(text);toast('Message copied')}catch{modal('<h2>Copy this message</h2><div class="message-preview">'+esc(text)+'</div><button class="button primary" data-close>Close</button>')}}
function sosPrompt(){
 if(sessionSOS&&!sessionSOS.end){showSOSActions(sessionSOS.includeLocation);return}
 const f=freshFix();
 modal('<h2>Activate SOS?</h2><p>This prepares an emergency message and records a local incident. RescueLink cannot automatically send SMS or dispatch emergency services.</p><label class="check"><input type="checkbox" id="include-gps" '+(f?'checked':'disabled')+'> Include '+(f?'current GPS location':'GPS (not available)')+'</label><div class="button-row"><button class="button outline" data-close>Cancel</button><button class="button danger" id="activate-sos">Activate SOS</button></div><a class="button outline full" href="tel:112">Call 112 now</a>');
 $('activate-sos').onclick=async()=>{const include=$('include-gps').checked;
  sessionSOS={id:crypto.randomUUID?.()||String(Date.now()),start:Date.now(),end:0,includeLocation:include};
  closeModal();renderSOS();
  if(key)await saveState({...state,incidents:[sessionSOS,...state.incidents].slice(0,100)});
  showSOSActions(include);
 };
}
function showSOSActions(include){
 const message=makeMessage(include),contacts=state.contacts;
 modal('<h2>Emergency message ready</h2><p>Choose each trusted contact. Your messaging app opens with this text; tap Send there. No message is sent automatically.</p><div class="message-preview">'+esc(message)+'</div><div id="sos-actions" class="stack">'+(contacts.length?contacts.map(c=>'<div class="contact-item"><div><strong>'+esc(c.name)+'</strong><p>'+esc(c.phone)+'</p></div><div class="row-actions"><a class="button outline compact" href="'+esc(smsUri(c.phone,message))+'">SMS</a><a class="button outline compact" href="tel:'+esc(phoneClean(c.phone))+'">Call</a></div></div>').join(''):'<p>No unlocked trusted contacts. Copy the message and send it yourself, or call emergency services.</p>')+'</div><button class="button primary" id="copy-sos">Copy message</button><a class="button danger full" href="tel:112">Call 112 · India</a><button class="button outline" data-close>Close</button>');
 $('copy-sos').onclick=()=>copyText(message)
}
function renderSOS(){const active=!!(sessionSOS&&!sessionSOS.end);$('sos-button').classList.toggle('active',active);$('sos-state').textContent=active?'SOS active':'Ready';$('sos-instruction').textContent=active?'Tap SOS to reopen emergency message and contact actions.':'Prepare an emergency message and call trusted contacts.';$('end-sos').hidden=!active;renderHistory()}
async function endSOS(){if(!sessionSOS)return;const finish={...sessionSOS,end:Date.now()};sessionSOS=null;if(key)await saveState({...state,incidents:state.incidents.map(i=>i.id===finish.id?finish:i)},'Emergency ended');else toast('Emergency ended');renderSOS()}
function renderHistory(){
 const list=state.incidents.length?state.incidents:sessionSOS?[sessionSOS]:[];
 $('history-list').innerHTML=list.length?list.map(i=>'<div class="history-item"><div><strong>SOS incident</strong><p>'+esc(new Date(i.start).toLocaleString())+'</p></div><span class="pill '+(!i.end?'red-pill':'')+'">'+(i.end?'Resolved':'Active')+'</span></div>').join(''):'<p class="muted">No recorded incidents.'+(key?'':' Unlock your vault to access saved history.')+'</p>'
}

// Web Bluetooth: only actual notifications from compatible standard services.
let bleDevice=null,heartTime=0,oxygenTime=0,batteryReading=null,bleGen=0,connecting=false;
function resetVitals(){heartTime=oxygenTime=0;batteryReading=null;$('heart-value').innerHTML='— <small>bpm</small>';$('oxygen-value').innerHTML='— <small>%</small>';$('heart-note').textContent='Waiting for sensor';$('oxygen-note').textContent='Waiting for sensor'}
function updateMetric(which,value){const time=Date.now();if(which==='heart'){heartTime=time;$('heart-value').innerHTML=esc(Math.round(value))+' <small>bpm</small>';$('heart-note').textContent='Live BLE reading'}else{oxygenTime=time;$('oxygen-value').innerHTML=esc(Math.round(value))+' <small>%</small>';$('oxygen-note').textContent='Live BLE reading'}}
function sf(v,offset){if(v.byteLength<offset+2)return null;const a=v.getUint16(offset,true);if([0x07fe,0x07ff,0x0800,0x0801,0x0802].includes(a))return null;let m=a&4095,e=a>>12;if(m>=2048)m-=4096;if(e>=8)e-=16;const n=m*Math.pow(10,e);return Number.isFinite(n)?n:null}
async function bleConnect(){
 if(connecting||bleDevice?.gatt?.connected)return;
 if(!navigator.bluetooth){toast('Web Bluetooth is not supported in this browser. Try Chrome on Android.');return}
 connecting=true;$('ble-connect').disabled=true;$('device-status').textContent='Choose a device…';resetVitals();const generation=++bleGen;
 try{
  const device=await navigator.bluetooth.requestDevice({acceptAllDevices:true,optionalServices:[0x180d,0x1822,0x180f]});
  if(generation!==bleGen)return;
  bleDevice=device;device.addEventListener('gattserverdisconnected',()=>{if(bleDevice===device){bleDevice=null;resetVitals();renderBle('Device disconnected')}});
  $('device-name').textContent=device.name||'Bluetooth device';$('device-status').textContent='Connecting…';
  const server=await device.gatt.connect();if(generation!==bleGen){device.gatt.disconnect();return}
  renderBle('Connected');
  let supported=0;
  try{const s=await server.getPrimaryService(0x180d),ch=await s.getCharacteristic(0x2a37);ch.addEventListener('characteristicvaluechanged',e=>{if(bleDevice!==device)return;const v=e.target.value;if(v.byteLength<2)return;const hr=v.getUint8(0)&1?(v.byteLength>=3?v.getUint16(1,true):null):v.getUint8(1);if(hr!==null&&hr>=1&&hr<=300)updateMetric('heart',hr)});await ch.startNotifications();supported++}catch{}
  try{const s=await server.getPrimaryService(0x1822);for(const id of [0x2a5e,0x2a5f]){try{const ch=await s.getCharacteristic(id);ch.addEventListener('characteristicvaluechanged',e=>{if(bleDevice!==device)return;const v=e.target.value;if(v.byteLength<5)return;const flags=v.getUint8(0);if(id===0x2a5e?(flags&6)!==0:(flags&12)!==0)return;const oxygen=sf(v,1),pulse=sf(v,3);if(oxygen!==null&&oxygen>=0&&oxygen<=100)updateMetric('oxygen',oxygen);if(pulse!==null&&pulse>=1&&pulse<=300)updateMetric('heart',pulse)});await ch.startNotifications();supported++}catch{}}}catch{}
  try{const s=await server.getPrimaryService(0x180f),ch=await s.getCharacteristic(0x2a19),v=await ch.readValue(),pct=v.getUint8(0);if(pct<=100)batteryReading=pct}catch{}
  if(bleDevice===device)renderBle(supported?'Connected · Waiting for readings':'Connected · No supported live sensor service')
 }catch{if(bleDevice?.gatt?.connected)bleDevice.gatt.disconnect();bleDevice=null;resetVitals();renderBle('Connection unavailable or cancelled')}
 finally{connecting=false;$('ble-connect').disabled=false}
}
function renderBle(message){
 const connected=!!bleDevice?.gatt?.connected;
 $('device-name').textContent=connected?(bleDevice.name||'Bluetooth device'):'Connect a device';$('device-status').textContent=connected?(message||'Connected')+(batteryReading!==null?' · Battery '+batteryReading+'%':''):(message||'Not connected');$('device-dot').className='status-dot '+(connected?'':'neutral');$('ble-connect').hidden=connected;$('ble-disconnect').hidden=!connected;
}
function bleDisconnect(){bleGen++;if(bleDevice?.gatt?.connected)bleDevice.gatt.disconnect();bleDevice=null;resetVitals();renderBle('Disconnected')}
setInterval(()=>{if(heartTime&&Date.now()-heartTime>30000)$('heart-note').textContent='Last reading · stale';if(oxygenTime&&Date.now()-oxygenTime>30000)$('oxygen-note').textContent='Last reading · stale';renderGps()},5000);

// Offline first aid prompt matching; no diagnosis or medication suggestions.
const guides=[
 {name:'Severe bleeding',match:/severe bleed|heavy bleed|bleed(?:ing)? (?:that )?won.t stop|blood spurting|bleeding a lot/i,answer:'Call emergency services immediately. If safe, maintain firm direct pressure with a clean dressing or cloth. If an object is embedded, do not remove it; apply pressure around it instead. Follow the call handler’s instructions.'},
 {name:'Minor cut',match:/cut|wound|graze|scratch|bleed/i,answer:'Wash your hands. Stop bleeding with steady pressure, rinse a minor wound with clean water and cover it with a sterile dressing. Seek urgent care if the wound is deep, contaminated, from a bite, or the bleeding does not stop.'},
 {name:'Burn',match:/burn|scald/i,answer:'Cool the burned area under cool running water for at least 20 minutes. Remove nearby jewellery or clothing only if not stuck to the skin. Cover loosely with a clean dressing. Avoid ice, creams and household remedies. Get medical help for serious burns.'},
 {name:'Dizziness',match:/dizz|lightheaded|vertigo|off.balance/i,answer:'Sit or lie down somewhere safe until the dizziness settles. Rise slowly and avoid driving or climbing. If fully alert, sip water. Seek medical care if it persists or returns. Call emergency services for chest pain, trouble breathing, collapse, or sudden weakness or speech difficulty.'},
 {name:'Emergency signs',match:/chest pain|can.t breathe|cannot breathe|breathing difficulty|unconscious|not breathing|stroke|collapse|fainting|seizure|choking|sudden weakness|slurred speech/i,answer:'This may be an emergency. Call your local emergency number immediately (112 in India). Stay with the person if it is safe, and follow the emergency dispatcher’s instructions. Do not delay by using this guide.'}
];
for(const g of guides){const b=document.createElement('button');b.textContent=g.name;b.onclick=()=>helpAnswer(g.name,g);$('help-chips').append(b)}
function helpAnswer(text,chosen=null){
 if(!text.trim())return;
 const g=chosen||guides[4].match.test(text)&&guides[4]||guides.find(x=>x.match.test(text));
 for(const [role,content] of [['user',text],['assistant',g?.answer||'I cannot safely identify a condition from that description. If symptoms are severe, sudden or worsening, seek urgent professional help. Otherwise contact a qualified clinician or choose a first-aid topic above.']]){const item=document.createElement('div');item.className='chat-bubble '+(role==='user'?'user':'');item.textContent=content;$('chat').append(item)}
 while($('chat').children.length>22)$('chat').firstElementChild.remove();$('chat').scrollTop=$('chat').scrollHeight
}
$('help-form').addEventListener('submit',e=>{e.preventDefault();const text=$('help-input').value.trim();if(text)helpAnswer(text);$('help-input').value=''});

// User-triggered toolkit; no background camera or audio.
let sirenContext=null,sirenOsc=null,sirenTimer=null,sirenSweep=null,torchStream=null;
async function toggleSiren(){
 if(sirenOsc){stopSiren();return}
 try{const AudioCtx=window.AudioContext||window.webkitAudioContext;if(!AudioCtx)throw Error();sirenContext=new AudioCtx();await sirenContext.resume();const gain=sirenContext.createGain();gain.gain.value=.12;sirenOsc=sirenContext.createOscillator();sirenOsc.type='triangle';sirenOsc.frequency.value=640;sirenOsc.connect(gain).connect(sirenContext.destination);sirenOsc.start();let high=false;sirenSweep=setInterval(()=>{if(sirenOsc){high=!high;sirenOsc.frequency.setTargetAtTime(high?1100:640,sirenContext.currentTime,.1)}},650);sirenTimer=setTimeout(stopSiren,30000);$('siren-button').textContent='Stop siren'}catch{toast('Audio alert unavailable')}
}
function stopSiren(){clearInterval(sirenSweep);clearTimeout(sirenTimer);try{sirenOsc?.stop();sirenContext?.close()}catch{}sirenOsc=null;sirenContext=null;$('siren-button').textContent='Start siren'}
async function toggleTorch(){
 if(torchStream){stopTorch();return}
 try{if(!navigator.mediaDevices?.getUserMedia)throw Error('Camera is unavailable');torchStream=await navigator.mediaDevices.getUserMedia({video:{facingMode:{ideal:'environment'}},audio:false});const track=torchStream.getVideoTracks()[0];if(!track.getCapabilities?.().torch)throw Error('This camera does not support a web torch');await track.applyConstraints({advanced:[{torch:true}]});$('torch-button').textContent='Turn off flashlight';$('torch-status').textContent='Flashlight on. No video is recorded or uploaded.'}catch(e){stopTorch();$('torch-status').textContent='Flashlight unavailable on this device or browser. Use the system flashlight.'}
}
function stopTorch(){torchStream?.getTracks().forEach(t=>t.stop());torchStream=null;$('torch-button').textContent='Turn on flashlight';$('torch-status').textContent=''}

function renderAll(){renderProtected();renderSOS();renderGps();renderBle()}
document.addEventListener('click',async e=>{
 const b=e.target.closest('[data-go],[data-action],[data-close]');if(!b)return;
 if(b.hasAttribute('data-close')){closeModal();return}
 if(b.dataset.go){go(b.dataset.go);return}
 const a=b.dataset.action,{id,group,side}=b.dataset;
 switch(a){
 case 'theme':setTheme(document.documentElement.dataset.theme==='dark'?'light':'dark');break;
 case 'install':await installApp();break;
 case 'vault':openVault();break;case 'lock-vault':lockVault();break;case 'delete-vault':eraseVault();break;
 case 'remove-photo':if(requireVault())await saveState({...state,profile:{...state.profile,photo:''}},'Photo removed');break;
 case 'contact-picker':await chooseContact();break;
 case 'remove-contact':confirmAction('Remove contact?','This removes the saved emergency contact from your device.','Remove',()=>saveState({...state,contacts:state.contacts.filter(c=>c.id!==id)},'Contact removed'));break;
 case 'contact-sms':{const c=state.contacts.find(c=>c.id===id);if(c)window.location.href=smsUri(c.phone,'Hello '+c.name+', please contact me when you can.');break}
 case 'flip-card':cardBack=!cardBack;renderCard();break;
 case 'id-number':idNumber(group);break;case 'id-view':viewId(group,side);break;
 case 'id-import':if(requireVault())q('.id-file[data-group="'+group+'"][data-side="'+side+'"]')?.click();break;
 case 'id-remove':confirmAction('Remove original image?','This only removes the encrypted copy inside RescueLink.','Remove',()=>saveState({...state,ids:{...state.ids,[group]:{...state.ids[group],[side]:''}}},'Image removed'));break;
 case 'gps':watchId!==null?stopGps():requestGps();break;
 case 'gps-map':go('explore');requestAnimationFrame(()=>window.rescueMap?.centerGps());break;
 case 'sos':sosPrompt();break;case 'end-sos':await endSOS();break;
 case 'clear-history':if(requireVault())confirmAction('Clear resolved incidents?','Active emergency records will stay.','Clear',()=>saveState({...state,incidents:state.incidents.filter(i=>!i.end)},'Resolved incidents cleared'));break;
 case 'ble-connect':bleConnect();break;case 'ble-disconnect':bleDisconnect();break;
 case 'siren':toggleSiren();break;case 'torch':toggleTorch();break;
 }
});
window.addEventListener('pagehide',()=>{stopSiren();stopTorch();bleDisconnect();if(watchId!==null)stopGps()});
window.rescue={toast,go,modal,closeModal,confirmAction,icon:svg,escape:esc,getFix:freshFix,requestGps};
renderAll();renderNetwork();go('home');
if('serviceWorker'in navigator&&window.isSecureContext)navigator.serviceWorker.register('./sw.js').catch(()=>{});
