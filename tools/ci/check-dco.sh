#!/usr/bin/env bash
# The sign-off requirement is retired: CONTRIBUTING.md now says sign-offs are optional and CI
# doesn't check them (maintainer decision on the "Initial additions" pull request). This script
# stays as a documented no-op so the workflow step that calls it is harmless; deleting the step
# from .github/workflows/ci.yml is tracked separately. Restore the old gate from git history
# (this file at d788975) if the DCO is ever wanted back.
set -euo pipefail

echo "DCO check skipped: sign-offs are optional (see CONTRIBUTING.md)."
