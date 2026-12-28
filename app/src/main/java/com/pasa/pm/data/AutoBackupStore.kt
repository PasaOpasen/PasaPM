package com.pasa.pm.data

import com.pasa.pm.domain.PmException
import com.pasa.pm.domain.TrackerBackup
import com.pasa.pm.domain.TrackerSnapshot
import java.io.File

class AutoBackupStore(
    private val directory: File,
) {
    private val current = File(directory, CURRENT)
    private val previous = File(directory, PREVIOUS)

    fun write(snapshot: TrackerSnapshot) {
        directory.mkdirs()
        val encoded = TrackerBackup.encode(snapshot)
        if (current.isFile) {
            current.copyTo(previous, overwrite = true)
        }
        val temp = File(directory, "$CURRENT.tmp")
        temp.writeText(encoded)
        if (current.exists() && !current.delete()) {
            throw PmException("Не удалось обновить внутреннюю копию данных.")
        }
        if (!temp.renameTo(current)) {
            temp.copyTo(current, overwrite = true)
            temp.delete()
        }
    }

    fun readLatest(): TrackerSnapshot? {
        return readFile(current) ?: readFile(previous)
    }

    private fun readFile(file: File): TrackerSnapshot? {
        if (!file.isFile) return null
        return runCatching { TrackerBackup.decode(file.readText()) }.getOrNull()
    }

    companion object {
        const val CURRENT = "pasa_pm_autobackup.json"
        const val PREVIOUS = "pasa_pm_autobackup.prev.json"
    }
}
