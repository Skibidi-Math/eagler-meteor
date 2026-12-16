#!/usr/bin/env bash
# The no-publishing rule is retired for this repository: the owner has explicitly asked for the
# game to be playable at the preview URLs, and .github/workflows/pages.yml builds and deploys
# the browser build to GitHub Pages on pushes to main (the preview Worker proxies it). This
# script stays as a documented no-op so anything that still calls it keeps working; restore the
# old gate from git history (this file at e6c0b10) if the rule is ever wanted back.
set -euo pipefail

echo "Publishing check skipped: the owner has explicitly allowed publishing here."
