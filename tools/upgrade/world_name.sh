#!/usr/bin/env bash
# M76: the world-name rule of gradle/dev-runs.gradle for the scripts that delete run/saves/<name> (build_reference.sh, chain.sh).
# Sourced; check_world_name <name> exits 1 unless <name> is a plain folder name: not empty, no / \ : .. or control character, no
# leading / trailing space, no trailing dot, and not one of the user's worlds ("Bettacraft Schaukasten", "Bettacraft Medien").
# An empty name used to make `rm -rf "$REPO/run/saves/$NAME"` delete every world.
check_world_name() {
    local n="$1" why=""
    case "$n" in
        "") why="an empty name" ;;
        *[/\\:]*) why="a path separator or colon" ;;
        *..*) why="'..'" ;;
        " "* | *" ") why="a leading or trailing space" ;;
        *.) why="a trailing dot" ;;
        *[[:cntrl:]]*) why="a control character" ;;
        "Bettacraft Schaukasten" | "Bettacraft Medien") why="the name of a world of the user" ;;
    esac
    if [ -n "$why" ]; then
        echo "refusing the world name '$n': $why" >&2
        exit 1
    fi
}
