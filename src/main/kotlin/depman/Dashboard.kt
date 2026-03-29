// SPDX-License-Identifier: AGPL-3.0-only
package depman

import java.time.LocalDate
import kotlin.math.abs

fun buildDashboard(
    report: RenovateReport,
    rows: List<UpgradeRow>,
    inventory: Map<String, InventoryEntry>,
    history: List<ScanHistory>,
    owner: String = "your-org"
): String {
    val totalRepos    = report.repositories.size
    val totalUpgrades = rows.size
    val byType        = rows.groupingBy { it.updateType }.eachCount()
    val driftCount    = inventory.values.count { it.versions.size > 1 }
    val generated     = LocalDate.now().toString()

    return buildString {
        appendLine(htmlHead(owner))
        appendLine("<body>")
        appendLine(header(generated, owner))
        appendLine(stats(totalRepos, totalUpgrades, byType, driftCount))
        appendLine(tabs())
        appendLine(upgradesTab(rows, report, owner))
        appendLine(inventoryTab(inventory, owner))
        appendLine(trendsTab(history))
        appendLine("</body>")
        appendLine(script())
        appendLine("</html>")
    }
}

// ── HTML sections ─────────────────────────────────────────────────────────────

private fun htmlHead(owner: String) = """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8">
<title>Dependency Dashboard — $owner</title>
<script>if(localStorage.getItem('dark'))document.documentElement.classList.add('dark')</script>
<style>
  :root {
    --bg:#f7fafc;--bg2:#fff;--border:#e2e8f0;--text:#2d3748;--text2:#718096;
    --text3:#4a5568;--hdr:#1a202c;--th:#edf2f7;--row-hover:#f7fafc;
    --row-border:#f0f4f8;--code:#edf2f7;--input-border:#cbd5e0;--link:#3182ce;
  }
  .dark {
    --bg:#0d1117;--bg2:#161b22;--border:#30363d;--text:#e6edf3;--text2:#8b949e;
    --text3:#8b949e;--hdr:#010409;--th:#21262d;--row-hover:#1c2128;
    --row-border:#21262d;--code:#21262d;--input-border:#30363d;--link:#58a6ff;
  }
  *{box-sizing:border-box;margin:0;padding:0}
  body{font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',sans-serif;background:var(--bg);color:var(--text);transition:background .2s,color .2s}
  header{background:var(--hdr);color:#fff;padding:20px 32px;display:flex;align-items:center;justify-content:space-between}
  header h1{font-size:22px;font-weight:700}
  header p{font-size:13px;color:#a0aec0;margin-top:4px}
  .toggle{display:flex;align-items:center;gap:8px;cursor:pointer;font-size:13px;color:#a0aec0;user-select:none}
  .track{width:40px;height:22px;background:#4a5568;border-radius:11px;position:relative;transition:background .2s}
  .track.on{background:#3182ce}
  .thumb{width:16px;height:16px;background:#fff;border-radius:50%;position:absolute;top:3px;left:3px;transition:left .2s}
  .track.on .thumb{left:21px}
  .stats{display:flex;gap:16px;padding:20px 32px;flex-wrap:wrap}
  .stat{background:var(--bg2);border:1px solid var(--border);border-radius:8px;padding:16px 24px;min-width:130px}
  .stat .num{font-size:28px;font-weight:700}
  .stat .lbl{font-size:12px;color:var(--text2);margin-top:2px}
  .stat.major .num{color:#e53e3e}.stat.minor .num{color:#dd6b20}.stat.patch .num{color:#38a169}.stat.drift .num{color:#dd6b20}
  .tabs{display:flex;padding:0 32px;border-bottom:2px solid var(--border);margin-bottom:16px}
  .tab{padding:10px 24px;cursor:pointer;font-size:14px;font-weight:600;color:var(--text2);border-bottom:2px solid transparent;margin-bottom:-2px}
  .tab.active{color:var(--text);border-bottom-color:#3182ce}
  .tab-content{display:none}.tab-content.active{display:block}
  .toolbar{padding:0 32px 16px;display:flex;align-items:center;flex-wrap:wrap;gap:8px}
  .toolbar input[type=text],.toolbar select{padding:8px 12px;border:1px solid var(--input-border);border-radius:6px;font-size:14px;background:var(--bg2);color:var(--text)}
  .toolbar input[type=text]{width:280px}
  .toolbar label{font-size:13px;color:var(--text3);cursor:pointer;display:flex;align-items:center;gap:4px}
  table{width:calc(100% - 64px);margin:0 32px 40px;border-collapse:collapse;background:var(--bg2);border:1px solid var(--border);border-radius:8px;overflow:hidden}
  th{background:var(--th);text-align:left;padding:10px 14px;font-size:11px;font-weight:700;text-transform:uppercase;letter-spacing:.05em;color:var(--text3)}
  td{padding:8px 14px;font-size:13px;border-top:1px solid var(--row-border);vertical-align:middle}
  tr:hover td{background:var(--row-hover)}
  a{color:var(--link);text-decoration:none}a:hover{text-decoration:underline}
  code{background:var(--code);color:var(--text);padding:1px 6px;border-radius:3px;font-size:12px}
  .count{padding:0 32px 8px;font-size:13px;color:var(--text2)}
  .badge{padding:2px 7px;border-radius:3px;font-size:11px;font-weight:700;color:#fff}
  .b-major{background:#e53e3e}.b-minor{background:#dd6b20}.b-patch{background:#38a169}
  .b-pin{background:#3182ce}.b-digest{background:#805ad5}.b-other{background:#718096}
  .dep-link{cursor:pointer;color:var(--link);text-decoration:underline dotted}
  .cat{display:inline-block;padding:2px 8px;border-radius:10px;font-size:11px;font-weight:600}
  .b-drift{background:#f6ad55;color:#7b341e}.b-outdated{background:#fc8181;color:#742a2a}
  .b-latest{background:#68d391;color:#1c4532}
  .trends-wrap{padding:0 32px 32px}
  .trends-wrap h3{font-size:15px;font-weight:600;margin-bottom:12px;color:var(--text)}
  .chart-legend{display:flex;gap:20px;margin-bottom:12px;font-size:12px;color:var(--text2)}
  .legend-dot{width:10px;height:10px;border-radius:50%;display:inline-block;margin-right:4px}
  .no-data{color:var(--text2);font-size:14px;padding:40px 0;text-align:center}
  svg text{fill:var(--text2);font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',sans-serif}
</style>
</head>
""".trimIndent()

