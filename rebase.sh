#!/usr/bin/env bash
#
# Rebases the chain of gsd-* branches onto each other, starting from the base
# branch (main): gsd-1 onto main, gsd-2 onto gsd-1, and so on. Every rebased
# branch is force-pushed (with lease). Shell version of rebase.ps1.
#
# Usage:
#   ./rebase.sh [--start-from gsd-N] [--base-branch main] [--no-push]
#
#   --start-from   Resume the chain at this branch, e.g. after resolving a conflict.
#   --base-branch  The branch the chain starts from (default: main).
#   --no-push      Rebase the local branches only; push nothing.

set -u

START_FROM=""
BASE_BRANCH="main"
PUSH=true

while [ $# -gt 0 ]; do
    case "$1" in
        --start-from) START_FROM="${2:?--start-from needs a branch name}"; shift 2 ;;
        --base-branch) BASE_BRANCH="${2:?--base-branch needs a branch name}"; shift 2 ;;
        --no-push) PUSH=false; shift ;;
        -h|--help) sed -n '2,14p' "$0" | sed 's/^# \{0,1\}//'; exit 0 ;;
        *) echo "Unknown argument: $1 (see --help)"; exit 1 ;;
    esac
done

# Store the current branch name
ORIGINAL_BRANCH=$(git rev-parse --abbrev-ref HEAD)
echo "Starting from branch: $ORIGINAL_BRANCH"

# Push the base branch to the remote repository
if $PUSH; then
    echo "Pushing '$BASE_BRANCH' branch to the remote repository..."
    if ! git push origin "$BASE_BRANCH"; then
        echo "Failed to push '$BASE_BRANCH' branch. Please check the error and push manually."
        exit 1
    fi
    echo "Successfully pushed '$BASE_BRANCH' branch."
fi

# List all branches following the "gsd-*" pattern, in chain order: by the number of
# commits each is ahead of the base branch, then by natural name order (gsd-2 before
# gsd-10). Ordering by the chain rather than the name keeps suffixed branches such as
# gsd-1a where they actually stack.
git fetch --prune origin > /dev/null
ALL_BRANCHES=()
while IFS= read -r branch; do
    [ -n "$branch" ] && ALL_BRANCHES+=("$branch")
done < <(git branch -r --list "origin/gsd-*" --format="%(refname:short)" | sed 's#^origin/##' | sort -V |
    while IFS= read -r b; do
        printf '%s %s\n' "$(git rev-list --count "origin/$BASE_BRANCH..origin/$b")" "$b"
    done | sort -s -n -k1,1 | cut -d' ' -f2)

if [ ${#ALL_BRANCHES[@]} -eq 0 ]; then
    echo "No branches found matching the pattern 'gsd-*'."
    exit 1
fi

# Apply --start-from filter if provided
START_INDEX=0
if [ -n "$START_FROM" ]; then
    START_INDEX=-1
    for i in "${!ALL_BRANCHES[@]}"; do
        if [ "${ALL_BRANCHES[$i]}" = "$START_FROM" ]; then START_INDEX=$i; break; fi
    done
    if [ "$START_INDEX" -eq -1 ]; then
        echo "Branch '$START_FROM' not found in gsd-* branches. Available branches:"
        printf '  %s\n' "${ALL_BRANCHES[@]}"
        exit 1
    fi
    echo "Resuming from branch: $START_FROM"
fi
BRANCHES=("${ALL_BRANCHES[@]:$START_INDEX}")

echo "Processing the following branches:"
printf '  %s\n' "${BRANCHES[@]}"

# Check for uncommitted changes and stash them if present
HAS_CHANGES=false
if [ -n "$(git status --porcelain --untracked-files=no)" ]; then
    echo "Detected uncommitted changes. Stashing them temporarily..."
    if ! git stash push -m "Temporary stash for rebase script"; then
        echo "Failed to stash changes. Please resolve any issues before running the script."
        exit 1
    fi
    HAS_CHANGES=true
    echo "Changes stashed successfully."
fi

restore_changes() {
    if $HAS_CHANGES; then
        echo "Restoring your uncommitted changes..."
        if git stash pop; then
            echo "Successfully restored your uncommitted changes."
        else
            echo "Warning: Failed to restore stashed changes."
            echo "Restore manually with: git stash pop"
        fi
    fi
}

fail() {
    echo ""
    echo "ERROR: $1"
    echo "Attempting to return to original branch '$ORIGINAL_BRANCH'..."
    if ! git checkout "$ORIGINAL_BRANCH"; then
        echo "Warning: Failed to return to original branch '$ORIGINAL_BRANCH'."
    fi
    restore_changes
    exit 1
}

COUNT=${#BRANCHES[@]}
for i in "${!BRANCHES[@]}"; do
    CURRENT_BRANCH="${BRANCHES[$i]}"

    # Parent: the previous branch in the full list, or the base branch for the first one
    FULL_INDEX=$((START_INDEX + i))
    if [ "$FULL_INDEX" -eq 0 ]; then
        PARENT_BRANCH="$BASE_BRANCH"
    else
        PARENT_BRANCH="${ALL_BRANCHES[$((FULL_INDEX - 1))]}"
    fi

    echo ""
    echo "[$((i + 1))/$COUNT] Rebasing '$CURRENT_BRANCH' onto '$PARENT_BRANCH'..."

    git checkout "$CURRENT_BRANCH" || fail "Failed to checkout branch '$CURRENT_BRANCH'."

    if ! git rebase "$PARENT_BRANCH"; then
        # Leave the rebase in progress so the conflicts can be resolved; the
        # stash stays put and is popped by the resumed run.
        echo ""
        echo "ERROR: Rebase failed for branch '$CURRENT_BRANCH'."
        echo ""
        echo "Resolve the conflicts, then run:"
        echo "    git rebase --continue"
        echo ""
        echo "Once resolved, resume this script from where it left off with:"
        echo "    ./rebase.sh --start-from $CURRENT_BRANCH"
        echo ""
        echo "Or to abort the rebase entirely:"
        echo "    git rebase --abort"
        if $HAS_CHANGES; then
            echo ""
            echo "Your uncommitted changes are stashed. Restore them afterwards with: git stash pop"
        fi
        exit 1
    fi
    echo "Successfully rebased '$CURRENT_BRANCH' onto '$PARENT_BRANCH'."

    if $PUSH; then
        git push --force-with-lease origin "$CURRENT_BRANCH" \
            || fail "Push failed for branch '$CURRENT_BRANCH'. Please check the error and push manually."
        echo "Successfully pushed '$CURRENT_BRANCH'."
    fi
done

echo ""
echo "All branches processed successfully."
echo "Switching back to original branch: $ORIGINAL_BRANCH"
git checkout "$ORIGINAL_BRANCH" || fail "Failed to switch back to original branch '$ORIGINAL_BRANCH'."
restore_changes
echo "Done."
