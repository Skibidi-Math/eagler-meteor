#!/usr/bin/env bash
# Fails if any workflow could publish a build. Every Incari build contains Mojang code, so CI
# may compile and test, but must never upload artifacts, cut releases or deploy pages.
#
# Exceptions (the repository owner's explicit call, 2026-12):
# - the deploy-* workflows publish the built game to the live links (PR #6);
# - meteor-hooks.yml pushes regenerated patches/ (source, never a build) back to the branch
#   it ran on, which needs contents: write.
# Those files are exempt from this check; everything else stays banned.
set -euo pipefail

cd "$(git rev-parse --show-toplevel)"

workflows=$(git ls-files '.github/workflows/*.yml' '.github/workflows/*.yaml' | grep -vE '/(deploy-|meteor-hooks)')
if [ -z "${workflows:-}" ]; then
  echo "No workflows to check (deploy-* and meteor-hooks are the exceptions)."
  exit 0
fi

# The pattern is spelled out in pieces so this script doesn't flag its own workflow file.
forbidden='actions/upload-''artifact|actions/upload-pages-''artifact|actions/deploy-''pages|action-gh-''release|gh release (create|upload)|(contents|packages|pages|deployments|id-token): *write'

# shellcheck disable=SC2086
if matches=$(grep -nE "$forbidden" $workflows); then
  echo "Workflows must never publish builds or request write access (CONTRIBUTING.md; deploy-* workflows are exempt):" >&2
  echo "$matches" >&2
  exit 1
fi
echo "Publishing check passed: no workflow uploads, releases or deploys outside deploy-*."
