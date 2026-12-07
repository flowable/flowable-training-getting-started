# Rebases the chain of gsd-* branches onto each other, starting from the base
# branch (main): gsd-1 onto main, gsd-1a onto gsd-1, gsd-2 onto gsd-1a, and so on
# (natural name order). Every rebased branch is force-pushed (with lease).
#
# Each branch is rebased with --onto from the point where it left its parent before this run, so
# only the branch's own commits move: a commit you amended or dropped in a parent is
# not replayed into its children.
#
# Usage:
#   .\rebase.ps1 [-StartFrom gsd-N] [-BaseBranch main] [-NoPush]
#
#   -StartFrom   Resume the chain at this branch, e.g. after resolving a conflict.
#   -BaseBranch  The branch the chain starts from (default: main).
#   -NoPush      Rebase the local branches only; push nothing.
param(
    [string]$StartFrom = "",
    [string]$BaseBranch = "main",
    [switch]$NoPush
)

# Natural order of gsd-* names: gsd-1, gsd-1a, gsd-2, gsd-2a, ..., gsd-10
function Get-ChainKey([string]$name)
{
    $m = [regex]::Match($name, '^gsd-(\d+)(.*)$')
    if (-not $m.Success) { return "999999|$name" }
    return "{0:D6}|{1}" -f [int]$m.Groups[1].Value, $m.Groups[2].Value
}

# Where a branch sat on its parent before this run. Candidates, in order: the parent's
# remote tip (its state before your local edits), its local tip, and git's reflog-based
# fork point. Only commits after that point belong to the branch itself.
function Get-ForkPoint([string]$parent, [string]$child)
{
    $ref = git rev-parse -q --verify "refs/heads/$child" 2>$null
    if ($LASTEXITCODE -ne 0 -or -not $ref) { $ref = git rev-parse -q --verify "refs/remotes/origin/$child" 2>$null }
    foreach ($candidate in @("refs/remotes/origin/$parent", "refs/heads/$parent"))
    {
        $sha = git rev-parse -q --verify $candidate 2>$null
        if ($LASTEXITCODE -ne 0 -or -not $sha) { continue }
        git merge-base --is-ancestor $sha $ref
        if ($LASTEXITCODE -eq 0) { return $sha }
    }
    $sha = git merge-base --fork-point $parent $ref 2>$null
    if ($LASTEXITCODE -eq 0) { return $sha }
    return $null
}

# Store the current branch name
$originalBranch = git rev-parse --abbrev-ref HEAD
Write-Output "Starting from branch: $originalBranch"

# Push the base branch to the remote repository
if (-not $NoPush)
{
    Write-Output "Pushing '$BaseBranch' branch to the remote repository..."
    git push origin $BaseBranch
    if ($LASTEXITCODE -ne 0)
    {
        Write-Output "Failed to push '$BaseBranch' branch. Please check the error and push manually."
        exit 1
    }
    Write-Output "Successfully pushed '$BaseBranch' branch."
}

# List all branches following the "gsd-*" pattern in natural name order. The name, not the
# history, defines the chain, so a chain that is out of order is repaired, not kept.
git fetch --prune origin | Out-Null
$allBranches = @(git branch -r --list "origin/gsd-*" --format="%(refname:short)" |
        ForEach-Object { $_ -replace "^origin/", "" } |
        Where-Object { $_ -ne "" } |
        Sort-Object { Get-ChainKey $_ })

if ($allBranches.Count -eq 0)
{
    Write-Output "No branches found matching the pattern 'gsd-*'."
    exit 1
}

# Apply -StartFrom filter if provided
$startIndex = 0
if ($StartFrom -ne "")
{
    $startIndex = [Array]::IndexOf($allBranches, $StartFrom)
    if ($startIndex -eq -1)
    {
        Write-Output "Branch '$StartFrom' not found in gsd-* branches. Available branches:"
        $allBranches | ForEach-Object { Write-Output "  $_" }
        exit 1
    }
    Write-Output "Resuming from branch: $StartFrom"
}
$branches = @($allBranches[$startIndex..($allBranches.Count - 1)])

Write-Output "Processing the following branches:"
$branches | ForEach-Object { Write-Output "  $_" }

# Remember where every branch sits on its parent before anything moves
$oldTips = @()
for ($j = 0; $j -lt $allBranches.Count; $j++) {
    $parent = if ($j -eq 0) { $BaseBranch } else { $allBranches[$j - 1] }
    $oldTips += , (Get-ForkPoint $parent $allBranches[$j])
}

