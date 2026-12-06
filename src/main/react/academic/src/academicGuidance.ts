export type Goal = 'UNSURE' | 'EXPLORE' | 'LEARN' | 'PAUSE';
export type Experience = 'NONE' | 'SOME' | 'PROJECT';
export type WeeklyTime = 'UNSURE' | 'NONE' | 'ONE_TO_THREE' | 'FOUR_PLUS';
export type Focus = 'GENERAL' | 'PAPER' | 'PATENT' | 'RESEARCH';
export type Answers = { goal: Goal; interest: string; experience: Experience; weeklyTime: WeeklyTime; focus: Focus; concerns: string };
export type Recommendation = { code: string; title: string; reason: string; nextStep: string; destination: string; actions: string[] };
export type AssistantAnswer = { text: string; source: 'AI' | 'GUIDED'; recommendation: Recommendation };

export const initialAnswers: Answers = { goal: 'UNSURE', interest: '', experience: 'NONE', weeklyTime: 'UNSURE', focus: 'GENERAL', concerns: '' };
