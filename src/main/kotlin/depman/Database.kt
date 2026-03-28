// SPDX-License-Identifier: AGPL-3.0-only
package depman

import java.io.File
import java.sql.DriverManager
import java.time.Instant

data class ScanHistory(
    val scanId: Long,
    val scannedAt: String,   // ISO date (first 10 chars)
    val repoCount: Int,
    val upgradeCount: Int,
    val driftCount: Int
)

fun storeScan(dbFile: File, rows: List<UpgradeRow>, inventory: Map<String, InventoryEntry>): Long {
    val repoCount  = rows.map { it.repo }.toSet().size
    val driftCount = inventory.values.count { it.versions.size > 1 }

    DriverManager.getConnection("jdbc:sqlite:${dbFile.absolutePath}").use { conn ->
        conn.createStatement().use { stmt ->
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS scans (
                    id            INTEGER PRIMARY KEY AUTOINCREMENT,
                    scanned_at    TEXT    NOT NULL,
                    repo_count    INTEGER NOT NULL,
                    upgrade_count INTEGER NOT NULL,
                    drift_count   INTEGER NOT NULL
                )
            """.trimIndent())
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS snapshots (
                    scan_id         INTEGER NOT NULL REFERENCES scans(id),
                    repo            TEXT    NOT NULL,
                    dep             TEXT    NOT NULL,
                    datasource      TEXT    NOT NULL,
                    current_version TEXT    NOT NULL,
                    latest_version  TEXT    NOT NULL,
                    update_type     TEXT    NOT NULL,
                    package_file    TEXT    NOT NULL
                )
            """.trimIndent())
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_snapshots_dep ON snapshots(dep)")
        }

        val scanId: Long
        conn.prepareStatement(
            "INSERT INTO scans (scanned_at, repo_count, upgrade_count, drift_count) VALUES (?, ?, ?, ?)"
        ).use { ps ->
            ps.setString(1, Instant.now().toString())
            ps.setInt(2, repoCount)
            ps.setInt(3, rows.size)
            ps.setInt(4, driftCount)
            ps.executeUpdate()
            scanId = ps.generatedKeys.also { it.next() }.getLong(1)
        }

        conn.autoCommit = false
        conn.prepareStatement(
            """INSERT INTO snapshots
               (scan_id, repo, dep, datasource, current_version, latest_version, update_type, package_file)
               VALUES (?, ?, ?, ?, ?, ?, ?, ?)"""
        ).use { ps ->
            for (row in rows) {
                ps.setLong(1, scanId)
                ps.setString(2, row.repo)
                ps.setString(3, row.dep)
                ps.setString(4, row.datasource)
                ps.setString(5, row.currentVersion)
                ps.setString(6, row.latestVersion)
                ps.setString(7, row.updateType)
                ps.setString(8, row.packageFile)
                ps.addBatch()
            }
            ps.executeBatch()
        }
        conn.commit()
        conn.autoCommit = true

        return scanId
    }
}

fun loadHistory(dbFile: File): List<ScanHistory> {
    if (!dbFile.exists()) return emptyList()
    DriverManager.getConnection("jdbc:sqlite:${dbFile.absolutePath}").use { conn ->
        val result = mutableListOf<ScanHistory>()
        conn.createStatement().use { stmt ->
            val rs = stmt.executeQuery(
                "SELECT id, scanned_at, repo_count, upgrade_count, drift_count FROM scans ORDER BY scanned_at"
            )
            while (rs.next()) result += ScanHistory(
                scanId       = rs.getLong("id"),
                scannedAt    = rs.getString("scanned_at").take(10),
                repoCount    = rs.getInt("repo_count"),
                upgradeCount = rs.getInt("upgrade_count"),
                driftCount   = rs.getInt("drift_count")
            )
        }
        return result
    }
}
