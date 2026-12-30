# Versioning and commits

Commits follow [Conventional Commits](https://www.conventionalcommits.org): `feat:`, `fix:`, `docs:`, `ci:`, `build:`, `chore:`.

Versions follow [Semantic Versioning](https://semver.org). Before 1.0.0, a new feature raises the middle number and a fix the last.

## Releasing
1. Add the changes to `CHANGELOG.md` and commit.
2. `git tag -a v0.3.1 -m "v0.3.1"`
3. `git push origin main --follow-tags`
