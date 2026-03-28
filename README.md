# depman

A self-hosted dependency management dashboard for GitHub organizations. Uses [Renovate](https://github.com/renovatebot/renovate) in dry-run mode to scan all your repositories without opening any Pull Requests, then generates a static HTML dashboard showing pending upgrades, version drift across repos, and historical trends stored in a local SQLite database.

![Dashboard screenshot showing pending upgrades, inventory and trends tabs]

## What it does

- Scans all repositories in your GitHub org/account via Renovate (`--dry-run=full`)
- No PRs, no branches, no noise — read-only
- Generates a single self-contained `dashboard.html` with:
  - **Pending Upgrades** — every outdated dependency across all repos, filterable by type and category
  - **Dependency Inventory** — which version of each dependency each repo is on, with drift detection
  - **Trends** — upgrade backlog and drift count over time (requires multiple scans)
- Stores each scan in a local SQLite database to track progress over time
- Supports repository categories (active, high-priority, informational, etc.)

## Prerequisites

| Tool    | Purpose                        |
|---------|--------------------------------|
| Docker  | Runs the Renovate scanner      |
| Java 21+ | Runs the dashboard generator  |
| Maven   | Builds the dashboard generator |
| gh CLI  | Authenticating to GitHub       |

## Setup

**1. Clone and build**
```bash
git clone https://github.com/your-org/depman
cd depman
mvn package -q
```

**2. Configure your GitHub token**
```bash
cp .env.example .env
# Edit .env — set RENOVATE_TOKEN to a GitHub PAT with repo + read:org scopes
# Or if you use the gh CLI:
echo "RENOVATE_TOKEN=$(gh auth token)" >> .env
```

Required token scopes: `repo`, `read:org`

**3. Configure your org**

Edit `renovate-config.json` and set your org or username:
```json
"autodiscoverFilter": ["your-org/*"]
```

**4. (Optional) Set up categories**
```bash
cp repo-categories.example.json repo-categories.json
# Edit repo-categories.json and assign categories to your repos
```

## Usage

**Step 1 — Scan** (runs Renovate dry-run, takes 30–90 min for large orgs):
```bash
./scan.sh
```

**Step 2 — Generate dashboard:**
```bash
java -jar target/depman-1.0-SNAPSHOT.jar
```

Then open `output/dashboard.html` in your browser.

Run both steps periodically (e.g. weekly) to build up trend history in the database.

## Repository categories

Copy `repo-categories.example.json` to `repo-categories.json` and assign each repo a category. Categories are free-form — name them anything you like:

```json
{
  "your-org/payments-api":   "active",
  "your-org/legacy-portal":  "informational",
  "your-org/platform-core":  "high-priority"
}
```

Repos not listed default to `uncategorized`. The dashboard has a category filter so you can focus on e.g. only `active` repositories.

## Excluding repositories

Add repos to `ignoredRepos` in `renovate-config.json` to skip them entirely:

```json
"ignoredRepos": ["your-org/archived-repo", "your-org/mirror"]
```

## Project structure

```
depman/
├── renovate-config.json          # Renovate configuration (dry-run, autodiscover)
├── repo-categories.json          # Your repo categories (gitignored, copy from .example)
├── repo-categories.example.json  # Example categories file
├── scan.sh                       # Step 1: runs Renovate via Docker
├── pom.xml
├── src/main/kotlin/depman/
│   ├── Main.kt                   # Entry point
│   ├── Report.kt                 # Renovate JSON parsing + data model
│   ├── Database.kt               # SQLite persistence
│   └── Dashboard.kt              # HTML dashboard generation
└── output/                       # Generated (gitignored)
    ├── renovate-report.json      # Raw Renovate output
    ├── depman.db                 # SQLite history database
    └── dashboard.html            # Generated dashboard
```

## License

AGPL-3.0-only
