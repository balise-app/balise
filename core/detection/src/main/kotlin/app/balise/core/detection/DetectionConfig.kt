package app.balise.core.detection

/**
 * Every sensor threshold lives here. Each value carries a comment saying where it comes from
 * (AGENTS.md convention). Values here are first guesses; the detection work replaces them with sourced ones.
 */
data class DetectionConfig(
    /** AGENTS.md: free fall of at least 0.2 s counts as a jump. */
    val minAirtimeS: Double = 0.2,
    /** AGENTS.md: reject speeds above about 130 km/h for resort boards. */
    val maxSpeedKmh: Double = 130.0,
)
