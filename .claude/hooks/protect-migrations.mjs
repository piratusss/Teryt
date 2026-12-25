// PreToolUse (Edit|Write): denies changes to Flyway migrations that are already committed.
// Flyway stores a checksum per applied migration, so editing one breaks startup on existing databases.
import { execFileSync } from 'node:child_process';
import { readFileSync } from 'node:fs';
import { basename, dirname } from 'node:path';

const file = JSON.parse(readFileSync(0, 'utf8')).tool_input?.file_path ?? '';
const isMigration = /\/src\/main\/resources\/db\/(migration|data)\/[^/]+\.sql$/i.test(file.replaceAll('\\', '/'));

if (isMigration && isCommitted(file)) {
  console.log(JSON.stringify({
    hookSpecificOutput: {
      hookEventName: 'PreToolUse',
      permissionDecision: 'deny',
      permissionDecisionReason:
        `${basename(file)} is a committed Flyway migration; changing it breaks checksum validation. `
        + 'Add a new migration with a later version instead.',
    },
  }));
}

function isCommitted(path) {
  try {
    execFileSync('git', ['cat-file', '-e', `HEAD:./${basename(path)}`], { cwd: dirname(path), stdio: 'ignore' });
    return true;
  } catch {
    return false;
  }
}
