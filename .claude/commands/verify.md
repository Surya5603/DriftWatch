Verify the whole repo builds and all tests pass.

1. Run `mvn -B verify` from the repo root.
2. Run `npm run build` in `driftwatch-ui/` (run `npm ci` first if node_modules is missing).
3. If anything fails: fix the root cause with the smallest change, never delete or weaken a test to make it pass, and re-run.
4. Report: what ran, pass/fail counts, and a short explanation of every fix you made.
