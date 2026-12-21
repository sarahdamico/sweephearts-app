// Runs the Gradle wrapper with this script's arguments on any OS, for use from npm scripts.
import { spawnSync } from 'node:child_process';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';

const repoRoot = fileURLToPath(new URL('..', import.meta.url));
const isWindows = process.platform === 'win32';
// Use the full path, because some Windows setups don't search the current directory for commands.
// Windows can only run a .bat file through a shell, which needs the path quoted.
const wrapper = isWindows ? `"${join(repoRoot, 'gradlew.bat')}"` : join(repoRoot, 'gradlew');
const result = spawnSync(wrapper, process.argv.slice(2), {
  cwd: repoRoot,
  stdio: 'inherit',
  shell: isWindows,
});
process.exit(result.status ?? 1);
