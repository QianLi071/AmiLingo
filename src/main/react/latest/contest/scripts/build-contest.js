const path = require("path");
const { spawnSync } = require("child_process");

const reactScripts = require.resolve("react-scripts/bin/react-scripts.js");
const output = path.resolve(__dirname, "../../../../resources/static/contest-app");
const result = spawnSync(process.execPath, [reactScripts, "build"], {
  cwd: path.resolve(__dirname, ".."),
  // Deployment artifacts do not need sourcemaps; keep .map files out of the repo.
  env: { ...process.env, BUILD_PATH: output, GENERATE_SOURCEMAP: "false" },
  stdio: "inherit"
});

if (result.error) throw result.error;
process.exit(result.status ?? 1);