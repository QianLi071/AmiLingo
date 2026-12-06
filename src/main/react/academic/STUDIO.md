# Academic Studio

Run `npm.cmd run dev` from this directory. The default entry is `Studio.tsx`.

The application uses a shared top bar, grouped module sidebar, editable record ledger and read-only workflow inspector. No sample data is inserted. Record CRUD and files retain the existing API integration; workflow inspectors use the existing GET routes. Editing submission, review, claim and task workflows is not implemented in this UI.

## Account integration

The host can set `window.academicIntegration` before mounting React:

```js
window.academicIntegration = {
  accountCenterUrl: '/your-platform-account-center',
  accountName: 'Display name',
  userId: '123'
};
```

No account URL is configured by default. The menu then shows an unavailable state. The user ID is a convenience value, not authentication; every request uses the existing session cookie and backend authorization. Only HTTP(S) account links are accepted.

## Structure

- `Studio.tsx`: responsive shell and hash navigation.
- `studioConfig.ts`: module navigation, GET routes and account integration contract.
- `AccountMenu.tsx`: shared account-center entry.
- `Ledger.tsx`: record CRUD, attachments, validation and request states.
- `WorkflowPanel.tsx`: account/record context and read-only list/detail views.
- `studio.css`: scoped controls, layout, responsive breakpoints and theme variables. Light is the default. A dark token set is reserved through `data-theme="dark"`; no theme switch is exposed yet.

Existing preview components are retained for reference but are not mounted by the current entry point. This update is local only.

## Design references

- Overleaf editor: https://docs.overleaf.com/getting-started/how-do-i-use-overleaf/redesigned-overleaf-editor
- eLabFTW records and next steps: https://doc.elabftw.net/docs/6.0/usage/user-guide/experiments/
- USPTO patent search: https://www.uspto.gov/patents/search/patent-public-search

Patterns adapted: persistent navigation, record-centered workspaces, contextual actions, and separate list/detail areas. No AI generation features or unrelated functions are implied.
