#!/usr/bin/env bash
# M78: the one GitHub release of a version (release.yml, job "release"). Every version has one release, tag v<version> (e.g.
# v1.66.0), with the jars of all ten combinations; each of the ten tag runs v<version>+<loader>-<mc> attaches its own jar (and
# its .sha256) to it. The tag v<version> is pushed before the loader tags (tools/ci/push_tags.sh, on the commit of master);
# the release is never created on another commit (--verify-tag).
#   - the first run to get here creates the release (title "Bettacraft <version>", its release notes, pre-release for
#     -alpha / -beta / -rc); two runs at the same time: the one that loses the race finds the release and goes on
#   - the main run (RELEASE_MAIN=true: the NeoForge tag of master) sets the title, the notes of master's CHANGELOG, the
#     pre-release flag and "latest" (LATEST), and attaches the modpack zip
#   - every run uploads its files with --clobber, so a re-run replaces them by name
#
# Environment: GH_TOKEN, GITHUB_REPOSITORY, VERSION, TYPE (alpha / beta / release), JAR, RELEASE_MAIN, LATEST;
# NOTES (default build/release-notes.md), MODPACK (default build/distributions/bettacraft-modpack-<version>.zip).
# DRY_RUN=true prints the gh commands instead of running them.
set -euo pipefail

fail() { echo "::error::$1"; exit 1; }
: "${VERSION:?}" "${TYPE:?}" "${JAR:?}" "${GITHUB_REPOSITORY:?}"
RELEASE_MAIN=${RELEASE_MAIN:-false}
LATEST=${LATEST:-false}
NOTES=${NOTES:-build/release-notes.md}
MODPACK=${MODPACK:-build/distributions/bettacraft-modpack-$VERSION.zip}
tag="v$VERSION"
title="Bettacraft $VERSION"
pre=false
[ "$TYPE" = release ] || pre=true

run() {
  if [ "${DRY_RUN:-false}" = true ]; then echo "gh $*"; else gh "$@"; fi
}

files=("$JAR" "$JAR.sha256")
[ "$RELEASE_MAIN" = true ] && files+=("$MODPACK")
for f in "${files[@]}" "$NOTES"; do [ -f "$f" ] || fail "$f is missing"; done

if [ "${DRY_RUN:-false}" != true ]; then
  gh api "repos/$GITHUB_REPOSITORY/git/ref/tags/$tag" > /dev/null 2>&1 \
    || fail "the tag $tag of the release is not on GitHub: tools/ci/push_tags.sh pushes it before the loader tags"
fi

if [ "${DRY_RUN:-false}" = true ] || ! gh release view "$tag" --repo "$GITHUB_REPOSITORY" > /dev/null 2>&1; then
  if ! run release create "$tag" --repo "$GITHUB_REPOSITORY" --verify-tag --title "$title" --notes-file "$NOTES" \
      --prerelease="$pre" --latest=false; then
    # another run of this version created it in the meantime
    gh release view "$tag" --repo "$GITHUB_REPOSITORY" > /dev/null || fail "could not create the release $tag"
    echo "the release $tag was created by another run"
  fi
fi

if [ "$RELEASE_MAIN" = true ]; then
  run release edit "$tag" --repo "$GITHUB_REPOSITORY" --title "$title" --notes-file "$NOTES" --prerelease="$pre" --latest="$LATEST"
fi

run release upload "$tag" --repo "$GITHUB_REPOSITORY" --clobber "${files[@]}"
echo "release $tag: $(printf '%s ' "${files[@]##*/}")"
