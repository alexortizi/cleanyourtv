#!/usr/bin/env bash
# Pull TCL (and optional) example folders from Gathin23/cleanyourtv into examples/.
# Does not touch launcher/ or other tools. Review + commit the diff yourself.
#
# Usage:
#   tools/sync-examples.sh              # fetch + checkout examples/tcl-*
#   tools/sync-examples.sh --dry-run    # list what would be updated
#   PREFIX=tcl-g10 tools/sync-examples.sh   # only examples/${PREFIX}*
set -euo pipefail
cd "$(dirname "$0")/.."

REMOTE="${REMOTE:-cleanyourtv}"
REF="${REF:-main}"
PREFIX="${PREFIX:-tcl-}"
DRY_RUN=0
for arg in "$@"; do
  case "$arg" in
    --dry-run) DRY_RUN=1 ;;
    -h|--help)
      sed -n '2,11p' "$0"
      exit 0
      ;;
    *)
      echo "unknown arg: $arg (try --dry-run)" >&2
      exit 1
      ;;
  esac
done

if ! git remote get-url "$REMOTE" >/dev/null 2>&1; then
  echo "missing remote '$REMOTE'. Add it with:" >&2
  echo "  git remote add cleanyourtv https://github.com/Gathin23/cleanyourtv.git" >&2
  exit 1
fi

git fetch "$REMOTE" "$REF"

DIRS=()
while IFS= read -r name; do
  [ -n "$name" ] || continue
  DIRS+=("examples/$name")
done <<EOF
$(git ls-tree -d --name-only "$REMOTE/$REF:examples" | grep "^${PREFIX}" | sort)
EOF

if [ "${#DIRS[@]}" -eq 0 ]; then
  echo "no examples/${PREFIX}* under $REMOTE/$REF" >&2
  exit 1
fi

echo "source: $REMOTE/$REF"
echo "folders: ${#DIRS[@]} (prefix examples/${PREFIX}*)"
if [ "$DRY_RUN" -eq 1 ]; then
  printf '  %s\n' "${DIRS[@]}"
  exit 0
fi

git checkout "$REMOTE/$REF" -- "${DIRS[@]}"
echo "checked out ${#DIRS[@]} paths. git status / commit when ready."
