const STOP_WORDS = new Set(["and","the","for","with","from","that","this","your","you","our","are","was","were","will","have","has","into","role","work","team","project","experience","skills","skill","负责","参与","进行","以及","相关","项目","工作","活动"]);

export function loadCampusExperiences(storage = localStorage) {
  try {
    const payload = JSON.parse(storage.getItem("amilingo.club.experiences.v1") || "{}");
    return (Array.isArray(payload.items) ? payload.items : []).slice(0, 50).map((item,index) => ({ ...item, id: String(item.id || `campus-${index}`) })).filter(item => item.groupName || item.activityName);
  } catch (_error) {
    return [];
  }
}

export function rankCampusExperiences(items, targetText) {
  const target = tokenSet(targetText);
  return items.map(item => {
    const fields = [item.groupName,item.activityName,item.role,item.actions,item.outcome,item.skills,item.description];
    const tokens = tokenSet(fields.filter(Boolean).join(" "));
    const matched = [...tokens].filter(token => target.has(token));
    const skillTokens = tokenSet(item.skills || "");
    const score = matched.reduce((sum,token) => sum + (skillTokens.has(token) ? 3 : 1), 0);
    return { ...item, matchScore: score, matchedKeywords: matched.sort((a,b) => b.length-a.length).slice(0, 8), relevance: score >= 7 ? "Strong relevance" : score >= 2 ? "Possible relevance" : "Review manually" };
  }).sort((a,b) => b.matchScore-a.matchScore || campusTitle(a).localeCompare(campusTitle(b)));
}

export function formatCampusExperience(item) {
  const heading = campusTitle(item);
  const lines = [
    heading,
    item.role && `Role: ${clean(item.role)}`,
    item.actions && `Actions: ${clean(item.actions)}`,
    item.outcome && `Outcome: ${clean(item.outcome)}`,
    item.skills && `Skills: ${clean(item.skills)}`
  ].filter(Boolean);
  return lines.join("\n").slice(0, 2400);
}

export function campusTitle(item) {
  return [clean(item.groupName),clean(item.activityName)].filter(Boolean).join(" · ") || "Campus experience";
}

function tokenSet(value) {
  const normalized = String(value || "").normalize("NFKC").toLowerCase();
  const tokens = normalized.match(/[a-z0-9][a-z0-9+#.-]{1,}/g) || [];
  const chinese = normalized.match(/[\u3400-\u9fff]+/g) || [];
  chinese.forEach(part => {
    if (part.length <= 2) tokens.push(part);
    else for (let index=0; index<part.length-1; index += 1) tokens.push(part.slice(index,index+2));
  });
  return new Set(tokens.filter(token => !STOP_WORDS.has(token)));
}
function clean(value) { return String(value || "").trim(); }