private fun header(generated: String, owner: String) = """
<header>
  <div>
    <h1>Dependency Dashboard</h1>
    <p>$owner/* &nbsp;·&nbsp; Generated $generated &nbsp;·&nbsp; Renovate dry-run</p>
  </div>
  <div class="toggle" onclick="toggleDark()">
    <span>Dark mode</span>
    <div class="track" id="trk"><div class="thumb"></div></div>
  </div>
</header>
""".trimIndent()

private fun stats(repos: Int, upgrades: Int, byType: Map<String, Int>, drift: Int) = """
<div class="stats">
  <div class="stat"><div class="num">$repos</div><div class="lbl">Repositories</div></div>
  <div class="stat"><div class="num">$upgrades</div><div class="lbl">Pending upgrades</div></div>
  <div class="stat major"><div class="num">${byType["major"] ?: 0}</div><div class="lbl">Major</div></div>
  <div class="stat minor"><div class="num">${byType["minor"] ?: 0}</div><div class="lbl">Minor</div></div>
  <div class="stat patch"><div class="num">${byType["patch"] ?: 0}</div><div class="lbl">Patch</div></div>
  <div class="stat drift"><div class="num">$drift</div><div class="lbl">Version drift</div></div>
</div>
""".trimIndent()

private fun tabs() = """
<div class="tabs">
  <div class="tab active"  onclick="switchTab('upgrades',this)">Pending Upgrades</div>
  <div class="tab"         onclick="switchTab('inventory',this)">Dependency Inventory</div>
  <div class="tab"         onclick="switchTab('trends',this)">Trends</div>
</div>
""".trimIndent()

// ── Tab 1: Upgrades ───────────────────────────────────────────────────────────

