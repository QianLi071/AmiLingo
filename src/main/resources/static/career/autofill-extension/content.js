(()=>{
  if(window.__amilingoAutofillInstalled)return;
  window.__amilingoAutofillInstalled=true;
  const aliases={
    fullName:["full name","legal name","name as shown","candidate name","姓名","真实姓名"],
    preferredName:["preferred name","known as","english name","英文名","常用名"],
    phone:["phone","mobile","telephone","contact number","手机号","手机号码","联系电话","电话"],
    email:["email","e-mail","email address","邮箱","电子邮箱"],
    currentCity:["current city","city of residence","location","current location","现居城市","当前城市","所在地","居住地"],
    school:["school","university","college","institution","院校","学校","大学","毕业院校"],
    major:["major","field of study","discipline","subject","专业","主修"],
    degree:["degree","qualification","education level","学历","学位"],
    graduationMonth:["graduation date","graduation month","expected graduation","毕业时间","毕业日期"],
    gpa:["gpa","grade point average","academic average","绩点","平均成绩"],
    languageAbility:["languages","language ability","language proficiency","语言能力","外语水平"],
    portfolioUrl:["portfolio","personal website","website","github","作品集","个人网站"],
    keySkills:["skills","technical skills","core skills","技能","专业技能","核心技能"],
    selfIntroduction:["self introduction","about you","personal statement","summary","自我介绍","个人简介","自我评价"],
    projectHighlight:["project experience","project highlight","projects","项目经历","项目经验"],
    availability:["availability","available start date","notice period","到岗时间","可入职时间"]
  };
  const autocomplete={name:"fullName",tel:"phone",email:"email",url:"portfolioUrl",organization:"school"};
  chrome.runtime.onMessage.addListener((message,_sender,sendResponse)=>{if(message.type!=="AMILINGO_FILL")return;sendResponse(fill(message.profile||{}));});
  function fill(profile){let filled=0;const fields=[...document.querySelectorAll("input,textarea,select")];fields.forEach(field=>{if(!eligible(field)||field.value.trim())return;const descriptor=describe(field);const match=bestMatch(descriptor,profile,field);if(!match||match.score<72)return;if(setValue(field,match.value)){field.dataset.amilingoAutofilled="true";field.style.outline="3px solid rgba(13,107,79,.35)";field.title=`AmiLingo matched: ${match.key}`;filled+=1;}});return{filled,total:fields.length};}
  function eligible(field){const type=(field.type||"").toLowerCase();return !field.disabled&&!field.readOnly&&!field.hidden&&!['password','hidden','file','checkbox','radio','submit','button','image','reset'].includes(type);}
  function describe(field){const labels=field.labels?[...field.labels].map(label=>label.innerText).join(" "):"";const parent=field.closest("label,fieldset,.field,.form-group")?.innerText||"";return [labels,field.getAttribute("aria-label"),field.name,field.id,field.placeholder,parent].filter(Boolean).join(" | ");}
  function bestMatch(descriptor,profile,field){const text=norm(descriptor);const auto=autocomplete[field.autocomplete];let best=null;Object.entries(aliases).forEach(([key,names])=>{const value=profile[key];if(!value)return;let score=auto===key?100:0;names.forEach(alias=>{const token=norm(alias);if(text===token)score=Math.max(score,100);else if(text.includes(token))score=Math.max(score,86-Math.min(12,text.length-token.length));});if(!best||score>best.score)best={key,value:String(value),score};});return best;}
  function setValue(field,value){if(field.tagName==="SELECT"){const target=norm(value);const option=[...field.options].find(item=>norm(item.value)===target||norm(item.textContent)===target||norm(item.textContent).includes(target));if(!option)return false;field.value=option.value;}else field.value=value;field.dispatchEvent(new Event("input",{bubbles:true}));field.dispatchEvent(new Event("change",{bubbles:true}));return true;}
  function norm(value){return String(value||"").normalize("NFKC").toLowerCase().replace(/[^a-z0-9\u3400-\u9fff]+/g,"");}
})();
