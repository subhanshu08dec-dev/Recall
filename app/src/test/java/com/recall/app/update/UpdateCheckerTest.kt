package com.recall.app.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdateCheckerTest {
    @Test
    fun parsesReleaseTagAndApkAsset() {
        val json = """{"tag_name":"v1.0.7","html_url":"https://github.com/x/y/releases/tag/v1.0.7",
            "assets":[{"name":"notes.txt","browser_download_url":"https://a/notes.txt"},
                      {"name":"RECALL-1.0.7.apk","browser_download_url":"https://a/RECALL-1.0.7.apk"}]}"""
        val info = UpdateChecker.parse(json)!!
        assertEquals(7, info.versionCode)
        assertEquals("1.0.7", info.versionName)
        assertEquals("https://a/RECALL-1.0.7.apk", info.apkUrl)
    }

    @Test
    fun unknownTagFormat_isIgnored() {
        assertNull(UpdateChecker.parse("""{"tag_name":"latest","assets":[]}"""))
    }
}
