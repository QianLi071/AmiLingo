// @vitest-environment jsdom
import React from 'react';
import {afterEach,expect,it,vi} from 'vitest';
import {cleanup,render,screen} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import ResearchTimePlanner from './ResearchTimePlanner';

afterEach(()=>{cleanup();vi.unstubAllGlobals()});
const ok=(data:unknown)=>new Response(JSON.stringify({code:200,data}));
it('loads the weekly plan and saves availability through the academic API',async()=>{
 const week={start:'2026-12-07',end:'2026-12-13',capacityMinutes:0,plannedMinutes:0,actualMinutes:0,
   days:Array.from({length:7},(_,i)=>({date:`2026-12-${String(7+i).padStart(2,'0')}`,capacityMinutes:0,plannedMinutes:0,actualMinutes:0,overloaded:false})),allocations:[],entries:[],tasks:[]};
 const fetch=vi.fn(async(url:string,init?:RequestInit)=>url.includes('/week')?ok(week):url.includes('/reminders/due')?ok([]):init?.method==='PUT'?ok([{id:1,dayOfWeek:1,startMinute:960,endMinute:1020}]):ok([]));
 vi.stubGlobal('fetch',fetch);const user=userEvent.setup();render(<ResearchTimePlanner/>);
 expect(await screen.findByRole('heading',{name:'Make room for research'})).toBeTruthy();
 await screen.findByText('No available blocks yet. Add a time that fits your week.');
 await user.click(screen.getByRole('button',{name:'Add time'}));
 await user.click(screen.getByRole('button',{name:'Save weekly availability'}));
 expect(await screen.findByText('Weekly availability saved.')).toBeTruthy();
 const saved=fetch.mock.calls.find(([,init])=>init?.method==='PUT');
 expect(saved?.[0]).toBe('/api/research/time/availability');
 expect(JSON.parse(String(saved?.[1]?.body))[0]).toEqual({dayOfWeek:1,startMinute:960,endMinute:1020});
});
