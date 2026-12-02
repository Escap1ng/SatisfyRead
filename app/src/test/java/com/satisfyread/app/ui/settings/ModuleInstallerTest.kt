package com.satisfyread.app.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class ModuleInstallerTest {

    @Test
    fun releaseUrlFollowsDualAssetNaming() {
        assertEquals(
            "https://github.com/Escap1ng/SatisfyRead/releases/download/v0.2.0/SatisfyRead-v0.2.0-arm64-full.apk",
            ModuleInstaller.releaseUrl("0.2.0"),
        )
    }
}
