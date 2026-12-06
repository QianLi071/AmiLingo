const textarea=document.querySelector("#profile");
const status=document.querySelector("#status");
chrome.storage.local.get("profileExport",result=>{if(result.profileExport)textarea.value=JSON.stringify(result.profileExport,null,2);});
document.querySelector("#save").addEventListener("click",()=>{
  try{const parsed=JSON.parse(textarea.value);const profile=parsed.profile||parsed;if(!profile||typeof profile!=="object"||Array.isArray(profile))throw new Error();const payload={format:"amilingo-career-autofill-profile",version:1,profile};chrome.storage.local.set({profileExport:payload},()=>setStatus(`Saved ${Object.values(profile).filter(Boolean).length} profile fields.`));}catch(_error){setStatus("Paste a valid AmiLingo autofill profile first.",true);}
});
document.querySelector("#fill").addEventListener("click",async()=>{
  const stored=await chrome.storage.local.get("profileExport");if(!stored.profileExport?.profile){setStatus("Save an autofill profile first.",true);return;}
  try{const [tab]=await chrome.tabs.query({active:true,currentWindow:true});await chrome.scripting.executeScript({target:{tabId:tab.id},files:["content.js"]});const response=await chrome.tabs.sendMessage(tab.id,{type:"AMILINGO_FILL",profile:stored.profileExport.profile});setStatus(response.filled?`Filled ${response.filled} fields. Review every highlighted value before submitting.`:`No confident field matches were found on this page.`,!response.filled);}catch(error){setStatus("This page cannot be filled. Browser settings or the website may block extensions.",true);}
});
function setStatus(message,error){status.textContent=message;status.style.color=error?"#913737":"#17674d";}
