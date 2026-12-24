package com.webstudio.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DependencyPlanTest {
    @Test
    fun mapsKnownPackageManagers() {
        assertEquals("npm install", DependencyPlan.commandFor("npm", false))
        assertEquals("pnpm install", DependencyPlan.commandFor("pnpm", false))
        assertEquals("yarn install", DependencyPlan.commandFor("yarn", false))
        assertEquals("composer install", DependencyPlan.commandFor("composer", false))
    }

    @Test
    fun pipNeedsRequirementsFile() {
        assertEquals("python3 -m pip install -r requirements.txt", DependencyPlan.commandFor("pip", true))
        assertNull(DependencyPlan.commandFor("pip", false))
    }

    @Test
    fun unknownOrMissingManagerGivesNothing() {
        assertNull(DependencyPlan.commandFor(null, false))
        assertNull(DependencyPlan.commandFor("bun", false))
    }
}
