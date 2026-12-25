// PreToolUse (Read): denies reading large seed-data files (SQL, GeoJSON, CSV) without an explicit limit.
import { readFileSync, statSync } from 'node:fs';
import { basename } from 'node:path';

const MAX_BYTES = 500_000;
const { file_path: file = '', limit } = JSON.parse(readFileSync(0, 'utf8')).tool_input ?? {};
const isSeedData = /\/src\/(main|test)\/resources\/(db|border|csv)\//i.test(file.replaceAll('\\', '/'));
const size = isSeedData ? (statSync(file, { throwIfNoEntry: false })?.size ?? 0) : 0;

if (size > MAX_BYTES && !limit) {
  console.log(JSON.stringify({
    hookSpecificOutput: {
      hookEventName: 'PreToolUse',
      permissionDecision: 'deny',
      permissionDecisionReason:
        `${basename(file)} is ${(size / 1e6).toFixed(1)} MB of seed data. `
        + 'Read a small range with offset and limit, or run `head -c 2000` on it.',
    },
  }));
}
