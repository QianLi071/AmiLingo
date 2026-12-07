# AmiLingo Academic

React + TypeScript + Vite front end for Guidance, Paper, Patent and Research.

## Record a local demo

Run `npm.cmd run dev` from this directory and open `http://127.0.0.1:5173`. Open the upper-right **Account** menu and click **Enter demo account**. No platform login, verification code or database is needed for this presentation mode. A five-question check-in opens immediately. Answer it or close it, then switch among the four academic areas. The demo remains active when the tab is refreshed.

Keep the terminal running during the recording. If the browser says the site cannot be reached, restart `npm.cmd run dev` and refresh the tab. The normal development URL does not wait for the backend; use `?live=1` only when intentionally testing the platform login and academic APIs.

The local presentation mode uses clearly labelled sample content about a third-year computer science student: six months of machine-learning and embodied-intelligence research, a working paper, an early patent concept, two projects, milestones and a time calendar. Card selection and page navigation work locally. This is a visual demonstration; it does not create or edit backend records. The shared platform login and backend APIs remain separate.

Each Paper, Patent and Research sidebar item has its own relevant demo view. Stages without real demo records show a clear empty state, such as peer review before submission or patent examination before filing. The demo displays workflows and sample status; uploads, approvals, submissions and record mutations need the live authenticated backend.

Run `npm.cmd run build` and `npm.cmd test -- --run` to verify the front end.
