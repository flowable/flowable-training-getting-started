#!/usr/bin/env bash
#
# Rebases the chain of gsd-* branches onto each other, starting from the base
# branch (main): gsd-1 onto main, gsd-1a onto gsd-1, gsd-2 onto gsd-1a, and so on
# (natural name order). Every rebased branch is force-pushed (with lease). Shell
# version of rebase.ps1.
#
# Each branch is rebased with --onto from the point where it left its parent before this run, so
# only the branch's own commits move: a commit you amended or dropped in a parent is
# not replayed into its children.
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
        -h|--help) sed -n '2,19p' "$0" | sed 's/^# \{0,1\}//'; exit 0 ;;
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

# List all branches following the "gsd-*" pattern in natural name order: gsd-1, gsd-1a,
# gsd-2, gsd-2a, ..., gsd-10. The name, not the history, defines the chain, so a chain
# that is out of order (or has two branches on the same commit) is repaired, not kept.
git fetch --prune origin > /dev/null
ALL_BRANCHES=()
while IFS= read -r branch; do
    [ -n "$branch" ] && ALL_BRANCHES+=("$branch")
done < <(git branch -r --list "origin/gsd-*" --format="%(refname:short)" | sed 's#^origin/##' | sort -V)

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

# Where each branch sat on its parent before this run. Candidates, in order: the parent's
# remote tip (its state before your local edits), its local tip, and git's reflog-based
# fork point. Only commits after that point belong to the branch itself.
fork_point() { # parent child
    local parent="$1" child="$2" ref candidate
    ref=$(git rev-parse -q --verify "refs/heads/$child" || git rev-parse -q --verify "refs/remotes/origin/$child")
    for candidate in "refs/remotes/origin/$parent" "refs/heads/$parent"; do
        candidate=$(git rev-parse -q --verify "$candidate") || continue
        if git merge-base --is-ancestor "$candidate" "$ref"; then echo "$candidate"; return; fi
    done
    git merge-base --fork-point "$parent" "$ref" 2>/dev/null
}

OLD_TIPS=()
for i in "${!ALL_BRANCHES[@]}"; do
    if [ "$i" -eq 0 ]; then PARENT="$BASE_BRANCH"; else PARENT="${ALL_BRANCHES[$((i - 1))]}"; fi
    OLD_TIPS+=("$(fork_point "$PARENT" "${ALL_BRANCHES[$i]}")")
done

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
EMPTY_BRANCHES=()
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

    # Move only the commits since the branch's old fork point; if there is none or the
    # branch has moved since (e.g. when resuming), fall back to a plain rebase.
    OLD_PARENT_TIP="${OLD_TIPS[$FULL_INDEX]}"
    if [ -n "$OLD_PARENT_TIP" ] && git merge-base --is-ancestor "$OLD_PARENT_TIP" HEAD; then
        REBASE_ARGS=(--onto "$PARENT_BRANCH" "$OLD_PARENT_TIP")
    else
        echo "Note: no fork point of '$CURRENT_BRANCH' on '$PARENT_BRANCH' found; doing a plain rebase."
        REBASE_ARGS=("$PARENT_BRANCH")
    fi

    if ! git rebase "${REBASE_ARGS[@]}"; then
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
    if [ "$(git rev-list --count "$PARENT_BRANCH..$CURRENT_BRANCH")" -eq 0 ]; then
        echo "WARNING: '$CURRENT_BRANCH' has no commits of its own on top of '$PARENT_BRANCH'."
        echo "         Its solution is already in '$PARENT_BRANCH' (or the branch is empty)."
        EMPTY_BRANCHES+=("$CURRENT_BRANCH")
    fi

    if $PUSH; then
        git push --force-with-lease origin "$CURRENT_BRANCH" \
            || fail "Push failed for branch '$CURRENT_BRANCH'. Please check the error and push manually."
        echo "Successfully pushed '$CURRENT_BRANCH'."
    fi
done

echo ""
echo "All branches processed successfully."
if [ ${#EMPTY_BRANCHES[@]} -gt 0 ]; then
    echo "Branches without commits of their own (check them): ${EMPTY_BRANCHES[*]}"
fi
echo "Switching back to original branch: $ORIGINAL_BRANCH"
git checkout "$ORIGINAL_BRANCH" || fail "Failed to switch back to original branch '$ORIGINAL_BRANCH'."
restore_changes
echo "Done."
