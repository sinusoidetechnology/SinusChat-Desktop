package pl.sinusoide.sinuschat.desktop.security

import java.awt.Toolkit
import java.awt.datatransfer.Clipboard
import java.awt.datatransfer.ClipboardOwner
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.SystemFlavorMap
import java.awt.datatransfer.Transferable
import java.awt.datatransfer.UnsupportedFlavorException
import java.io.ByteArrayInputStream
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

object SecretClipboard {

    val guards = listOf("ExcludeClipboardContentFromMonitorProcessing", "CanIncludeInClipboardHistory", "CanUploadToCloudClipboard")

    private val windows = System.getProperty("os.name").orEmpty().startsWith("Windows", ignoreCase = true)

    private val marks: List<DataFlavor> by lazy {
        val map = SystemFlavorMap.getDefaultFlavorMap() as? SystemFlavorMap
        if (!windows || map == null) emptyList()
        else guards.mapIndexed { i, native ->
            DataFlavor("application/x-sinuschat-secret-$i;class=java.io.InputStream").also {
                map.addUnencodedNativeForFlavor(it, native)
                map.addFlavorForUnencodedNative(native, it)
            }
        }
    }

    const val KEEP_MS = 60_000L

    var override: Clipboard? = null

    private val timer by lazy { Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "clipboard").apply { isDaemon = true } } }
    private var held: Pair<Clipboard, Secret>? = null

    fun copy(text: String, keepMs: Long = KEEP_MS): Boolean {
        val board = override ?: runCatching { Toolkit.getDefaultToolkit().systemClipboard }.getOrNull() ?: return false
        val item = Secret(text, marks)
        synchronized(this) {
            if (runCatching { board.setContents(item, item) }.isFailure) return false
            held = board to item
        }
        timer.schedule({ clear(item) }, keepMs, TimeUnit.MILLISECONDS)
        return true
    }

    fun clear() {
        clear(null)
    }

    private fun clear(only: Secret?) = synchronized(this) {
        val (board, item) = held ?: return@synchronized
        if (only != null && item !== only) return@synchronized
        held = null
        runCatching { board.setContents(Secret("", marks), null) }
    }

    private fun lost(item: Secret) = synchronized(this) {
        if (held?.second === item) held = null
    }

    private class Secret(private val text: String, private val marks: List<DataFlavor>) : Transferable, ClipboardOwner {

        override fun lostOwnership(clipboard: Clipboard?, contents: Transferable?) = lost(this)

        override fun getTransferDataFlavors(): Array<DataFlavor> = (listOf(DataFlavor.stringFlavor) + marks).toTypedArray()

        override fun isDataFlavorSupported(flavor: DataFlavor): Boolean = flavor == DataFlavor.stringFlavor || flavor in marks

        override fun getTransferData(flavor: DataFlavor): Any = when {
            flavor == DataFlavor.stringFlavor -> text
            flavor in marks -> ByteArrayInputStream(ByteArray(4))
            else -> throw UnsupportedFlavorException(flavor)
        }
    }
}
