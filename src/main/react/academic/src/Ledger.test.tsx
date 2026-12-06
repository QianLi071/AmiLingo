// @vitest-environment jsdom
import React from 'react';
import { afterEach, expect, it, vi } from 'vitest';
import { cleanup, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import Ledger from './Ledger';
import { ledgerApi, request } from './api';
afterEach(()=>{cleanup();vi.restoreAllMocks();vi.unstubAllGlobals()});
const ok=(data:unknown)=>new Response(JSON.stringify({code:200,data}),{status:200});
it('submits a paper DTO with the connected identity and preserves hidden fields when editing',async()=>{
 const fetch=vi.fn().mockResolvedValueOnce(ok([{id:9,userId:7,title:'原论文',status:'WRITING',attachments:['keep.pdf'],topicStatus:'DRAFT'}])).mockResolvedValueOnce(ok({id:9,title:'更新论文',status:'WRITING'}));vi.stubGlobal('fetch',fetch);
 const user=userEvent.setup();render(<Ledger domain="paper"/>);
 await user.type(screen.getByLabelText('Current account user ID'),'7');await user.click(screen.getByRole('button',{name:'Connect / switch account'}));await user.click(await screen.findByRole('button',{name:'View / edit'}));
 const title=screen.getByLabelText('Paper title *');await user.clear(title);await user.type(title,'更新论文');await user.click(screen.getByRole('button',{name:'Save to backend'}));await screen.findByText('Record saved.');
 const payload=JSON.parse(fetch.mock.calls[1][1].body);expect(payload).toMatchObject({id:9,userId:'7',title:'更新论文',attachments:['keep.pdf'],topicStatus:'DRAFT'});expect(fetch.mock.calls[1][1].credentials).toBe('include');
});
it('shows forbidden errors without showing success or editable records',async()=>{
 vi.stubGlobal('fetch',vi.fn().mockResolvedValue(new Response(JSON.stringify({message:'denied'}),{status:403})));
 const user=userEvent.setup();render(<Ledger domain="patent"/>);await user.type(screen.getByLabelText('Current account user ID'),'8');await user.click(screen.getByRole('button',{name:'Connect / switch account'}));expect((await screen.findByRole('alert')).textContent).toContain('permission');expect(screen.queryByRole('button',{name:'Create Patent'})).toBeNull();
});
it('rejects an invalid research date range before sending a mutation',async()=>{
 const fetch=vi.fn().mockResolvedValue(ok([]));vi.stubGlobal('fetch',fetch);const user=userEvent.setup();render(<Ledger domain="research"/>);
 await user.type(screen.getByLabelText('Current account user ID'),'7');await user.click(screen.getByRole('button',{name:'Connect / switch account'}));await user.click(await screen.findByRole('button',{name:'Create Research'}));await user.type(screen.getByLabelText('Project name *'),'测试项目');await user.type(screen.getByLabelText('Start date'),'2026-11-28');await user.type(screen.getByLabelText('End date'),'2026-01-01');await user.click(screen.getByRole('button',{name:'Save to backend'}));await waitFor(()=>expect(screen.getByRole('alert').textContent).toContain('Invalid date order'));expect(fetch).toHaveBeenCalledTimes(1);
});
it('rejects oversized files and sends valid files as multipart without JSON headers',async()=>{
 const fetch=vi.fn().mockResolvedValue(new Response(JSON.stringify({fileName:'a.txt'})));vi.stubGlobal('fetch',fetch);
 await expect(ledgerApi.upload('paper','9',new File([new Uint8Array(1024*1024+1)],'large.bin'))).rejects.toThrow('1 MiB');expect(fetch).not.toHaveBeenCalled();
 await ledgerApi.upload('patent','9',new File(['test'],'a.txt'));expect(fetch.mock.calls[0][0]).toBe('/api/patent/9/files');expect(fetch.mock.calls[0][1].body).toBeInstanceOf(FormData);expect(fetch.mock.calls[0][1].headers).toBeUndefined();
});
it('treats HTTP-200 business errors as failures',async()=>{vi.stubGlobal('fetch',vi.fn().mockResolvedValue(ok(null)));await expect(request('/api/paper')).resolves.toBeNull();vi.stubGlobal('fetch',vi.fn().mockResolvedValue(new Response(JSON.stringify({code:403,message:'denied'}))));await expect(request('/api/paper')).rejects.toThrow('permission')});
