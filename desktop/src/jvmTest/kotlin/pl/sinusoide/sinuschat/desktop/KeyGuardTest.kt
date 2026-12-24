package pl.sinusoide.sinuschat.desktop

import pl.sinusoide.sinuschat.desktop.security.KeyGuard
import pl.sinusoide.sinuschat.desktop.security.LockManager
import pl.sinusoide.sinuschat.desktop.security.PinMark
import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import java.util.UUID
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class KeyGuardTest {

    private class Mark(override var pinSet: Boolean = false) : PinMark

    private class Place {
        val id = UUID.randomUUID().toString().take(8)
        val lockFile = "lock-$id.bin"
        val guardFile = "guard-$id.bin"
        val keyFile = "key-$id.key"
        val mark = Mark()
        var now = 1_000_000L

        init {
            System.setProperty("sinuschat.dir", Files.createTempDirectory("sinuschat-guard").toString())
        }

        fun guard() = KeyGuard(guardFile, listOf(keyFile))
        fun lock(guard: KeyGuard = guard()) = LockManager(lockFile, guard, mark) { now }
        fun file(name: String) = File(SecureStore.dir, name)
    }

    @Test
    fun deletedLockFileStillNeedsThePin() {
        val p = Place()
        val guard = p.guard()
        val lock = p.lock(guard)
        val key = assertNotNull(guard.key(p.keyFile))
        assertEquals(32, SecureStore.read(p.keyFile)?.size)
        assertTrue(lock.setPin("482916"))
        assertTrue(p.mark.pinSet)
        assertTrue(KeyGuard.isSealed(SecureStore.read(p.keyFile)!!))

        SecureStore.delete(p.lockFile)
        val closed = p.guard()
        val again = p.lock(closed)
        assertTrue(again.locked.value)
        assertFalse(again.broken.value)
        assertFalse(again.config.value.hasPin)
        assertEquals(6, again.config.value.pinLength)
        assertTrue(again.lockoutRemainingMs() > 0)
        assertNull(closed.key(p.keyFile))
        assertFalse(again.verifyPin("482917"))
        assertNull(closed.key(p.keyFile))
        assertTrue(again.verifyPin("482916"))
        assertContentEquals(key, closed.key(p.keyFile))
        again.accept("482916")
        again.unlock()
        assertTrue(again.config.value.hasPin)

        val normal = p.lock()
        assertTrue(normal.locked.value)
        assertEquals(0L, normal.lockoutRemainingMs())
        assertTrue(normal.verifyPin("482916"))
    }

    @Test
    fun deletedLockAndGuardLeaveOnlyTheReset() {
        val p = Place()
        val guard = p.guard()
        val lock = p.lock(guard)
        val key = assertNotNull(guard.key(p.keyFile))
        lock.setPin("482916")
        SecureStore.delete(p.lockFile)
        SecureStore.delete(p.guardFile)

        val after = p.guard()
        val again = p.lock(after)
        assertTrue(again.locked.value)
        assertTrue(again.broken.value)
        assertFalse(again.verifyPin("482916"))
        again.retry()
        assertTrue(again.broken.value)
        assertTrue(again.locked.value)
        assertNull(after.key(p.keyFile))
        assertTrue(KeyGuard.isSealed(SecureStore.read(p.keyFile)!!))
        again.wipe()
        assertFalse(again.locked.value)
        assertFalse(again.broken.value)
        assertFalse(p.mark.pinSet)
        val clean = p.guard()
        assertFalse(p.lock(clean).locked.value)
        assertFalse(key.contentEquals(assertNotNull(clean.key(p.keyFile))))
    }

    @Test
    fun damagedLockFileStaysLocked() {
        val p = Place()
        p.lock().setRelockMs(60_000L)
        assertFalse(p.lock().locked.value)
        p.file(p.lockFile).writeBytes(Random(1).nextBytes(300))
        val lock = p.lock()
        assertTrue(lock.locked.value)
        assertTrue(lock.broken.value)
        assertTrue(p.file(p.lockFile).isFile)
    }

    @Test
    fun olderLockFileCannotBringBackTheOldState() {
        val p = Place()
        val lock = p.lock()
        lock.setRelockMs(60_000L)
        val open = p.file(p.lockFile).readBytes()
        lock.setPin("482916")
        val first = p.file(p.lockFile).readBytes()
        lock.setPin("73051846")

        p.file(p.lockFile).writeBytes(open)
        val a = p.lock()
        assertTrue(a.locked.value)
        assertFalse(a.verifyPin("482916"))
        assertTrue(a.verifyPin("73051846"))

        p.file(p.lockFile).writeBytes(first)
        val b = p.lock()
        assertTrue(b.locked.value)
        assertEquals(8, b.config.value.pinLength)
        assertFalse(b.verifyPin("482916"))
        assertTrue(b.verifyPin("73051846"))
    }

    @Test
    fun changingAndRemovingThePinKeepsTheData() {
        val p = Place()
        val guard = p.guard()
        val lock = p.lock(guard)
        val key = assertNotNull(guard.key(p.keyFile))
        lock.setPin("482916")
        lock.setPin("7305")
        val second = p.guard()
        val again = p.lock(second)
        assertFalse(again.verifyPin("482916"))
        assertTrue(again.verifyPin("7305"))
        assertContentEquals(key, second.key(p.keyFile))
        assertTrue(again.removePin())
        assertFalse(again.locked.value)
        assertFalse(p.file(p.guardFile).exists())
        assertContentEquals(key, SecureStore.read(p.keyFile))
        val last = p.guard()
        assertFalse(p.lock(last).locked.value)
        assertContentEquals(key, last.key(p.keyFile))
    }

    @Test
    fun versionWithoutGuardIsUpgradedOnFirstUnlock() {
        val p = Place()
        LockManager(p.lockFile, KeyGuard("old-${p.guardFile}", emptyList()), Mark()) { p.now }.setPin("482916")
        val key = Random(4).nextBytes(32)
        SecureStore.write(p.keyFile, key)

        val guard = p.guard()
        val lock = p.lock(guard)
        assertTrue(lock.locked.value)
        assertFalse(lock.broken.value)
        assertTrue(p.mark.pinSet)
        assertFalse(guard.closed)
        assertContentEquals(key, guard.key(p.keyFile))
        assertTrue(lock.verifyPin("482916"))
        lock.accept("482916")
        assertTrue(KeyGuard.isSealed(SecureStore.read(p.keyFile)!!))
        val next = p.guard()
        assertTrue(next.closed)
        assertTrue(next.open("482916"))
        assertContentEquals(key, next.key(p.keyFile))
    }

    @Test
    fun helloOpensTheKeysOnlyWhenTurnedOn() {
        val p = Place()
        val guard = p.guard()
        val lock = p.lock(guard)
        val key = assertNotNull(guard.key(p.keyFile))
        lock.setPin("482916")
        assertFalse(p.lock().helloReady)
        assertFalse(p.lock().openWithHello())
        assertTrue(lock.setBiometric(true))
        val second = p.guard()
        val again = p.lock(second)
        assertTrue(again.helloReady)
        assertNull(second.key(p.keyFile))
        assertTrue(again.openWithHello())
        assertContentEquals(key, second.key(p.keyFile))
        assertTrue(again.setBiometric(false))
        assertFalse(p.lock().helloReady)
    }

    @Test
    fun failedWriteKeepsTheOldFile() {
        val p = Place()
        val name = "keep-${p.id}.bin"
        assertTrue(SecureStore.write(name, byteArrayOf(1, 2, 3)))
        if (!System.getProperty("os.name").startsWith("Windows")) return
        RandomAccessFile(p.file(name), "r").use {
            assertFalse(SecureStore.write(name, byteArrayOf(4, 5, 6)))
        }
        assertContentEquals(byteArrayOf(1, 2, 3), SecureStore.read(name))
        assertFalse(p.file("$name.tmp").exists())
        assertTrue(SecureStore.write(name, byteArrayOf(7)))
        assertContentEquals(byteArrayOf(7), SecureStore.read(name))
        p.file(name).writeBytes(Random(2).nextBytes(200))
        assertIs<SecureStore.Stored.Damaged>(SecureStore.load(name))
        assertIs<SecureStore.Stored.Missing>(SecureStore.load("none-${p.id}.bin"))
    }
}
