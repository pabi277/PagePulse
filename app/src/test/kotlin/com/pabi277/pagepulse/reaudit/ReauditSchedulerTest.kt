package com.pabi277.pagepulse.reaudit

import androidx.work.Configuration
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.pabi277.pagepulse.data.AuditRecord
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReauditSchedulerTest {

    @Before
    fun setUp() {
        val context = RuntimeEnvironment.getApplication()
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
        )
        context.getSharedPreferences("reaudit", 0).edit().clear().commit()
    }

    @Test
    fun `schedule enqueues unique network-bound work and records the store`() {
        val context = RuntimeEnvironment.getApplication()
        val record = AuditRecord("r1", "https://example.com", 1L, 74, 3)

        assertTrue(ReauditScheduler.schedule(context, record))

        val infos = WorkManager.getInstance(context)
            .getWorkInfosForUniqueWork("reaudit-r1").get()
        assertEquals(1, infos.size)
        val info = infos.first()
        assertEquals(WorkInfo.State.ENQUEUED, info.state)
        assertEquals(NetworkType.CONNECTED, info.constraints.requiredNetworkType)
        assertNotNull(ScheduleStore(context).scheduledAt("r1"))
        assertTrue(
            (ScheduleStore(context).scheduledAt("r1") ?: 0L) >
                System.currentTimeMillis() + TimeUnit.HOURS.toMillis(23),
        )
    }

    @Test
    fun `cancel clears store and work`() {
        val context = RuntimeEnvironment.getApplication()
        val record = AuditRecord("r2", "https://example.com", 1L, 74, 3)
        ReauditScheduler.schedule(context, record)
        assertTrue(ReauditScheduler.isScheduled(context, "r2"))

        ReauditScheduler.cancel(context, "r2")

        assertFalse(ReauditScheduler.isScheduled(context, "r2"))
        assertNull(ScheduleStore(context).scheduledAt("r2"))
        val infos = WorkManager.getInstance(context)
            .getWorkInfosForUniqueWork("reaudit-r2").get()
        assertEquals(WorkInfo.State.CANCELLED, infos.first().state)
    }
}
