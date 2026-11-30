const path = require("path");
const { spawnSync } = require("child_process");

const reactScripts = require.resolve("react-scripts/bin/react-scripts.js");
const output = path.resolve(__dirname, "../../../../resources/static/career-app");
const result = spawnSync(process.execPath, [reactScripts, "build"], {
  cwd: path.resolve(__dirname, ".."),
  env: { ...process.env, BUILD_PATH: output },
  stdio: "inherit"
});

if (result.error) throw result.error;
process.exit(result.status ?? 1);