private fun upgradesTab(rows: List<UpgradeRow>, report: RenovateReport, owner: String): String {
    val repos      = report.repositories.keys.sorted()
    val categories = rows.map { it.category }.toSortedSet()
    val repoOptions = repos.joinToString("") {
        val name = it.removePrefix("$owner/")
        "<option value=\"$name\">$name</option>"
    }
    val catOptions  = categories.joinToString("") { "<option value=\"$it\">$it</option>" }
    val tableRows = rows.joinToString("") { r ->
        val repoDisplay = r.repo.removePrefix("$owner/")
        """<tr data-cat="${r.category}" data-repo="$repoDisplay">
          <td>
            <a href="https://github.com/${r.repo}" target="_blank">$repoDisplay</a>
            ${categoryBadge(r.category)}
          </td>
          <td><span class="dep-link" onclick="drillDown('${r.dep.replace("'", "\\'")}')">${r.dep}</span></td>
          <td>${r.datasource}</td>
          <td><code>${r.currentVersion}</code></td>
          <td><code>${r.latestVersion}</code></td>
          <td>${typeBadge(r.updateType)}</td>
          <td style="font-size:12px;color:var(--text2)">${r.packageFile}</td>
        </tr>"""
    }
    return """
<div id="tab-upgrades" class="tab-content active">
  <div class="toolbar">
    <input type="text" id="u-search" placeholder="Search dependency or repo…" oninput="filterUpgrades()">
    <select id="u-type" onchange="filterUpgrades()">
      <option value="">All types</option>
      <option value="major">Major</option><option value="minor">Minor</option>
      <option value="patch">Patch</option><option value="pin">Pin</option><option value="digest">Digest</option>
    </select>
    <select id="u-repo" onchange="filterUpgrades()">
      <option value="">All repos</option>$repoOptions
    </select>
    <select id="u-cat" onchange="filterUpgrades()">
      <option value="">All categories</option>$catOptions
    </select>
  </div>
  <div class="count" id="u-count"></div>
  <table>
    <thead><tr><th>Repo</th><th>Dependency</th><th>Manager</th><th>Current</th><th>Latest</th><th>Type</th><th>File</th></tr></thead>
    <tbody id="u-tbody">$tableRows</tbody>
  </table>
</div>""".trimIndent()
}

// ── Tab 2: Inventory ──────────────────────────────────────────────────────────

private fun inventoryTab(inventory: Map<String, InventoryEntry>, owner: String): String {
    // Sort: drift first, then by dep name
    val entries = inventory.entries
        .sortedWith(compareByDescending<Map.Entry<String, InventoryEntry>> { it.value.versions.size > 1 }
            .thenBy { it.key })

    val tableRows = buildString {
        for ((dep, entry) in entries) {
            val hasDrift = entry.versions.size > 1
            for ((version, repos) in entry.versions.entries.sortedByDescending { it.value.size }) {
                val isOutdated = version != entry.latest
                val repoLinks  = repos.joinToString(", ") {
                    """<a href="https://github.com/$it" target="_blank">${it.removePrefix("$owner/")}</a>"""
                }
                append("""<tr data-drift="$hasDrift">
                  <td>$dep</td><td>${entry.datasource}</td>
                  <td><code>$version</code></td>
                  <td><code>${entry.latest}</code></td>
                  <td>${if (isOutdated) """<span class="badge b-outdated">outdated</span>""" else """<span class="badge b-latest">latest</span>"""}
                      ${if (hasDrift) """<span class="badge b-drift">drift</span>""" else ""}</td>
                  <td>${repos.size}</td>
                  <td style="font-size:12px">$repoLinks</td>
                </tr>""")
            }
        }
    }
    return """
<div id="tab-inventory" class="tab-content">
  <div class="toolbar">
    <input type="text" id="i-search" placeholder="Search dependency…" oninput="filterInventory()">
    <label><input type="checkbox" id="i-drift" onchange="filterInventory()"> Drift only</label>
  </div>
  <div class="count" id="i-count"></div>
  <table>
    <thead><tr><th>Dependency</th><th>Manager</th><th>Version in use</th><th>Latest</th><th>Status</th><th>Repos</th><th>Used by</th></tr></thead>
    <tbody id="i-tbody">$tableRows</tbody>
  </table>
</div>""".trimIndent()
}

