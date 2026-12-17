package io.github.lladlam.winglass.sample

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class CatalogBuildInfoTest {
    @Test fun runtimeVersionMatchesTheArtifactBuildVersion() {
        assertEquals(assertNotNull(System.getProperty("winglass.expectedVersion")), CatalogBuildInfo.version)
    }

    @Test fun missingOrUnprocessedResourcesDoNotClaimAnUpstreamVersion() {
        assertNull(readCatalogBuildVersion(null))
        assertNull(readCatalogBuildVersion("version=".byteInputStream()))
        assertNull(readCatalogBuildVersion("version=\${winGlassVersion}".byteInputStream()))
        assertEquals("2.0.9-SNAPSHOT", readCatalogBuildVersion("version=2.0.9-SNAPSHOT".byteInputStream()))
    }
}
