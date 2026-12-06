// @vitest-environment jsdom
import React from 'react';
import {afterEach,expect,it,vi} from 'vitest';
import {cleanup,render,screen} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import Studio from './Studio';
import WorkflowPanel from './WorkflowPanel';
import {navigation,accountCenterUrl} from './studioConfig';
afterEach(()=>{cleanup();vi.unstubAllGlobals();delete window.academicIntegration;sessionStorage.clear();history.replaceState({},'','/')});
const ok=(data:unknown)=>new Response(JSON.stringify({code:200,data}));
it('opens the real records workspace and offers an honest account placeholder',async()=>{
 vi.stubGlobal('fetch',vi.fn().mockResolvedValue(ok({completed:true})));
 history.replaceState({},'','/?live=1#paper/records');render(<Studio/>);const user=userEvent.setup();
 expect(await screen.findByRole('heading',{name:'Papers'})).toBeTruthy();
 await user.click(screen.getByRole('button',{name:/Account/}));expect(screen.getByText('The shared account center has not been connected yet.')).toBeTruthy();
 await user.keyboard('{Escape}');expect(screen.queryByLabelText('Account management')).toBeNull();
 await user.click(screen.getByRole('button',{name:'Patent'}));expect(screen.getByRole('heading',{name:'Patents'})).toBeTruthy();
 await user.click(screen.getByRole('button',{name:/Claims/}));expect(screen.getByRole('heading',{name:'Context'})).toBeTruthy();
});
it('requires a first academic check-in before showing workspaces',async()=>{
 vi.stubGlobal('fetch',vi.fn().mockResolvedValue(ok({completed:false})));
 history.replaceState({},'','/?live=1#paper/records');render(<Studio/>);
 expect(await screen.findByRole('dialog',{name:'Required academic check-in'})).toBeTruthy();
 expect(screen.getByText('Question 1 of 5')).toBeTruthy();
 expect(screen.queryByRole('button',{name:'Patent'})).toBeNull();
});
it('keeps the academic shell visible when the backend is unavailable',async()=>{
 vi.stubGlobal('fetch',vi.fn().mockResolvedValue(new Response('',{status:500})));
 location.hash='paper/records';render(<Studio/>);
 expect(await screen.findByRole('heading',{name:'Papers'})).toBeTruthy();
 expect(screen.getByText(/Sign in through the main platform/)).toBeTruthy();
});
it('opens a local demo without login and lets the student visit four areas',async()=>{
 const fetch=vi.fn().mockResolvedValue(new Response('',{status:500}));
 vi.stubGlobal('fetch',fetch);render(<Studio/>);const user=userEvent.setup();
 await user.click(await screen.findByRole('button',{name:'Account'}));
 await user.click(screen.getByRole('button',{name:'Enter demo account'}));
 expect(await screen.findByRole('dialog',{name:'Update academic check-in'})).toBeTruthy();
 await user.click(screen.getByRole('button',{name:'Close'}));
 expect(screen.getByRole('heading',{name:'Academic guidance'})).toBeTruthy();
 for(const [button,heading] of [['Paper','Paper workspace'],['Patent','Patent workspace'],['Research','Research workspace']] as const){await user.click(screen.getByRole('button',{name:button}));expect(screen.getByRole('heading',{name:heading})).toBeTruthy()}
 expect(fetch.mock.calls.some(call=>String(call[0]).includes('/demo/enter'))).toBe(false);
});
it('keeps the local demo visible after a page refresh',async()=>{
 sessionStorage.setItem('academic.demo.active','true');
 const fetch=vi.fn();vi.stubGlobal('fetch',fetch);
 render(<Studio/>);
 expect(screen.getByRole('heading',{name:'Academic guidance'})).toBeTruthy();
 expect(fetch).not.toHaveBeenCalled();
});
it('shows different demo content for paper, patent and research sidebar sections',async()=>{
 sessionStorage.setItem('academic.demo.active','true');vi.stubGlobal('fetch',vi.fn());
 render(<Studio/>);const user=userEvent.setup();
 await user.click(screen.getByRole('button',{name:'Paper'}));
 await user.click(screen.getByRole('button',{name:/Drafts & versions/}));
 expect(screen.getByRole('heading',{name:'Draft history'})).toBeTruthy();
 await user.click(screen.getByRole('button',{name:'Patent'}));
 await user.click(screen.getByRole('button',{name:/Claims/}));
 expect(screen.getByRole('heading',{name:'Claims preparation'})).toBeTruthy();
 await user.click(screen.getByRole('button',{name:'Research'}));
 await user.click(screen.getByRole('button',{name:/Milestones/}));
 expect(screen.getByRole('heading',{name:'Six-month project timeline'})).toBeTruthy();
});
it('allows an account-center integration and rejects executable URLs',()=>{
 window.academicIntegration={accountCenterUrl:'javascript:alert(1)'};expect(accountCenterUrl()).toBeUndefined();
 window.academicIntegration={accountCenterUrl:'/account'};expect(accountCenterUrl()).toContain('/account');
});
it('loads only the selected record and renders its workflow details',async()=>{
 const fetch=vi.fn().mockResolvedValueOnce(ok([{id:9,title:'Tracking study'}])).mockResolvedValueOnce(ok([{id:2,title:'Introduction',content:'Research question'}]));vi.stubGlobal('fetch',fetch);
 render(<WorkflowPanel domain="paper" section={navigation.paper[1]}/>);const user=userEvent.setup();
 await user.type(screen.getByLabelText('Current account user ID'),'7');await user.click(screen.getByRole('button',{name:'Connect account'}));
 await user.selectOptions(await screen.findByLabelText('Record'),'9');await user.click(screen.getByRole('button',{name:'Load topic & outline'}));
 expect(await screen.findByText('Research question')).toBeTruthy();expect(fetch.mock.calls[1][0]).toBe('/api/paper/9/outline?actorUserId=7');
});
