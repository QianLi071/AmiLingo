// @vitest-environment jsdom
import React from 'react';
import {afterEach,expect,it,vi} from 'vitest';
import {cleanup,render,screen} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import AcademicOnboarding from './AcademicOnboarding';

afterEach(()=>{cleanup();vi.unstubAllGlobals()});
const ok=(data:unknown)=>new Response(JSON.stringify({code:200,data}));

it('guides a newcomer through the check-in, saves answers and answers a follow-up',async()=>{
 const fetch=vi.fn().mockResolvedValueOnce(ok({completed:true})).mockResolvedValueOnce(ok({code:'TRY_TASK',title:'Start with one small activity',reason:'A short task fits.',nextStep:'Try a starter task.',destination:'research',actions:['Choose a task']})).mockResolvedValueOnce(ok({text:'Try a short abstract summary.',source:'GUIDED',recommendation:{}}));
 vi.stubGlobal('fetch',fetch);const user=userEvent.setup();render(<AcademicOnboarding onNavigate={vi.fn()}/>);
 await user.click(screen.getByRole('button',{name:'I want to explore'}));await user.click(screen.getByRole('button',{name:'Continue'}));
 await user.type(screen.getByLabelText('Your interest (optional)'),'language learning');await user.click(screen.getByRole('button',{name:'Continue'}));
 await user.click(screen.getByRole('button',{name:'Continue'}));await user.click(screen.getByRole('button',{name:'1–3 hours a week'}));await user.click(screen.getByRole('button',{name:'Continue'}));
 await user.click(screen.getByRole('button',{name:'Research project'}));await user.click(screen.getByRole('button',{name:'See my next step'}));
 expect(await screen.findByRole('heading',{name:'Start with one small activity'})).toBeTruthy();
 expect(fetch.mock.calls[0][0]).toBe('/api/research/exploration/onboarding/complete');
 expect(JSON.parse(fetch.mock.calls[0][1].body).interest).toBe('language learning');
 expect(fetch.mock.calls[1][0]).toBe('/api/research/assistant/recommendation');
 await user.type(screen.getByLabelText('Your question'),'How do I begin?');await user.click(screen.getByRole('button',{name:'Ask assistant'}));
 expect(await screen.findByText('Try a short abstract summary.')).toBeTruthy();
});

it('keeps the check-in open when saving fails',async()=>{
 vi.stubGlobal('fetch',vi.fn().mockResolvedValue(new Response(JSON.stringify({code:401,message:'Login required'}),{status:401})));
 const user=userEvent.setup();render(<AcademicOnboarding onNavigate={vi.fn()}/>);
 for(let i=0;i<4;i++)await user.click(screen.getByRole('button',{name:'Continue'}));
 await user.click(screen.getByRole('button',{name:'See my next step'}));
 expect(await screen.findByRole('alert')).toBeTruthy();
 expect(screen.getByRole('button',{name:'See my next step'})).toBeTruthy();
});
it('finishes the local demo questionnaire without backend requests',async()=>{
 const fetch=vi.fn();vi.stubGlobal('fetch',fetch);
 const onComplete=vi.fn();const user=userEvent.setup();
 render(<AcademicOnboarding demoMode onNavigate={vi.fn()} onComplete={onComplete}/>);
 for(let i=0;i<4;i++)await user.click(screen.getByRole('button',{name:'Continue'}));
 await user.click(screen.getByRole('button',{name:'Research project'}));
 await user.click(screen.getByRole('button',{name:'See my next step'}));
 expect(onComplete).toHaveBeenCalledOnce();
 expect(fetch).not.toHaveBeenCalled();
 expect(JSON.parse(sessionStorage.getItem('academic.demo.answers')||'{}').focus).toBe('RESEARCH');
 sessionStorage.removeItem('academic.demo.answers');
});
