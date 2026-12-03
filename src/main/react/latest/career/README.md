# AmiLingo Career Frontend

This directory contains the standalone React frontend for the Career and Internship module.

It is intentionally isolated from the shared React scaffold in the parent directory. It does not require changes to the parent's `App.js`, `package.json`, `public`, or `src` files.

## Commands

```bash
npm install
npm start
npm test -- --watchAll=false --runInBand
npm run build
```

`npm run build` writes a normal standalone build to this directory's `build/` folder.

`npm run build:spring` is an optional integration command that writes the production bundle to `src/main/resources/static/career-app/`. Run it only when the project maintainer wants to refresh the Spring Boot static assets.

The frontend expects the existing Career API under `/api/v1/career` and the existing Career local-storage helpers under `/career/`.
