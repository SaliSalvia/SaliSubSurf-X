#!/usr/bin/env bash
# =============================================================================
# SaliSurf-X — safe bootstrap push to a NEW / EMPTY GitHub repository.
#
# Usage (from the extracted repository root):
#   bash scripts/upload-to-github.sh https://github.com/OWNER/REPO.git
#
# This helper is for a genuinely empty target repository only. It never force-pushes,
# never changes an existing origin, and refuses credential-bearing URLs. For the
# canonical SaliSubSurf-X repository, clone it first and use salisurf-x-deploy.sh.
# =============================================================================
set -euo pipefail

REMOTE="${1:?Usage: upload-to-github.sh https://github.com/OWNER/REPO.git}"
BRANCH="${2:-main}"

banner() { printf '\n\033[1;36m== %s ==\033[0m\n' "$1"; }
die() { printf '[!] %s\n' "$*" >&2; exit 1; }

case "$REMOTE" in
  https://github.com/*|https://www.github.com/*) ;;
  *) die "Use a normal HTTPS GitHub URL without username, token, or password." ;;
esac
if [[ "$REMOTE" =~ ^https://[^/]*@github\.com/ ]] || [[ "$REMOTE" =~ ^https://[^/]*:[^/]*@ ]]; then
  die "Credential-bearing remote URLs are blocked. Authenticate with 'gh auth login'; never store a token in .git/config."
fi
case "$BRANCH" in
  main) ;;
  *) die "This bootstrap helper only supports the main branch. Use a reviewed workflow for other branches." ;;
esac

banner "0/4 tools and GitHub authentication"
if ! command -v git >/dev/null 2>&1 || ! command -v gh >/dev/null 2>&1; then
  if command -v pkg >/dev/null 2>&1; then
    pkg install -y git gh
  elif command -v apt-get >/dev/null 2>&1; then
    sudo apt-get update
    sudo apt-get install -y git gh
  else
    die "Install git and GitHub CLI (gh), then run 'gh auth login'."
  fi
fi
command -v git >/dev/null 2>&1 || die "git is unavailable."
command -v gh >/dev/null 2>&1 || die "gh is unavailable."
gh auth status >/dev/null 2>&1 || die "Authenticate first: gh auth login"

[ -f android/app/build.gradle.kts ] || die "Run this script from the SaliSurf-X project root."
[ -d .github/workflows ] || die ".github/workflows is missing; the uploaded project would have no CI."

banner "1/4 local repository"
if [ ! -d .git ]; then
  git init -b main
fi
git config --local credential.helper '!gh auth git-credential'
CURRENT_BRANCH="$(git branch --show-current 2>/dev/null || true)"
if [ "$CURRENT_BRANCH" != "main" ]; then
  if git show-ref --verify --quiet refs/heads/main; then
    git switch main || die "Could not switch to main; preserve local changes first."
  else
    git branch -M main || die "Could not create main branch."
  fi
fi

if ! git config user.name >/dev/null 2>&1; then
  git config user.name "$(gh api user --jq .login)"
fi
if ! git config user.email >/dev/null 2>&1; then
  GH_USER="$(gh api user --jq .login)"
  git config user.email "$GH_USER@users.noreply.github.com"
fi

if [ -n "$(git status --porcelain)" ]; then
  git add -A
  VERSION="$(sed -nE 's/.*versionName = "([^"]+)".*/\1/p' android/app/build.gradle.kts | head -n1)"
  [ -n "$VERSION" ] || VERSION="unversioned"
  git commit -m "SaliSurf-X $VERSION (app + API + CI)"
fi

banner "2/4 verify target repository"
if git remote get-url origin >/dev/null 2>&1; then
  EXISTING_ORIGIN="$(git remote get-url origin)"
  [ "$EXISTING_ORIGIN" = "$REMOTE" ] || die "origin already points to $EXISTING_ORIGIN. This script will not replace an existing remote."
else
  git remote add origin "$REMOTE"
fi

OWNER_REPO="$(printf '%s' "$REMOTE" | sed -E 's#^https://(www\.)?github\.com/##; s#\.git$##; s#/$##')"
gh repo view "$OWNER_REPO" >/dev/null 2>&1 || die "Target repository is not accessible: $OWNER_REPO"
REMOTE_REFS="$(git ls-remote origin 2>/dev/null || true)"
if [ -n "$REMOTE_REFS" ]; then
  die "The target repository already has Git refs (branches or tags). This helper is only for a truly empty repository; clone the canonical repository and push fast-forward instead."
fi

banner "3/4 fast-forward-only push"
git push -u origin main || die "Push failed. Nothing was force-pushed; inspect the target history and permissions."
echo "Push succeeded. Backend and Android CI workflows will run."
echo "Main pushes produce build artifacts only. Official releases are created only from"
echo "annotated vX.Y.Z tags whose version exactly matches android/app/build.gradle.kts."
echo "For the canonical repository, use: gh repo clone SaliSalvia/SaliSubSurf-X"
