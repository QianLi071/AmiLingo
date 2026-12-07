import artPhoto from "../assets/contest-photos/art.jpg";
import generalPhoto from "../assets/contest-photos/general.jpg";
import speechPhoto from "../assets/contest-photos/speech.jpg";
import stemPhoto from "../assets/contest-photos/stem.jpg";
import translationPhoto from "../assets/contest-photos/translation.jpg";
import writingPhoto from "../assets/contest-photos/writing.jpg";
import artArt from "../assets/contest-art/art.svg";
import generalArt from "../assets/contest-art/general.svg";
import speechArt from "../assets/contest-art/speech.svg";
import stemArt from "../assets/contest-art/stem.svg";
import translationArt from "../assets/contest-art/translation.svg";
import writingArt from "../assets/contest-art/writing.svg";

const RULES = [
  { key: "speech", pattern: /speech|orat|debate|presentation|public speaking|演讲|口才|辩论/i },
  { key: "translation", pattern: /translat|language|english|linguist|翻译|语言|英语/i },
  { key: "writing", pattern: /writ|essay|literat|poetry|journal|写作|作文|文学|诗歌/i },
  { key: "stem", pattern: /math|science|stem|program|coding|tech|robot|physics|chemistry|数学|科学|编程|技术|物理|化学/i },
  { key: "art", pattern: /art|design|music|photo|creative|艺术|设计|音乐|摄影|创意/i },
];

const ART_BY_KEY = {
  speech: speechArt,
  translation: translationArt,
  writing: writingArt,
  stem: stemArt,
  art: artArt,
  general: generalArt,
};

const PHOTO_BY_KEY = {
  speech: speechPhoto,
  translation: translationPhoto,
  writing: writingPhoto,
  stem: stemPhoto,
  art: artPhoto,
  general: generalPhoto,
};

function categoryKey(category) {
  const value = String(category || "");
  const match = RULES.find((rule) => rule.pattern.test(value));
  return match ? match.key : "general";
}

/** 根据竞赛类别返回对应的低透明度插画背景。 */
export function categoryArt(category) {
  return ART_BY_KEY[categoryKey(category)];
}

/** 根据竞赛类别返回对应的电影感照片，用于热门轮播。 */
export function categoryPhoto(category) {
  return PHOTO_BY_KEY[categoryKey(category)];
}