import {request} from './client';

/**
 * 当前用户 API：资料 / 成长统计 / 隐私设置 / 登出。
 * 对应后端 UserController(/api/v1/users) 与 AuthController(/api/v1/auth/portal)。
 */
export const userApi = {
  /** 当前登录用户资料（本人视角）。未登录时抛出带 status=401 的错误。 */
  me() {
    return request('/api/v1/users/me');
  },

  /** PATCH 语义更新资料：{ username?, nickname?, avatarUrl?, bio? } */
  updateProfile(patch) {
    return request('/api/v1/users/me', { method: 'PATCH', body: patch });
  },

  /** 成长统计：{ totalExp, totalDays, currentStreak, level, badgeCount } */
  stats() {
    return request('/api/v1/users/me/stats');
  },

  /** 隐私设置：{ profilePublic, showStats, showBadges, showPet, searchableByEmail, searchableByPhone } */
  privacy() {
    return request('/api/v1/users/me/privacy');
  },

  /** 更新隐私设置（PATCH 语义，可只提交单个字段） */
  updatePrivacy(patch) {
    return request('/api/v1/users/me/privacy', { method: 'PUT', body: patch });
  },

  /** 登出：清除服务端 HttpOnly Cookie。 */
  logout() {
    return request('/api/v1/auth/portal/logout', { method: 'DELETE' });
  },
};
