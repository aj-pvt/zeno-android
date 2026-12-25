package com.zeno.assistant.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class ManifestContractTest {
    @Test fun manifestDeclaresOnlyForegroundDiagnosticPermissions() {
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(manifest())
        val permissions = document.getElementsByTagName("uses-permission")
        val names = (0 until permissions.length).map { permissions.item(it).attributes.getNamedItem("android:name").nodeValue }.toSet()
        assertEquals(setOf("android.permission.RECORD_AUDIO", "android.permission.VIBRATE"), names)
        assertFalse(names.contains("android.permission.SYSTEM_ALERT_WINDOW"))
        assertFalse(names.contains("android.permission.INTERNET"))
    }

    @Test fun manifestIsPrivateAndLaunchable() {
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(manifest())
        val application = document.getElementsByTagName("application").item(0)
        assertEquals("false", application.attributes.getNamedItem("android:allowBackup").nodeValue)
        assertEquals("false", application.attributes.getNamedItem("android:usesCleartextTraffic").nodeValue)
        val activity = document.getElementsByTagName("activity").item(0)
        assertEquals("true", activity.attributes.getNamedItem("android:exported").nodeValue)
        assertTrue(document.getElementsByTagName("intent-filter").length > 0)
    }

    @Test fun applicationIdDefaultsToInstalledOwnerPackage() {
        val build = (File("app/build.gradle.kts").takeIf { it.isFile } ?: File("build.gradle.kts")).readText()
        assertTrue(build.contains("com.heygemini.wakeword"))
        assertTrue(build.contains("versionCode = zenoVersionCode"))
        assertTrue(build.contains("ZENO_INSTALLED_VERSION_CODE"))
    }

    private fun manifest(): File = listOf(File("src/main/AndroidManifest.xml"), File("app/src/main/AndroidManifest.xml")).first { it.isFile }
}
