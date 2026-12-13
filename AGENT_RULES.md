# RO-Model Autonomous Engineering Rules

1. **Scope**: Work ONLY on RO-Model (`GoyDevv/RoModel`). Do not assume anything from other projects.
2. **Operating Loop**: `understand -> reproduce -> root cause -> fix -> verify -> review -> log -> next`. Read actual code before changing it. Never guess.
3. **Branch & Git Hygiene**: Work on a dedicated branch (`audit/deep-fix-run`) with small, focused commits. Never force-push, never rewrite history, and never publish or release anything.
4. **Preserve Team Member Work**: Review recent team commits (`851149d..b560fcf`) carefully. Keep working features (joystick, ModelImporter, CrashLogger, VulkanSafetyGuard, MCP Server + Cloud Relay, VfxManager, animation fixes); fix what broke without deleting features.
5. **Tracking Files**: Keep `AGENT_RULES.md`, `PROGRESS.md`, `BUGS.md`, `DECISIONS.md`, and `LICENSES_AUDIT.md` updated throughout the run and reread them whenever context grows long.
6. **Code Quality**:
   - No placeholders, stubs, or fake fixes.
   - **Zero code comments in Kotlin or GDScript** (no `//`, `/* */`, or `/** */` in any modified or created `.kt` file).
   - Do not remove features or degrade performance.
7. **Verification Honesty**: Mark every item `TESTED` or `UNVERIFIED`. Never claim a test that was not actually run.
8. **License Verification**: Verify every direct/indirect dependency and asset from its original source (not memory or README claims). Flag GPL/AGPL, non-commercial, unknown, or missing licenses. Unknown origin = NOT cleared. Blender is a visual reference only; never copy Blender code or icons.
9. **Done Criteria**: All listed bugs fixed, final audit pass finds nothing new, license audit complete with required notices, build passes, tracking docs updated.
