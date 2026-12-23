# Security

## Reporting a vulnerability

Please report security problems privately, through GitHub's
[private vulnerability reporting](https://github.com/incari-client/incari-client/security/advisories/new),
not in a public issue or discussion.

Tell us what's affected, how to reproduce it, and what an attacker could do with it. We'll reply
within a week. Please give us reasonable time to fix it before you talk about it publicly.

## What's in scope

- The client: anything a server, another player, a resource pack, a shared world or a crafted page
  address can do to a player's machine, browser storage or account.
- Incari accounts and the online service's protocol ([`docs/online-protocol.md`](docs/online-protocol.md)):
  sign-in, sessions, recovery codes, friends, messages and blocking. The service itself is closed
  source; report problems with it the same way.
- The build tool and CI: anything that could put Mojang content, secrets or builds into the
  repository, or run a fork's code on a maintainer's machine.

Out of scope: problems in Minecraft itself, in ViaVersion or TeaVM (report those upstream), and in
builds other people host. The project publishes no builds.

## What watches continuously

- **CodeQL** ([`.github/workflows/codeql.yml`](.github/workflows/codeql.yml)) analyzes the Java
  and JavaScript on every push and pull request, and weekly on a schedule. An open alert merged
  to `main` without a fix fails the review bar.
- **Dependabot** ([`.github/dependabot.yml`](.github/dependabot.yml)) opens weekly PRs for
  Gradle, npm and GitHub Actions updates, so CVE fixes arrive as reviewed bumps instead of being
  found by hand. Gradle bumps run CI first: the library-pins check fails a pin that doesn't match
  Minecraft's version JSON, so a blind merge can't break the build.
- **Secret scanning** is on for the repository. Tokens live in Actions secrets only — no
  credential is committed here ([PUSH-TO-GITHUB.md](PUSH-TO-GITHUB.md): "no tokens pasted
  anywhere"); a leaked token is revoked by regenerating it, never by editing history.

## Past findings (fixed; watch for regressions)

- World import's zip handling refused path traversal entries (`security: refuse traversal zip
  entries before they name or place a world`, #53): any new importer of archives rejects `..`
  and absolute entries before it names or places anything.
- The CodeQL weak-key alert in the client's cryptography (`security: fix the weak-key alert`,
  #47): keys stay random (SecureRandom) and modern-sized; nothing hard-coded, anywhere.

## Supported versions

Only the latest commit on `main` gets fixes.