# Check for uncommitted changes to tracked files and stash them if present
$status = git status --porcelain --untracked-files=no
$hasChanges = $false
if ($status)
{
    Write-Output "Detected uncommitted changes. Stashing them temporarily..."
    git stash push -m "Temporary stash for rebase script"
    if ($LASTEXITCODE -ne 0)
    {
        Write-Output "Failed to stash changes. Please resolve any issues before running the script."
        exit 1
    }
    $hasChanges = $true
    Write-Output "Changes stashed successfully."
}

$rebaseStopped = $false
$emptyBranches = @()
try
{
    for ($i = 0; $i -lt $branches.Count; $i++) {
        $currentBranch = $branches[$i]

        # Parent: the previous branch in the full list, or the base branch for the first one
        $fullIndex = $startIndex + $i
        $parentBranch = if ($fullIndex -eq 0) { $BaseBranch } else { $allBranches[$fullIndex - 1] }

        Write-Output ""
        Write-Output "[$( $i + 1 )/$( $branches.Count )] Rebasing '$currentBranch' onto '$parentBranch'..."

        git checkout $currentBranch
        if ($LASTEXITCODE -ne 0)
        {
            throw "Failed to checkout branch '$currentBranch'."
        }

        # Move only the commits since the branch's old fork point; if there is none or the
        # branch has moved since (e.g. when resuming), fall back to a plain rebase.
        $oldParentTip = $oldTips[$fullIndex]
        $onOldTip = $false
        if ($oldParentTip)
        {
            git merge-base --is-ancestor $oldParentTip HEAD
            $onOldTip = ($LASTEXITCODE -eq 0)
        }
        if ($onOldTip)
        {
            git rebase --onto $parentBranch $oldParentTip
        }
        else
        {
            Write-Output "Note: no fork point of '$currentBranch' on '$parentBranch' found; doing a plain rebase."
            git rebase $parentBranch
        }
        if ($LASTEXITCODE -ne 0)
        {
            # Leave the rebase in progress so the conflicts can be resolved; the
            # stash stays put and is popped by the resumed run.
            $rebaseStopped = $true
            Write-Output ""
            Write-Output "ERROR: Rebase failed for branch '$currentBranch'."
            Write-Output ""
            Write-Output "Resolve the conflicts, then run:"
            Write-Output "    git rebase --continue"
            Write-Output ""
            Write-Output "Once resolved, resume this script from where it left off with:"
            Write-Output "    .\rebase.ps1 -StartFrom $currentBranch"
            Write-Output ""
            Write-Output "Or to abort the rebase entirely:"
            Write-Output "    git rebase --abort"
            if ($hasChanges)
            {
                Write-Output ""
                Write-Output "Your uncommitted changes are stashed. Restore them afterwards with: git stash pop"
            }
            exit 1
        }
        Write-Output "Successfully rebased '$currentBranch' onto '$parentBranch'."

        $ownCommits = [int](git rev-list --count "$parentBranch..$currentBranch")
        if ($ownCommits -eq 0)
        {
            Write-Output "WARNING: '$currentBranch' has no commits of its own on top of '$parentBranch'."
            Write-Output "         Its solution is already in '$parentBranch' (or the branch is empty)."
            $emptyBranches += $currentBranch
        }

        if (-not $NoPush)
        {
            git push --force-with-lease origin $currentBranch
            if ($LASTEXITCODE -ne 0)
            {
                throw "Push failed for branch '$currentBranch'. Please check the error and push manually."
            }
            Write-Output "Successfully pushed '$currentBranch'."
        }
    }

    Write-Output ""
    Write-Output "All branches processed successfully."
    if ($emptyBranches.Count -gt 0)
    {
        Write-Output "Branches without commits of their own (check them): $( $emptyBranches -join ', ' )"
    }
    Write-Output "Switching back to original branch: $originalBranch"
    git checkout $originalBranch
    if ($LASTEXITCODE -ne 0)
    {
        throw "Failed to switch back to original branch '$originalBranch'."
    }
    Write-Output "Done."
}
catch
{
    Write-Output ""
    Write-Output "ERROR: $_"

    Write-Output "Attempting to return to original branch '$originalBranch'..."
    git checkout $originalBranch
    if ($LASTEXITCODE -ne 0)
    {
        Write-Output "Warning: Failed to return to original branch '$originalBranch'."
    }

    exit 1
}
finally
{
    if ($hasChanges -and -not $rebaseStopped)
    {
        Write-Output "Restoring your uncommitted changes..."
        git stash pop
        if ($LASTEXITCODE -ne 0)
        {
            Write-Output "Warning: Failed to restore stashed changes."
            Write-Output "Restore manually with: git stash pop"
        }
        else
        {
            Write-Output "Successfully restored your uncommitted changes."
        }
    }
}
