package com.pasa.pm.data

import com.pasa.pm.domain.PmTracker
import com.pasa.pm.domain.RequestSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AutoBackupStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun writeThenReadKeepsProject() {
        val store = AutoBackupStore(folder.root)
        val tracker = PmTracker()
        tracker.seedDefaultTeams()
        tracker.addProject("777", "Шлюз", RequestSource.EXCEL, "выгрузка", now = 1)
        store.write(tracker.snapshot())

        val restored = store.readLatest()
        assertNotNull(restored)
        assertEquals("777", restored!!.projects.single().number)
        assertEquals(3, restored.teams.size)
    }

    @Test
    fun previousCopyIsUsedIfCurrentIsBroken() {
        val store = AutoBackupStore(folder.root)
        val tracker = PmTracker()
        tracker.addProject("1", "Первый", RequestSource.EMAIL, "", now = 1)
        store.write(tracker.snapshot())
        tracker.addProject("2", "Второй", RequestSource.EMAIL, "", now = 2)
        store.write(tracker.snapshot())
        folder.root.resolve(AutoBackupStore.CURRENT).writeText("сломано")

        val restored = store.readLatest()
        assertNotNull(restored)
        assertEquals(listOf("1"), restored!!.projects.map { it.number })
    }
}
