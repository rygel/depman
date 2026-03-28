// SPDX-License-Identifier: AGPL-3.0-only
package depman

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import java.io.File

fun main(args: Array<String>) {
    val reportFile     = File(args.getOrElse(0) { "output/renovate-report.json" })
    val dbFile         = File(args.getOrElse(1) { "output/depman.db" })
    val outFile        = File(args.getOrElse(2) { "output/dashboard.html" })
    val categoriesFile = File("repo-categories.json")

    check(reportFile.exists()) {
        "Report not found: ${reportFile.path} — run scan.sh first."
    }

    val categories: Map<String, String> = if (categoriesFile.exists())
        jacksonObjectMapper().readValue(categoriesFile)
    else emptyMap()

    // Read autodiscoverFilter from renovate-config.json for the dashboard title
    val renovateConfig = File("renovate-config.json")
    val owner: String = if (renovateConfig.exists()) {
        val cfg: Map<String, Any> = jacksonObjectMapper().readValue(renovateConfig)
        @Suppress("UNCHECKED_CAST")
        (cfg["autodiscoverFilter"] as? List<String>)?.firstOrNull()?.removeSuffix("/*") ?: "your-org"
    } else "your-org"

    println("==> Parsing ${reportFile.path} ...")
    val report    = parseReport(reportFile)
    val rows      = report.toRows(categories)
    val inventory = rows.toInventory()

    println("==> Storing scan in ${dbFile.path} ...")
    val scanId  = storeScan(dbFile, rows, inventory)
    val history = loadHistory(dbFile)
    println("    Scan #$scanId stored (${history.size} total in DB).")

    println("==> Generating ${outFile.path} ...")
    outFile.writeText(buildDashboard(report, rows, inventory, history, owner))

    println("")
    println("    Repos    : ${report.repositories.size}")
    println("    Upgrades : ${rows.size}  (major=${rows.count { it.updateType == "major" }}  minor=${rows.count { it.updateType == "minor" }}  patch=${rows.count { it.updateType == "patch" }})")
    println("    Drift    : ${inventory.values.count { it.versions.size > 1 }} dependencies")
    println("")
    println("Done. Open output/dashboard.html in your browser.")
}
