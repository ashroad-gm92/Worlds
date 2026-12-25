# Atlas regression test
`e2e.py` runs the app in a headless browser at phone size with a fake AI (no key, no cost). It plays turns, Days, interactables, two-step turn, habits, history, and imports old backups. It must print `ERRORS []`.
Run: `python3 tests/e2e.py` (needs Python playwright). Paths inside it point at the author's sandbox; edit the file path at the top lines if you move it. Old backup files it imports are not in the repo.
