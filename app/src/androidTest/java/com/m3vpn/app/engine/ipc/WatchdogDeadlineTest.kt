package com.m3vpn.app.engine.ipc

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.Process
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m3vpn.app.domain.engine.NativeValidationResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.Closeable
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class WatchdogDeadlineTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun blockedWorkerIsKilledParallelRequestRejectedAndNextWorkerRecovers() {
        val marker = File(context.cacheDir, WatchdogFixtureService.MARKER)
        marker.delete()
        val mainPid = Process.myPid()
        val first = Binding()
        var oldPid = 0
        try {
            val baseline = first.request("NORMAL")
            assertEquals(NativeValidationResult.VALID.name, baseline.first)
            assertNotEquals(mainPid, baseline.second)
            oldPid = baseline.second
            first.send("BLOCK")
            val until = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
            while (!marker.exists() && System.nanoTime() < until) Thread.sleep(25)
            assertTrue("Fixture did not start", marker.exists())
            Binding().use { parallel ->
                val rejected = parallel.request("NORMAL")
                assertEquals(NativeValidationResult.UNAVAILABLE.name, rejected.first)
                assertEquals(baseline.second, rejected.second)
                assertTrue("Worker was not killed", first.dead.await(12, TimeUnit.SECONDS))
                assertFalse("Blocked request unexpectedly replied", first.hasReply())
                assertFalse("Main test process must remain alive", mainPid == baseline.second)
            }
        } finally {
            first.close()
            marker.delete()
        }
        Binding().use { recovered ->
            val result = recovered.request("NORMAL")
            assertEquals(NativeValidationResult.VALID.name, result.first)
            assertNotEquals(mainPid, result.second)
            assertNotEquals("Expected a fresh worker PID (rare OS PID reuse may require retry)", oldPid, result.second)
        }
    }

    private inner class Binding : Closeable {
        val dead = CountDownLatch(1)
        private val connected = CountDownLatch(1)
        private val binder = AtomicReference<IBinder>()
        private val replies = java.util.concurrent.LinkedBlockingQueue<Pair<String, Int>>()
        private val messenger = Messenger(Handler(Looper.getMainLooper()) { message ->
            if (message.what != NativeValidationService.RESPONSE) return@Handler false
            replies.offer(Pair(
                message.data.getString(NativeValidationService.RESULT) ?: "",
                message.data.getInt(NativeValidationService.WORKER_PID)
            ))
            true
        })
        private val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName, service: IBinder) {
                binder.set(service)
                try { service.linkToDeath({ dead.countDown() }, 0) } catch (_: android.os.RemoteException) {
                    dead.countDown()
                }
                connected.countDown()
            }
            override fun onServiceDisconnected(name: ComponentName) { dead.countDown() }
            override fun onBindingDied(name: ComponentName) { dead.countDown() }
            override fun onNullBinding(name: ComponentName) { connected.countDown() }
        }
        init {
            check(context.bindService(Intent(context, WatchdogFixtureService::class.java), connection, Context.BIND_AUTO_CREATE))
            check(connected.await(5, TimeUnit.SECONDS) && binder.get() != null) { "Fixture bind failed" }
        }
        fun send(config: String) {
            Messenger(binder.get()).send(Message.obtain(null, NativeValidationService.REQUEST).apply {
                data.putString(NativeValidationService.CONFIG, config)
                replyTo = messenger
            })
        }
        fun request(config: String): Pair<String, Int> {
            send(config)
            return checkNotNull(replies.poll(5, TimeUnit.SECONDS)) { "No response for $config" }
        }
        fun hasReply(): Boolean = replies.isNotEmpty()
        override fun close() {
            try { context.unbindService(connection) } catch (_: IllegalArgumentException) { }
        }
    }
}
