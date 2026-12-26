package app.nabd.core

import org.junit.Assert.*
import org.junit.Test

class AppLabelsTest {
    @Test fun lastSegment() = assertEquals("launcher3", AppLabels.fallback("com.android.launcher3"))
    @Test fun noDotKeepsWhole() = assertEquals("android", AppLabels.fallback("android"))
    @Test fun trailingDotFallsBackToWhole() = assertEquals("com.x.", AppLabels.fallback("com.x."))
}
