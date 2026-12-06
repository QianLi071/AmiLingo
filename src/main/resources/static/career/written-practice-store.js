(function (root, factory) {
  "use strict";
  const api = factory();
  if (typeof module === "object" && module.exports) module.exports = api;
  else root.CareerWrittenPracticeStore = api;
})(typeof globalThis !== "undefined" ? globalThis : this, function () {
  "use strict";
  const STORAGE_KEY = "amilingo.career.written-practice.v1";
  const VERSION = 1;
  const TRACKS = Object.freeze(["GENERAL", "NUMERICAL", "VERBAL", "LOGICAL", "SITUATIONAL", "SOFTWARE", "DATA", "PRODUCT", "HARDWARE"]);
  const BANK = Object.freeze({
    GENERAL: [
      ["Information judgement", "You receive three conflicting project datasets two hours before a briefing. Explain the order in which you would verify them and how you would report the situation.", ["Separate facts, assumptions, and unknowns", "Set a clear verification priority", "Explain how uncertainty will be disclosed"]],
      ["Written communication", "In no more than 150 words, explain to a non-specialist why correlation alone does not prove causation.", ["Use an accurate definition", "Include one accessible example", "Stay concise and reach a conclusion"]],
      ["Task planning", "You receive a small task you have never done before, due in three days. Write your action plan for day one.", ["Clarify the delivery standard first", "Break work into testable steps", "Set risk checkpoints"]]
    ],
    NUMERICAL: [
      ["Percentage change", "A team processed 480 applications in April and 612 in May. Calculate the percentage increase and explain each step.", ["Use April as the baseline", "Show the absolute change", "Give a correctly rounded percentage"]],
      ["Weighted average", "A service has 320 users on a basic plan paying 40 per month and 80 users on a premium plan paying 110. Calculate the average monthly revenue per user.", ["Calculate total revenue by group", "Use the total user count as denominator", "State the unit"]],
      ["Rate and time", "Two reviewers work at constant rates. Reviewer A checks 18 files per hour and Reviewer B checks 12. How long will they need to check 225 files together?", ["Combine the hourly rates", "Divide workload by the combined rate", "Express the result in hours and minutes"]],
      ["Ratio reasoning", "A budget is divided among research, delivery and support in the ratio 5:3:2. If support receives 84,000, calculate the total budget.", ["Identify the value of one ratio part", "Calculate all ten parts", "Check the support amount"]],
      ["Break-even", "A workshop has fixed costs of 18,000 and costs 120 per attendee. Tickets sell for 300. Calculate the minimum number of attendees needed to break even.", ["Find contribution per attendee", "Divide fixed cost by contribution", "Round up to a whole attendee"]]
    ],
    VERBAL: [
      ["Inference", "Statement: All pilot teams submitted weekly reports. Some teams that submitted weekly reports missed their final target. Which conclusions are certain, and which are only possible?", ["Do not reverse an implication", "Separate certainty from possibility", "Explain the logical boundary"]],
      ["Argument evaluation", "A manager says remote work caused productivity to rise because output increased after a remote-work policy began. Identify two alternative explanations and one piece of evidence needed.", ["Identify correlation versus causation", "Offer plausible competing explanations", "Request evidence that can distinguish them"]],
      ["Concise summary", "Summarise this idea in one sentence: a deadline may be visible, accurate and official, but still not useful if students discover it after applications close.", ["Preserve all essential conditions", "Avoid adding a new claim", "Use one clear sentence"]],
      ["Assumption", "Claim: Extending an assessment from 30 to 45 minutes will improve candidate quality. State two assumptions that must be true for this claim to hold.", ["Identify missing links in the claim", "Avoid merely restating the conclusion", "Make each assumption testable"]],
      ["Written response", "Write a professional 100-word message asking a recruiter to clarify an inconsistent application deadline shown on two official pages.", ["State the inconsistency precisely", "Use a neutral and respectful tone", "Ask for a concrete confirmation"]]
    ],
    LOGICAL: [
      ["Ordering", "Five interviews—A, B, C, D and E—are scheduled in five consecutive slots. A is before C, D is immediately after B, and E is not first. Give one valid order and explain it.", ["Satisfy every constraint", "Show how the immediate pair is placed", "Verify the final order"]],
      ["Set relationships", "Every analyst in Team X knows SQL. No contractor belongs to Team X. Mia is a contractor who knows SQL. What can and cannot be concluded about Mia?", ["Distinguish necessary and sufficient conditions", "Do not infer team membership from SQL knowledge", "State the valid conclusion"]],
      ["Conditional logic", "If a report is urgent, it is reviewed today. If it is reviewed today, the owner receives a message. The owner received no message. What follows?", ["Apply the contrapositive correctly", "Trace the condition chain", "State whether urgency is possible"]],
      ["Pattern rule", "A sequence is 3, 8, 15, 24, 35. Give the next two terms and describe the rule.", ["Identify the changing differences", "Calculate both terms", "Explain the rule unambiguously"]],
      ["Constraint diagnosis", "A schedule is impossible under four stated rules. Explain a systematic method for finding the smallest conflicting set of rules.", ["Translate rules into explicit constraints", "Test constraints incrementally", "Describe how to prove minimality"]]
    ],
    SITUATIONAL: [
      ["Competing deadlines", "A colleague asks for urgent help while your own client deliverable is due in two hours. Describe your first three actions.", ["Clarify urgency and impact", "Communicate capacity early", "Protect both delivery standards where possible"]],
      ["Quality concern", "You notice a material error in a presentation ten minutes before a senior meeting, and the owner is unavailable. What do you do?", ["Prevent misleading information", "Escalate through an appropriate channel", "Document the correction after the meeting"]],
      ["Confidentiality", "A friend applying to your company asks you to send an internal assessment question you remember. Draft your response.", ["Protect confidential material", "Set a clear boundary", "Offer a legitimate alternative way to prepare"]],
      ["Team disagreement", "Two teammates strongly disagree about how to interpret a customer complaint. Explain how you would help the team decide.", ["Return to evidence and the customer outcome", "Give both views a fair test", "Define a decision and follow-up"]],
      ["Unclear instruction", "Your manager gives a vague task and then becomes unavailable for the day. Explain how you would make progress without creating avoidable rework.", ["Use available context and examples", "Record assumptions", "Choose reversible first steps"]]
    ],
    SOFTWARE: [
      ["API design", "Design an API for saving a job. Describe the request fields, response, deduplication strategy, and failure cases.", ["Fields and states are clear", "Repeated requests are considered", "Validation and error responses are covered"]],
      ["Debugging", "A page occasionally displays stale data. List at least three possible causes and explain the order in which you would test them.", ["Investigate layer by layer from browser to server", "Provide a test for each hypothesis", "Prioritise low-cost, high-probability checks"]],
      ["Code quality", "One function reads the database, calculates a result, and sends a notification. How would you refactor it, and why?", ["Identify mixed responsibilities", "Explain the new boundaries", "Consider testing and failure handling"]]
    ],
    DATA: [
      ["Metric definition", "Which metrics would you use to assess whether a campus recruitment page is useful? Define the numerator, denominator, and time window.", ["Separate process and outcome metrics", "Define a computable measure", "State potential bias or limitations"]],
      ["Anomaly analysis", "Job-card clicks rise by 80% in one week, but the click-through rate to application pages falls. Outline your analysis.", ["Check data quality first", "Propose multiple competing hypotheses", "Design segmented or comparative analysis"]],
      ["Communicating results", "Your analysis finds no meaningful difference, but the stakeholder expects a definite conclusion. How would you report it?", ["Communicate uncertainty honestly", "Explain sample and method limitations", "Propose the next validation step"]]
    ],
    PRODUCT: [
      ["Need assessment", "A student asks the product to apply automatically to every job. Analyse the real need, risks, and acceptable alternatives.", ["Identify the goal rather than implementing the request literally", "Cover privacy and misapplication risks", "Offer a testable alternative"]],
      ["Journey design", "Design the journey from discovering a role to completing an application on the employer website. Identify three likely drop-off points.", ["Cover the complete journey", "Support each drop-off point with reasoning", "Make improvements testable"]],
      ["Prioritisation", "The team has one week and can build only one of these: job filters, a profile copy board, or community discussions. How would you decide?", ["Define evaluation criteria", "Balance user value and cost", "Explain trade-offs and validation"]]
    ],
    HARDWARE: [
      ["System diagnosis", "A robot begins to drift after running for ten minutes. Describe how you would move from the symptom to the root cause.", ["Separate mechanical, electrical, and software factors", "Change one variable at a time", "Record reproducible conditions"]],
      ["Design trade-offs", "Which factors would you compare when choosing a communication method for a low-power sensor device?", ["Cover range, power, and reliability", "Consider cost and environment", "Reach a scenario-specific conclusion"]],
      ["Test design", "Design a minimum test plan for a temperature-sensing module.", ["Include normal and boundary conditions", "Explain the reference or calibration method", "Define pass criteria"]]
    ]
  });
  function text(value, limit) { return typeof value === "string" ? value.trim().slice(0, limit) : ""; }
  function id() { return typeof crypto !== "undefined" && crypto.randomUUID ? crypto.randomUUID() : `local-${Date.now()}-${Math.random().toString(16).slice(2)}`; }
  function inferTrack(job) {
    const value=`${text(job&&job.positionTitle,200)} ${text(job&&job.description,1000)} ${text(job&&job.industry,100)}`.toLowerCase();
    if (/(data|数据|分析|统计|quant)/.test(value)) return "DATA";
    if (/(product|产品|运营|business)/.test(value)) return "PRODUCT";
    if (/(hardware|硬件|电子|电气|robot|机器人|embedded|嵌入)/.test(value)) return "HARDWARE";
    if (/(software|软件|开发|程序|算法|engineer|java|python)/.test(value)) return "SOFTWARE";
    return "GENERAL";
  }
  function normalizeQuestion(value) {
    const source=value&&typeof value==="object"?value:{}; const rubric=Array.isArray(source.rubric)?source.rubric.map(item=>text(item,200)).filter(Boolean).slice(0,5):[];
    const checks=Array.isArray(source.checks)?rubric.map((_,index)=>Boolean(source.checks[index])):rubric.map(()=>false);
    return { id:text(source.id,100)||id(), category:text(source.category,40), prompt:text(source.prompt,1200), rubric, answer:text(source.answer,6000), checks, reflection:text(source.reflection,1200) };
  }
  function generateQuestions(track) {
    const selected=TRACKS.includes(track)?track:"GENERAL";
    return BANK[selected].map(([category,prompt,rubric])=>normalizeQuestion({id:id(),category,prompt,rubric}));
  }
  function questionCount(track) { return track && BANK[track] ? BANK[track].length : Object.values(BANK).reduce((sum, items) => sum + items.length, 0); }
  function normalizeSession(value) {
    const source=value&&typeof value==="object"?value:{}; const track=TRACKS.includes(source.track)?source.track:"GENERAL";
    return {id:text(source.id,100)||id(),sourceJobId:text(source.sourceJobId,100),companyName:text(source.companyName,128),positionTitle:text(source.positionTitle,128),track,questions:(Array.isArray(source.questions)?source.questions:[]).map(normalizeQuestion).filter(item=>item.prompt).slice(0,12),createdAt:text(source.createdAt,40),updatedAt:text(source.updatedAt,40)};
  }
  function load(storage){try{const payload=JSON.parse(storage.getItem(STORAGE_KEY));if(!payload||payload.version!==VERSION||!Array.isArray(payload.items))return[];return payload.items.map(normalizeSession).filter(item=>item.positionTitle).slice(0,30);}catch(_error){return[];}}
  function persist(storage,items){const normalized=items.map(normalizeSession).filter(item=>item.positionTitle).slice(0,30);storage.setItem(STORAGE_KEY,JSON.stringify({version:VERSION,items:normalized}));return normalized;}
  function createSession(storage,job,requestedTrack){const items=load(storage);const sourceJobId=text(job&&job.id,100);const existing=sourceJobId?items.find(item=>item.sourceJobId===sourceJobId):null;if(existing)return existing;const track=TRACKS.includes(requestedTrack)?requestedTrack:inferTrack(job);const now=new Date().toISOString();const session=normalizeSession({id:id(),sourceJobId,companyName:job&&job.companyName,positionTitle:job&&job.positionTitle,track,questions:generateQuestions(track),createdAt:now,updatedAt:now});if(!session.positionTitle)throw new Error("Role title is required.");persist(storage,[session,...items]);return session;}
  function saveSession(storage,value){const session=normalizeSession(value);if(!session.positionTitle)throw new Error("Role title is required.");const items=load(storage);const index=items.findIndex(item=>item.id===session.id);const now=new Date().toISOString();const saved={...session,createdAt:session.createdAt||now,updatedAt:now};if(index>=0)items[index]=saved;else items.unshift(saved);persist(storage,items);return saved;}
  function removeSession(storage,sessionId){return persist(storage,load(storage).filter(item=>item.id!==sessionId));}
  function progress(value){const session=normalizeSession(value);const answered=session.questions.filter(item=>item.answer).length;const checked=session.questions.reduce((sum,item)=>sum+item.checks.filter(Boolean).length,0);const totalChecks=session.questions.reduce((sum,item)=>sum+item.rubric.length,0);const gaps=[];session.questions.forEach(item=>item.rubric.forEach((criterion,index)=>{if(item.answer&&!item.checks[index])gaps.push(`${item.category}：${criterion}`);}));return{answered,totalQuestions:session.questions.length,checked,totalChecks,gaps};}
  return Object.freeze({STORAGE_KEY,TRACKS,inferTrack,generateQuestions,questionCount,normalizeSession,load,createSession,saveSession,removeSession,progress});
});
