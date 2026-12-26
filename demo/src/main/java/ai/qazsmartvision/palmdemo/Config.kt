package ai.qazsmartvision.palmdemo

internal object Config {
    /** Same palm when the PalmTemplate.verify score is above this. */
    const val MATCH_THRESHOLD = 0.71f
    /** Number of candidates shown on the identify screen. */
    const val TOP_MATCHES = 3
    /** Images are downscaled to this longest edge before analysis. */
    const val MAX_IMAGE_EDGE = 1600
    /**
     * Palm SDK license ("palm") for this app (ai.qazsmartvision.palmdemo, Android).
     * Development license, valid through 2027-12-31.
     */
    const val LICENSE = "QSVL1.bGljZW5zZWU9UWF6U21hcnRWaXNpb24gUGFsbSBEZW1vCnByb2R1Y3Q9cGFsbQpwbGF0Zm9ybT1hbmRyb2lkCmFwcD1haS5xYXpzbWFydHZpc2lvbi5wYWxtZGVtbwpleHBpcmVzPTIwMjctMTItMzEK.YWEEPK7xSbmdjr3FUkGfXWb3MCJXFbao5f8G/YaEpcM+dGNYGTZ29UBArTZgDXmWit0eTgLweLxQ+uOTYPk5BQ=="
    /** Enrollment rejects palm crops below this QsvPalm.sharpness value. */
    const val MIN_SHARPNESS = 0.4f

}
