# AI Bad Smells

A working list of patterns that AI-written code tends to exhibit which hurt
readability and maintainability. Use this as a checklist when reviewing or
refactoring.

---

## 1. Defensive sludge

Code that guards against scenarios that cannot happen.

- `try/except` around code that has no failure mode, or that catches an
  exception only to re-raise it wrapped in something less informative.
- `if x is not None` checks on values the caller already guarantees.
- `isinstance` checks for types the only caller ever passes.
- Input validation at internal boundaries "just in case" — validation belongs
  at system edges (user input, external APIs), not between two functions you
  control.
- Fallback values for cases that would indicate a real bug if they occurred.

**Rule of thumb:** if the guard fires, would that mean a bug elsewhere? If yes,
let it crash — a stack trace is more useful than a silent default.

---

## 2. Over-explanation

Comments and docstrings that add no information beyond what the code says.

- Docstrings restating the function signature in English.
- Comments narrating *what* the code does (`# loop over items`) rather than
  *why* a non-obvious choice was made.
- Section banners (`# ===== HELPERS =====`) in short files.
- Module-level prose explaining a "design philosophy" that the code itself
  already expresses.
- Type hints duplicated in the docstring.

**Rule of thumb:** if deleting the comment would not confuse a future reader,
delete it. Comments should explain hidden constraints, subtle invariants, or
workarounds — not narrate.

---

## 3. Premature abstraction

Structure introduced for hypothetical future needs.

- A `BaseFooStrategy` with exactly one subclass.
- Config dicts, registries, or factories where a direct function call would do.
- `**kwargs` plumbing "for extensibility" with no second caller.
- Helpers used exactly once, named generically (`_process`, `_handle`,
  `_do_work`).
- Parameterization on dimensions that have never varied and have no concrete
  plan to vary.

**Rule of thumb:** three similar lines beat a premature abstraction. Wait for
the third real use case before generalizing.

---

## 4. Stale scaffolding

Artifacts of an earlier version of the code that no one removed.

- `# TODO` / `# FIXME` / `# NOTE: kept for backwards compat` with no ticket,
  no date, no owner.
- Dead branches behind flags that are always one value.
- Re-exports or shims for renames that have already propagated through the
  codebase.
- Commented-out code.
- Unused imports, unused parameters renamed to `_unused`.
- `# removed X` placeholder comments where code used to be.

**Rule of thumb:** if you are certain it is unused, delete it. Git remembers.

---

## 5. Naming tells

Names that hint the author was hedging or pattern-matching rather than thinking.

- Adjectives suggesting iteration: `enhanced_`, `improved_`, `_v2`, `_new`,
  `_final`, `_better`.
- Generic catch-alls: `helper`, `utils`, `manager`, `handler`, `processor`.
- Variables that restate the type: `result_dict`, `items_list`, `name_str`.
- Pluralized module names that become dumping grounds (`utilities.py`,
  `helpers.py`).
- Functions named after their position in a pipeline (`step_2`,
  `post_process`) instead of what they do.

**Rule of thumb:** the name should describe what the thing *is* or *does*,
not where it sits or how it was made.

---

## 6. Test smells

- Tests that assert on log strings or exception messages rather than behavior.
- Tests that mock the very thing they claim to test.
- One giant `test_everything` instead of focused cases with clear names.
- Fixtures and setup wider than the code under test.
- Tests that pass regardless of whether the implementation is correct
  (tautologies, e.g. asserting `f(x) == f(x)`).
- Snapshot tests for outputs no one will read when they change.

**Rule of thumb:** a test should fail for one reason, and the failure message
should point at the cause.

---

## 7. Notebook and script smells

Particularly relevant in research / benchmarking codebases.

- Copy-pasted cells with one constant changed.
- Plotting boilerplate re-implemented per benchmark instead of factored once.
- Hardcoded paths and magic numbers scattered across files.
- Cells whose output is the only documentation of what they did.
- Out-of-order execution dependencies (cell 7 depends on cell 3 having been
  re-run).
- Results committed alongside code with no provenance (what commit, what
  hardware, what date).

**Rule of thumb:** if a benchmark cannot be re-run from a clean kernel and
produce the same numbers, it is not a benchmark, it is an anecdote.

---

## 8. Structural smells

- Functions that take a config object and use three fields out of twenty.
- Return types that are tuples of unrelated things ("returns the result and
  also the time it took and also a log").
- Implicit coupling via module-level mutable state.
- Circular or near-circular imports patched with local imports inside
  functions.
- Files that grow past ~500 lines without a clear single responsibility.

---

## How to use this list

1. Pick one category per pass — do not try to fix everything at once.
2. Grep for the specific markers (`# TODO`, `try:`, `_v2`, etc.) to surface
   candidates.
3. For each hit, ask: *would a reader unfamiliar with the history understand
   why this is here?* If not, either delete it or replace it with code that
   explains itself.
4. Prefer deletion over rewriting. The cleanest code is the code that is not
   there.
