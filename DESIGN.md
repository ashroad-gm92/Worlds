# I.W.S design spec (version 4.0)

I.W.S is an **infinite novel simulation**: a novel you play. The novel layer decides what you read; the game layer decides what is true. One HTML file, no server. Free Gemini (or a local model) is the author.

## Three layers
1. **World** (code + AI): runs on its own. Tension director (build, peak, fade, relax), scene seeds, world tick every 8 turns, rolled events, background world growth every ~12 turns (adds only, capped at 5 entries), hidden clocks.
2. **MC** (code + AI): has a nature (axis leanings learned from the player's choices: 3 matching `style` reports move an axis one step) and habits. A vague or blunt instruction is taken the way he would take it (`mc_took_it`). The 🧍 button lets him act on his own.
3. **Player**: gives intent. The ✍️ tray helps phrase it (want, plan, avoid, check, say, limit) and lists what is in reach (people, projects, open questions, items).

## What code owns (the AI cannot change it)
- Dice: crypto d100, three rolls per turn, outcome table given in words, mismatch triggers one rewrite.
- Skills: grow only from practice. Only checks with purpose improve or risk that succeed give practice; failures give none. Skills unused for 40 turns lose practice (never a level). New skills need a reason.
- Progression ladder (any power system): points from matching practice and routines; steps inside a realm are automatic, gate levels need a risky breakthrough check.
- Projects: finite, 3 to 6 stages, can be completed; a finished project only needs maintenance.
- Items ledger, time and needs, tension, ratings, metrics, scene seed deck, known-world fog.

## Turn
Player text, split into parts. The AI plays a short scene (minutes to an hour), stops at a natural pause, lists unreached parts in `next_up`, which come back next turn. Output shown: your line (tap for how he took it), dice pills each with a one-sentence result, the novel text, small change pills, 👍/👎.
Routines (⏩) skip time: the app rolls period events by world difficulty, the AI writes a montage and a grade (good, mixed, bad); a bad routine gives no growth.

## World creation
Design call, critic call with narrow yes/no checks plus code checks (scale, banned names, brief), one revise call, preview screen (Begin, Change something, Start over), then the opening scene.

## Status (simple)
🧍 Me (condition, needs, power ladder, skills with abilities folded in, nature, home, items), 🎯 Now (goal, projects, people, open questions), 🌍 Around (only what the MC knows), 📜 More (deeds, achievements, journal, background changes).

## Improvement loop
Ratings with reasons, computed metrics and the full export go to review. Notes the AI writes about itself are only suggestions until the player approves them. Changes are made against this spec and tested with the Playwright mock in the repo history.

## Honest limits
Prose quality depends on the model. Studies behind these choices were small. Not tested against real Gemini before each release; the export from play is the real test.

## v4.1 (18 Dec)
- Theme: Ember 1.0 (from the Forge project): dark default, ember orange accent, Inter for UI, Literata for story text, 14px corners.
- Each comma, semicolon or line break in the player's message is one action. The AI answers with `parts` (action, narration, time, check). The app shows action, dice, story for each part. More than 8 parts: the rest carry to the next turn.
- ⏩ Days control replaces the routine sheet: 1 day plays as a turn; more days play as a montage; empty box means the character lives by his nature.
- 📋 Action menu (built from game state, no AI call) replaces the phrasing tray; optional AI "Suggest for this scene".
- Core skills (Body, Mind, Will, Charm, Fortune) and learned skills are one list; each learned skill grows from a core skill (`w.skillCore`, keyword guess otherwise). Realm bonus on checks fed by the ladder. One overall Condition word (Peak to Critical) sets the single dice penalty.
- Every world gets a ladder in its own form; preview shows how the brief was read and why.
- Name lint (banned names, character name in the opening), twist spacing (8 turns), one check per part at most, plain-English rule.

## v5.0 and v5.1 (21 and 25 Dec): name Atlas, theme Flux 2.1
- Look: Flux 2.1 transit signs (green band, square corners, 3px rules, status plates with icon and word, Paper mode for the story page, no emoji icons).
- Setup contract: power, realism, culture (12 packs), scale, hero template; staged world build with resume; code checks.
- Turn: orders binding; max 2 dice checks per turn (code); dialogue and thoughts lints (one rewrite each); auto-continue until disruption; planner picks the hero's agenda for empty-box turns and "he decides"; habits (3+ repeats) with decay; nature drifts back; seeds gated by level and time.
- Records: history log (Chronicle) with snapshots every 10 turns; sync check fixes people who spoke and deaths; per-turn numbers (dialogue, checks, ignored parts, lint fixes) in the export.
- Optional two-step turn (Settings): referee call decides checks, code rolls, writer follows the outcomes. Default is the classic one-call turn.
- Rule registry (rule: number it targets): dice cap: checksPerTurn; dialogue lint: quotePct; thoughts lint: fixes.thoughts; orders binding: ignoredPartsPct; habits: habitsFormed; sync: sync.*.
- Frozen list: saves under `worlds.*`, file name `worlds.html`, old backup import, dice shown before the AI replies, Days control, interactables with Close, export and report box, offline use, key never exported.
- Regression test: `tests/e2e.py` (fake AI, headless browser).

## v5.2 (26 Dec): Ideal, three parts, novel mode, depth
- Ideal: a playable world of anything I choose (fantasy to real life, or a novel I own), where the hero, the world and its people each live by their own logic, so what I do changes a world that keeps going on its own, and every scene reads with the depth of a real novel.
- Three parts, each in three: Hero (body, mind, standing), World (setting, people, events), Interactables (people, places and things, projects and threads). Status tabs: Me / Nearby / World / More.
- Novel mode: epub read into canon on this device (summaries, timeline with days, people with voices, places, power ladder, needs note); canon clock; due events staged, changes recorded; not in backups.
- Needs by level (`need_rules`): a strong cultivator can stop eating or sleeping when the world or novel says so.
- Plan before write: each part carries a short `plan` (goal, obstacle, subtext, 3 concrete details) before the narration; vague-writing lint (one rewrite, counted in fixes.vague).
- Parallel life: `dutiesBlock` weaves needs, projects and habits into scenes without the player typing them.
- Backup: automatic folder backup on desktop with verify, one previous copy, optional passphrase; file backup plus reminder on phones; no report box, automatic error log.
- Real world genre with `real_facts`; people have fear, secret, doing; viewpoint setting (hero or wide).
- Tests: `tests/e2e.py`, `tests/novel.py` (fake epub).