// ── Tab 3: Trends ─────────────────────────────────────────────────────────────

private fun trendsTab(history: List<ScanHistory>): String {
    val chart = if (history.size < 2) {
        """<div class="no-data">Not enough data yet — run the scan again in a few days to see trends here.</div>"""
    } else {
        svgChart(history)
    }

    val historyRows = history.reversed().joinToString("") { s ->
        """<tr>
          <td>${s.scanId}</td><td>${s.scannedAt}</td>
          <td>${s.repoCount}</td><td>${s.upgradeCount}</td><td>${s.driftCount}</td>
        </tr>"""
    }

    return """
<div id="tab-trends" class="tab-content">
  <div class="trends-wrap">
    <h3>Upgrade backlog &amp; version drift over time</h3>
    <div class="chart-legend">
      <span><span class="legend-dot" style="background:#dd6b20"></span>Pending upgrades (left axis)</span>
      <span><span class="legend-dot" style="background:#e53e3e"></span>Version drift (right axis)</span>
    </div>
    $chart
    <br>
    <table>
      <thead><tr><th>#</th><th>Scanned</th><th>Repos</th><th>Upgrades</th><th>Drift</th></tr></thead>
      <tbody>$historyRows</tbody>
    </table>
  </div>
</div>""".trimIndent()
}

private fun svgChart(history: List<ScanHistory>): String {
    val w = 900; val h = 220; val pxL = 50; val pxR = 55; val py = 20
    val innerW = w - pxL - pxR; val innerH = h - py * 2
    val rightX = pxL + innerW

    val maxUpgrades = history.maxOf { it.upgradeCount }.coerceAtLeast(1)
    val maxDrift    = history.maxOf { it.driftCount }.coerceAtLeast(1)
    val n           = history.size

    fun xFor(i: Int) = pxL + i.toDouble() / (n - 1) * innerW
    fun yU(v: Int)   = py + innerH - v.toDouble() / maxUpgrades * innerH
    fun yD(v: Int)   = py + innerH - v.toDouble() / maxDrift    * innerH

    val upgradePolyline = history.mapIndexed { i, s -> "${"%.1f".format(xFor(i))},${"%.1f".format(yU(s.upgradeCount))}" }.joinToString(" ")
    val driftPolyline   = history.mapIndexed { i, s -> "${"%.1f".format(xFor(i))},${"%.1f".format(yD(s.driftCount))}" }.joinToString(" ")

    val dots = buildString {
        history.forEachIndexed { i, s ->
            val x = "%.1f".format(xFor(i))
            append("""<circle cx="$x" cy="${"%.1f".format(yU(s.upgradeCount))}" r="4" fill="#dd6b20"/>""")
            append("""<circle cx="$x" cy="${"%.1f".format(yD(s.driftCount))}" r="4" fill="#e53e3e"/>""")
            if (n <= 8 || i % 2 == 0) {
                append("""<text x="$x" y="${h - 4}" font-size="10" text-anchor="middle">${s.scannedAt.drop(5)}</text>""")
            }
        }
    }

    // Left Y-axis labels (upgrades)
    val yLeftLabels = buildString {
        listOf(0, 25, 50, 75, 100).forEach { pct ->
            val v = maxUpgrades * pct / 100
            val y = "%.1f".format(yU(v))
            append("""<text x="${pxL - 6}" y="$y" font-size="10" text-anchor="end" dominant-baseline="middle">$v</text>""")
        }
    }

    // Right Y-axis labels (drift)
    val yRightLabels = buildString {
        listOf(0, 25, 50, 75, 100).forEach { pct ->
            val v = maxDrift * pct / 100
            val y = "%.1f".format(yD(v))
            append("""<text x="${rightX + 6}" y="$y" font-size="10" text-anchor="start" dominant-baseline="middle">$v</text>""")
        }
    }

    return """<svg viewBox="0 0 $w $h" style="width:100%;max-width:${w}px;height:auto;display:block">
  <line x1="$pxL" y1="$py" x2="$pxL" y2="${py + innerH}" stroke="var(--border)" stroke-width="1"/>
  <line x1="$pxL" y1="${py + innerH}" x2="$rightX" y2="${py + innerH}" stroke="var(--border)" stroke-width="1"/>
  <line x1="$rightX" y1="$py" x2="$rightX" y2="${py + innerH}" stroke="var(--border)" stroke-width="1" stroke-dasharray="3,3"/>
  $yLeftLabels
  $yRightLabels
  <polyline points="$upgradePolyline" fill="none" stroke="#dd6b20" stroke-width="2"/>
  <polyline points="$driftPolyline"   fill="none" stroke="#e53e3e" stroke-width="2"/>
  $dots
</svg>"""
}

