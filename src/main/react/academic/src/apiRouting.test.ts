// @vitest-environment jsdom
import {afterEach,expect,it,vi} from 'vitest';
import {academicApiUrl,request} from './api';
afterEach(()=>{vi.unstubAllGlobals();delete window.academicIntegration});
it('keeps local requests on /api and supports the shared /amilingo/api gateway',async()=>{
 expect(academicApiUrl('/api/research/time/week')).toBe('/api/research/time/week');
 window.academicIntegration={apiBaseUrl:'/amilingo/api/'};
 expect(academicApiUrl('/api/research/time/week')).toBe('/amilingo/api/research/time/week');
 const fetch=vi.fn().mockResolvedValue(new Response(JSON.stringify({code:200,data:[]})));
 vi.stubGlobal('fetch',fetch);
 await request('/api/research/time/week');
 expect(fetch.mock.calls[0][0]).toBe('/amilingo/api/research/time/week');
 expect(fetch.mock.calls[0][1].credentials).toBe('include');
});
