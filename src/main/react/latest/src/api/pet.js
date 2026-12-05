import {request} from './client';

/**
 * 宠物 API：对应后端 PetController(/api/v1/pets)。
 * PetStatusDTO: { name, level, exp, expToNext, evolution, mood }
 */
export const petApi = {
  /** 当前用户宠物状态（无宠物时后端自动创建默认宠物）。 */
  status() {
    return request('/api/v1/pets/status');
  },

  /** 登录到访签到：宠物 +10 经验，返回最新状态。 */
  visit() {
    return request('/api/v1/pets/visit', { method: 'POST' });
  },
};

/** 本次登录会话的到访签到标记（sessionStorage）：每次经过登录页即重置。 */
export const PET_VISIT_KEY = 'amilingo.petVisitGranted';

export function markPetVisitGranted() {
  try {
    window.sessionStorage.setItem(PET_VISIT_KEY, '1');
  } catch (_e) {
    // 忽略持久化失败
  }
}

export function isPetVisitGranted() {
  try {
    return window.sessionStorage.getItem(PET_VISIT_KEY) === '1';
  } catch (_e) {
    return false;
  }
}

export function resetPetVisitGrant() {
  try {
    window.sessionStorage.removeItem(PET_VISIT_KEY);
  } catch (_e) {
    // 忽略持久化失败
  }
}
