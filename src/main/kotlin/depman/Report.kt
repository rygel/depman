// SPDX-License-Identifier: AGPL-3.0-only
package depman

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import java.io.File

@JsonIgnoreProperties(ignoreUnknown = true)
data class RenovateReport(val repositories: Map<String, RepoReport> = emptyMap())

@JsonIgnoreProperties(ignoreUnknown = true)
data class RenovateConfig(val autodiscoverFilter: List<String> = emptyList())

@JsonIgnoreProperties(ignoreUnknown = true)
data class RepoReport(val branches: List<Branch> = emptyList())

@JsonIgnoreProperties(ignoreUnknown = true)
data class Branch(
    val branchName: String = "",
    val prTitle: String = "",
    val upgrades: List<Upgrade> = emptyList()
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class Upgrade(
    val depName: String? = null,
    val packageName: String? = null,
    val datasource: String? = null,
    val currentVersion: String? = null,
    val currentValue: String? = null,
    val newVersion: String? = null,
    val newValue: String? = null,
    val updateType: String? = null,
    val packageFile: String? = null
)

data class UpgradeRow(
    val repo: String,
    val dep: String,
    val datasource: String,
    val currentVersion: String,
    val latestVersion: String,
    val updateType: String,
    val packageFile: String,
    val category: String = "uncategorized"
)

data class InventoryEntry(
    val datasource: String,
    val latest: String,
    // version -> sorted list of repos using that version
    val versions: Map<String, List<String>>
)

fun parseReport(file: File): RenovateReport = jacksonObjectMapper().readValue(file)

fun RenovateReport.toRows(categories: Map<String, String> = emptyMap()): List<UpgradeRow> {
    val result = mutableListOf<UpgradeRow>()
    for ((repoName, repo) in repositories) {
        for (branch in repo.branches) {
            for (up in branch.upgrades) {
                val current = up.currentVersion ?: up.currentValue ?: continue
                val latest  = up.newVersion    ?: up.newValue    ?: current
                if (current == latest) continue
                val dep = up.depName ?: up.packageName ?: continue
                result += UpgradeRow(
                    repo           = repoName,
                    dep            = dep,
                    datasource     = up.datasource  ?: "",
                    currentVersion = current,
                    latestVersion  = latest,
                    updateType     = up.updateType  ?: "",
                    packageFile    = up.packageFile ?: "",
                    category       = categories[repoName] ?: "uncategorized"
                )
            }
        }
    }
    // Deduplicate: the same dep can appear in multiple branches for one repo
    return result.distinctBy { Triple(it.repo, it.dep, it.packageFile) }
}

fun List<UpgradeRow>.toInventory(): Map<String, InventoryEntry> {
    // dep -> version -> repos
    val byDep       = mutableMapOf<String, MutableMap<String, MutableSet<String>>>()
    val datasources = mutableMapOf<String, String>()
    val latests     = mutableMapOf<String, String>()

    for (row in this) {
        byDep.getOrPut(row.dep) { mutableMapOf() }
             .getOrPut(row.currentVersion) { mutableSetOf() }
             .add(row.repo)
        datasources[row.dep] = row.datasource
        latests[row.dep]     = row.latestVersion
    }

    return byDep.mapValues { (dep, versions) ->
        InventoryEntry(
            datasource = datasources[dep] ?: "",
            latest     = latests[dep]     ?: "",
            versions   = versions.mapValues { (_, repos) -> repos.sorted() }
        )
    }
}
