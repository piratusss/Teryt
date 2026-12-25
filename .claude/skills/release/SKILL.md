---
name: release
description: Prepare a Teryt release by bumping the version everywhere and updating the bilingual changelog and README.
argument-hint: <new version, e.g. 1.6.0>
disable-model-invocation: true
---

# Prepare a release

New version: $ARGUMENTS

If no version is given above, propose one from the changes (semantic versioning) and ask.

1. **Collect the changes.** Read the current version from `pom.xml`. The repository has no release tags, so find the commit that introduced that version and list what followed it:

   ```bash
   git log --oneline -S'<version>OLD</version>' -- pom.xml
   git log --stat <that commit>..HEAD
   ```

   Also check `git status` for uncommitted work and ask whether it belongs in the release. Describe only changes you can see in the diffs.

2. **Bump the version** in:
   - `pom.xml` (the project `<version>`)
   - `src/main/java/pl/apiraszewski/app/teryt/infrastructure/config/OpenApiConfig.java`
   - `src/main/resources/application.yaml` (`spring.ai.mcp.server.version`)
   - `src/test/java/pl/apiraszewski/app/teryt/ai/mcp/SpatialMcpServerTestIT.java` (two assertions)
   - `AGENTS.md` (project overview and MCP server section)
   - `README.md` (version badge)

   Then search for the old version. Leave historical entries in `CHANGELOG.md` and `README.md` unchanged:

   ```bash
   git grep -nF 'OLD'
   ```

3. **Update `CHANGELOG.md`.** Add `## [X.Y.Z] - YYYY-MM-DD` above the previous release, with the existing section style (`### Dodano / Added`, `### Zmieniono / Changed`, and so on). Write every entry in Polish and English.

4. **Update `README.md`** in both language halves:
   - a `### Wersja X.Y.Z (...)` section and a `### Version X.Y.Z (...)` section, each after the previous version
   - a link to each in the table of contents at the top
   - any feature, endpoint or configuration descriptions that changed

5. **Verify.** Run `./mvnw clean verify -B` (needs Docker). If it cannot run, say so.

6. **Report** the files changed and the test result. Do not commit, tag or push unless asked.
