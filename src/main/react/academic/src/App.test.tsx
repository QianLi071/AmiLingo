// @vitest-environment jsdom
import React from 'react';
import {beforeEach,afterEach,it,expect} from 'vitest';
import {render,screen,cleanup} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from './App';
beforeEach(()=>{localStorage.clear();location.hash=''});afterEach(cleanup);
it('switches modules and opens a workflow from the workbench',async()=>{const user=userEvent.setup();render(<App/>);await user.click(screen.getByRole('button',{name:'Patent'}));expect(screen.getByRole('heading',{name:'PatentOverview'})).toBeTruthy();await user.click(screen.getByRole('button',{name:'Revise claim'}));expect(screen.getByRole('heading',{name:'Claims'})).toBeTruthy()});
it('saves and searches a browser-local demo record',async()=>{const user=userEvent.setup();render(<App/>);await user.click(screen.getByRole('button',{name:'Create paper'}));await user.type(screen.getByLabelText('Title / name'),'Reproducible research');await user.type(screen.getByLabelText('Content / notes'),'Local interaction test');await user.click(screen.getByRole('button',{name:'Save preview record'}));expect(screen.getByText('Reproducible research')).toBeTruthy();expect(localStorage.getItem('amilingo.academic.demo.v1')).toContain('Reproducible research');await user.type(screen.getByLabelText('Search this section'),'no match');expect(screen.getByText('No matching records. Adjust your search.')).toBeTruthy()});
it('restores a deep link and rejects an unknown page',()=>{location.hash='research/'+encodeURIComponent('Milestones');render(<App/>);expect(screen.getByRole('heading',{name:'Milestones'})).toBeTruthy();cleanup();location.hash='patent/not-a-page';render(<App/>);expect(screen.getByRole('heading',{name:'PatentOverview'})).toBeTruthy()});
