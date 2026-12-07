import type { Domain } from './models';
export type RecordData = Record<string, string | number | string[] | null | undefined>;
export type FileData = { id: number; fileName: string; fileSize: number; storageKey?: string; status?: string };
export function academicApiUrl(path: string): string {
  if (!path.startsWith('/api/')) return path;
  const configured = window.academicIntegration?.apiBaseUrl;
  let base = location.hostname === 'app.szsummer.com' || location.pathname.startsWith('/amilingo/') ? '/amilingo/api' : '/api';
  if (configured) {
    try {
      const parsed = new URL(configured, location.origin);
      if (parsed.origin === location.origin && parsed.pathname.replace(/\/$/, '').endsWith('/api'))
        base = parsed.pathname.replace(/\/$/, '');
    } catch { /* Keep the same-origin default. */ }
  }
  return `${base}${path.slice(4)}`;
}
export async function request<T>(url: string, init: RequestInit = {}): Promise<T> {
  let response: Response;
  try { response = await fetch(academicApiUrl(url), { ...init, credentials: 'include' }); }
  catch { throw new Error('Cannot reach the backend. Check that it is running.'); }
  const body = await response.json().catch(() => null);
  if (!response.ok || (body?.code !== undefined && body.code !== 200)) {
    const code = body?.code || response.status;
    throw new Error(code === 401 ? 'Session expired. Sign in to the platform.' : code === 403 ? 'You do not have permission for this record.' : code === 428 ? 'Complete your academic check-in to continue.' : body?.message || `Request failed（${code}） , Check the backend service.`);
  }
  if (!body) throw new Error('Unrecognized backend response.');
  return (body.code === 200 ? body.data : body) as T;
}
export const ledgerApi = {
  list: (domain: Domain, user: string) => request<RecordData[]>(`/api/${domain}?userId=${encodeURIComponent(user)}`),
  save: (domain: Domain, record: RecordData) => request<RecordData>(`/api/${domain}${record.id ? `/${record.id}` : ''}`, {
    method: record.id ? 'PUT' : 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(record),
  }),
  remove: (domain: Domain, id: string, user: string) => request<null>(`/api/${domain}/${id}?actorUserId=${encodeURIComponent(user)}`, { method: 'DELETE' }),
  files: (domain: Domain, id: string, user: string) => request<FileData[]>(`/api/${domain}/${id}/${{ paper: 'attachments', patent: 'documents', research: 'deliverables' }[domain]}?actorUserId=${encodeURIComponent(user)}`),
  upload: (domain: Domain, id: string, file: File) => {
    if (!file.size || file.size > 1024 * 1024) return Promise.reject(new Error('File size must be between 1 byte and 1 MiB.'));
    const body = new FormData(); body.append('file', file);
    return request<{ fileName: string }>(`/api/${domain}/${id}/files`, { method: 'POST', body });
  },
};
export async function downloadFile(domain: Domain, id: string, file: FileData) {
  const response = await fetch(academicApiUrl(`/api/${domain}/${id}/files/${encodeURIComponent(file.storageKey!)}`), { credentials: 'include' });
  if (!response.ok) throw new Error(`Download failed（${response.status}） , The file may be deleted or access denied.`);
  const url = URL.createObjectURL(await response.blob());
  const a = document.createElement('a'); a.href = url; a.download = file.fileName; a.click();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}