// ── Helpers ───────────────────────────────────────────────────────────────────

private val CATEGORY_COLORS = listOf(
    "#3182ce","#38a169","#dd6b20","#805ad5","#d53f8c","#2b6cb0","#276749","#c05621"
)

private fun categoryBadge(category: String): String {
    if (category == "uncategorized") return ""
    val color = CATEGORY_COLORS[abs(category.hashCode()) % CATEGORY_COLORS.size]
    return """<span class="cat" style="background:${color}22;color:$color;border:1px solid ${color}55">$category</span>"""
}

private fun typeBadge(type: String): String {
    val cls = when (type) {
        "major" -> "b-major"; "minor" -> "b-minor"; "patch" -> "b-patch"
        "pin"   -> "b-pin";   "digest" -> "b-digest"; else -> "b-other"
    }
    return """<span class="badge $cls">$type</span>"""
}

// ── JavaScript ────────────────────────────────────────────────────────────────

private fun script() = """
<script>
function switchTab(name, el) {
  document.querySelectorAll('.tab').forEach(t => t.classList.remove('active'));
  document.querySelectorAll('.tab-content').forEach(t => t.classList.remove('active'));
  el.classList.add('active');
  document.getElementById('tab-' + name).classList.add('active');
}

const uRows = Array.from(document.querySelectorAll('#u-tbody tr'));
function filterUpgrades() {
  const q    = document.getElementById('u-search').value.toLowerCase();
  const type = document.getElementById('u-type').value;
  const repo = document.getElementById('u-repo').value;
  const cat  = document.getElementById('u-cat').value;
  let n = 0;
  uRows.forEach(tr => {
    const txt = tr.textContent.toLowerCase();
    const show = (!q    || txt.includes(q)) &&
                 (!type || txt.includes(type)) &&
                 (!repo || tr.dataset.repo === repo) &&
                 (!cat  || tr.dataset.cat === cat);
    tr.style.display = show ? '' : 'none';
    if (show) n++;
  });
  document.getElementById('u-count').textContent = n + ' upgrade' + (n !== 1 ? 's' : '') + ' shown';
}

const iRows = Array.from(document.querySelectorAll('#i-tbody tr'));
function filterInventory() {
  const q         = document.getElementById('i-search').value.toLowerCase();
  const driftOnly = document.getElementById('i-drift').checked;
  let n = 0;
  iRows.forEach(tr => {
    const show = (!q || tr.textContent.toLowerCase().includes(q)) && (!driftOnly || tr.dataset.drift === 'true');
    tr.style.display = show ? '' : 'none';
    if (show) n++;
  });
  document.getElementById('i-count').textContent = n + ' entr' + (n !== 1 ? 'ies' : 'y') + ' shown';
}

function toggleDark() {
  const dark = document.documentElement.classList.toggle('dark');
  document.getElementById('trk').classList.toggle('on', dark);
  localStorage.setItem('dark', dark ? '1' : '');
}
if (document.documentElement.classList.contains('dark')) {
  document.getElementById('trk').classList.add('on');
}

function drillDown(dep) {
  document.querySelectorAll('.tab').forEach(t => t.classList.remove('active'));
  document.querySelectorAll('.tab-content').forEach(t => t.classList.remove('active'));
  document.querySelectorAll('.tab')[1].classList.add('active');
  document.getElementById('tab-inventory').classList.add('active');
  document.getElementById('i-search').value = dep;
  document.getElementById('i-drift').checked = false;
  filterInventory();
}

filterUpgrades();
filterInventory();
</script>
""".trimIndent()
