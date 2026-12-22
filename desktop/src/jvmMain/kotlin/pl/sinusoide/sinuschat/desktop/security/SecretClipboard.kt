package pl.sinusoide.sinuschat.desktop.security

import java.awt.Toolkit
import java.awt.datatransfer.Clipboard
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.SystemFlavorMap
import java.awt.datatransfer.Transferable
import java.awt.datatransfer.UnsupportedFlavorException
import java.io.ByteArrayInputStream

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

    var override: Clipboard? = null

    fun copy(text: String): Boolean =
        runCatching { (override ?: Toolkit.getDefaultToolkit().systemClipboard).setContents(Secret(text, marks), null) }.isSuccess

    private class Secret(private val text: String, private val marks: List<DataFlavor>) : Transferable {

        override fun getTransferDataFlavors(): Array<DataFlavor> = (listOf(DataFlavor.stringFlavor) + marks).toTypedArray()

        override fun isDataFlavorSupported(flavor: DataFlavor): Boolean = flavor == DataFlavor.stringFlavor || flavor in marks

        override fun getTransferData(flavor: DataFlavor): Any = when {
            flavor == DataFlavor.stringFlavor -> text
            flavor in marks -> ByteArrayInputStream(ByteArray(4))
            else -> throw UnsupportedFlavorException(flavor)
        }
    }
}
